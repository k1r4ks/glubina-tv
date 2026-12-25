package tv.glubina.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Text drawn once and then moved around as a picture. A TV has to rasterise the letters again for every size,
 * and the size of a menu line changes in every frame, so drawing the text directly would halve the frame rate.
 */
final class Labels {
    /** One ready string. The coordinates are those of the style, whatever the resolution of the picture. */
    static final class Label {
        final float width;
        private Bitmap bitmap;
        private float left, top, right, bottom;

        private Label(float width) { this.width = width; }
    }

    private static final int LIMIT = 160;

    private final Typeface face;
    private final float size, quality, outline, spacing, cap;
    private final Map<String, Label> ready = new ConcurrentHashMap<>();
    private final RectF r = new RectF();
    private final Paint tint = new Paint(Paint.FILTER_BITMAP_FLAG);

    /** quality: pixels per unit; outline: width of the line around the letters, 0 for filled letters; spacing: between letters. */
    Labels(Typeface face, float size, float quality, float outline, float spacing) {
        this.face = face;
        this.size = size;
        this.quality = quality;
        this.outline = outline;
        this.spacing = spacing;
        Rect b = new Rect();
        Paint p = paint(0);
        p.getTextBounds("H", 0, 1, b);
        cap = b.height() / quality;
    }

    private Paint paint(float spacing) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(face);
        p.setTextSize(size * quality);
        p.setLetterSpacing(spacing / size);
        if (outline > 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(outline * quality); p.setStrokeJoin(Paint.Join.ROUND); }
        return p;
    }

    Label get(String text) {
        Label l = ready.get(text);
        return l != null ? l : make(text, text, spacing);
    }

    /** A line with letter spacing of its own. May be called off the main thread to prepare a long list. */
    Label get(String text, float spacing) {
        String key = text + '\n' + spacing;
        Label l = ready.get(key);
        return l != null ? l : make(key, text, spacing);
    }

    private Label make(String key, String text, float spacing) {
        Paint p = paint(spacing);
        Label n = new Label(p.measureText(text) / quality);
        if (!text.isEmpty()) {
            Rect b = new Rect();
            p.getTextBounds(text, 0, text.length(), b);
            int pad = 3 + Math.round(outline * quality);
            int x = b.left - pad, y = b.top - pad, w = Math.max(b.width(), Math.round(n.width * quality)) + pad * 2 + 8, h = b.height() + pad * 2;
            n.bitmap = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ALPHA_8);
            new Canvas(n.bitmap).drawText(text, -x, -y, p);
            n.bitmap.prepareToDraw();
            /* y is counted from the middle of a capital letter */
            n.left = x / quality; n.top = y / quality + cap / 2;
            n.right = n.left + w / quality; n.bottom = n.top + h / quality;
        }
        if (ready.size() > LIMIT) ready.clear();
        ready.put(key, n);
        return n;
    }

    /** y: the middle of the capital letters. */
    void draw(Canvas c, Label l, float x, float y, int color, float alpha) {
        if (alpha < .01f || l.bitmap == null) return;
        tint.setColor(color);
        tint.setAlpha(Math.round(255 * Math.min(1, alpha)));
        r.set(x + l.left, y + l.top, x + l.right, y + l.bottom);
        c.drawBitmap(l.bitmap, null, r, tint);
    }
}
