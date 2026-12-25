package tv.glubina.home;

import static tv.glubina.home.Motion.bump;
import static tv.glubina.home.Motion.clamp;
import static tv.glubina.home.Motion.out;
import static tv.glubina.home.Motion.over;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Icons on the headphone cup: flat drawings, like a print on the white disc. Each one has its own movement;
 * {@code t} is the time in seconds since the line was selected.
 * Coordinates: the disc has a radius of 50 and its centre is at zero. A sprite covers the square from -50 to 50.
 */
final class Icons {
    /** Names that can be used in config.json. Anything with a dot in it is treated as an image file. */
    static final List<String> NAMES = Arrays.asList("play", "globe", "hdmi", "gamepad", "joystick", "grid", "gear", "home", "frame", "photo", "music",
            "record", "help", "clock", "bell", "antenna", "speaker", "tv", "bolt", "sliders", "voice", "shop");
    /** No icon moves for longer than this. */
    static final float LONGEST = 1.2f;

    private static final String[] SPRITES = {"play_back", "play_front", "globe", "hdmi", "gamepad_back", "gamepad_front", "joystick_back", "joystick_front", "gear",
            "home_body", "home_roof", "frame_back", "frame_front", "photo", "record_back", "record_front", "help_back", "help_front", "clock", "bell_front", "bell_back",
            "antenna_back", "antenna_near", "antenna_far", "speaker", "tv", "bolt_back", "bolt_front", "sliders", "voice", "shop_body", "shop_awning"};
    /** The outline of the HDMI socket along which the light runs. */
    private static final float[] SOCKET = {-28.3f, -14.6f, 28.3f, -14.6f, 28.3f, 5.2f, 18.6f, 14.8f, -18.6f, 14.8f, -28.3f, 5.2f};
    private static final int[] GRID = {0, 1, 0, 1, 0, 0, 0, 0, 1};
    private static final float[] BARS = {26, 42, 56, 36, 22}, TALK = {10, 20, 28, 17, 9};
    /** Row, start and end of each slider knob. */
    private static final float[][] KNOBS = {{-17.8f, -17, 14}, {0, 15, -14}, {17.8f, -19, 5}};
    private static final int INK = 0xFF04105A, ACCENT = 0xFF00C8FF;

    private final Files files;
    private final Config config;
    private final Map<String, Bitmap> cache = new ConcurrentHashMap<>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), s = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();
    private Canvas c;
    /** The colour of the disc right now: white by day, lilac at night. */
    int paper;

    Icons(Files files, Config config) {
        this.files = files;
        this.config = config;
        paper = config.white;
        s.setStyle(Paint.Style.STROKE);
        s.setStrokeCap(Paint.Cap.ROUND);
        s.setStrokeJoin(Paint.Join.ROUND);
    }

    /** Loads the sprites in advance so that the first show does not stutter. May be called off the main thread. */
    void warm() { for (String n : SPRITES) sprite(n); }

    private Bitmap sprite(String n) {
        Bitmap b = cache.get(n);
        if (b != null) return b;
        b = files.picture("icons/" + n + ".webp");
        if (b == null) return null;
        b = tint(b);
        cache.put(n, b);
        return b;
    }

    private Bitmap image(String file) {
        Bitmap b = cache.get(file);
        if (b == null && (b = files.picture(file)) != null) cache.put(file, b);
        return b;
    }

    /** The sprites are drawn in two colours; swaps them for the ones from the config. */
    private Bitmap tint(Bitmap b) {
        if (config.iconInk == INK && config.iconAccent == ACCENT) return b;
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) {
            int q = px[i];
            /* white and red parts stay as they are */
            if (q >>> 24 == 0 || (q >> 16 & 255) > 90) continue;
            float k = clamp(((q >> 8 & 255) - 16) / 184f);
            px[i] = q & 0xFF000000 | Menu.mix(config.iconInk, config.iconAccent, k) & 0xFFFFFF;
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }

    void draw(Canvas canvas, Item item, float t) {
        c = canvas;
        String name = item.icon == null ? "" : item.icon;
        if (name.indexOf('.') >= 0) { picture(image(name), item.motion, t); return; }
        int ink = config.iconInk, accent = config.iconAccent;
        switch (name) {
            case "play": {
                /* the triangle nudges forward */
                float k = at(t, .07f, .34f), z = 1 + .12f * bump(k), b = .6f + .4f * over(at(t, 0, .2f));
                sprite("play_back", 0, 0, b, b, 0, at(t, 0, .05f));
                sprite("play_front", 9 * bump(k * 1.25f) * (1 - k * .4f) - 3 * bump((k - .7f) / .3f), 0, z, z, 0, at(t, .03f, .06f));
                break;
            }
            case "hdmi": {
                /* light runs along the socket */
                if (wipe(out(at(t, 0, .15f)))) { sprite("hdmi", 0, 0, 1, 1, 0, 1); c.restore(); }
                float k = at(t, .10f, .62f);
                if (k > 0 && k < 1) run(SOCKET, .55f + k * 1.25f, .24f * bump(k) + .02f);
                break;
            }
            case "gamepad": {
                /* the pad lands, the buttons get pressed */
                float k = out(at(t, 0, .17f)), b = bump(at(t, .15f, .16f)), q = 1 - .16f * bump(at(t, .30f, .16f)) - .10f * bump(at(t, .50f, .14f));
                sprite("gamepad_back", 0, -46 * (1 - k) + 4 * b, 1 + .08f * b, 1 - .10f * b, 0, at(t, 0, .05f));
                c.save(); c.translate(16.2f, -1.2f); sprite("gamepad_front", -16.2f * q, 1.2f * q - 46 * (1 - k) + 4 * b, q, q, 0, at(t, 0, .05f)); c.restore();
                break;
            }
            case "joystick": {
                /* the stick swings and settles */
                float w = sin(t * 19) * 26 * (float) Math.exp(-t * 4.6f) * at(t, 0, .05f), a = at(t, 0, .05f);
                c.save(); c.translate(-4.1f, 16); c.rotate(w); sprite("joystick_front", 4.1f, -16, 1, 1, 0, a); c.restore();
                sprite("joystick_back", 0, 0, 1, 1, 0, a);
                break;
            }
            case "grid":
                /* nine tiles fly together */
                for (int i = 0; i < 9; i++) {
                    float k = over(at(t, i * .026f, .17f)), q = 19.6f * (1 + (1 - k) * 1.7f);
                    if (k > 0) block((i % 3 - 1) * q, (i / 3 - 1) * q, 15.6f * k, 15.6f * k, 3.6f, GRID[i] == 1 ? accent : ink, 1);
                }
                break;
            case "gear":
                sprite("gear", 0, 0, 1, 1, -45 * (1 - over(at(t, 0, .30f))), at(t, 0, .05f));
                break;
            case "home": {
                float b = bump(at(t, .13f, .14f)), k = out(at(t, .02f, .14f));
                sprite("home_body", 0, 2 * b, 1, 1 - .05f * b, 0, at(t, 0, .07f));
                sprite("home_roof", 0, -44 * (1 - k) + 2 * b, 1, 1, -9 * (1 - k), at(t, .02f, .05f));
                break;
            }
            case "frame":
                sprite("frame_back", 26 * (1 - out(at(t, 0, .2f))), 0, 1, 1, 0, at(t, 0, .06f));
                sprite("frame_front", -52 * (1 - over(at(t, .04f, .24f))), 0, 1, 1, 0, at(t, .04f, .05f));
                break;
            case "photo":
                /* the mountains rise */
                c.save();
                c.clipRect(-60, -60, 60, 26);
                sprite("photo", 0, 60 * (1 - out(at(t, 0, .24f))), 1, 1, 0, 1);
                c.restore();
                break;
            case "music":
                for (int i = 0; i < 5; i++) {
                    float k = over(at(t, i * .03f, .18f)), w = t < 1.05f ? bump(at(t, .15f, .9f)) * sin(t * 19 + i * 1.7f) * 11 : 0;
                    block((i - 2) * 13.4f, 0, 8.6f, Math.max(6, (BARS[i] + w) * k), 4.3f, i % 2 == 1 ? accent : ink, at(t, i * .03f, .04f));
                }
                break;
            case "record": {
                if (wipe(out(at(t, 0, .16f)))) { sprite("record_back", 0, 0, 1, 1, 0, 1); c.restore(); }
                float on = t < .10f ? 0 : t < .5f && sin((t - .10f) * 31) <= -.2f ? .15f : 1, b = 1 + .1f * bump(at(t, .08f, .2f));
                sprite("record_front", 0, 0, b, b, 0, on);
                break;
            }
            case "help": {
                float b = .6f + .4f * over(at(t, 0, .2f)), k = over(at(t, .08f, .26f));
                sprite("help_back", 0, 0, b, b, 0, at(t, 0, .05f));
                sprite("help_front", 0, -16 * (1 - k), 1, 1, 46 * (1 - k), at(t, .08f, .05f));
                break;
            }
            case "clock": {
                /* the hands turn to the real time */
                float b = .7f + .3f * over(at(t, 0, .18f)), k = out(at(t, .03f, .52f)), a = at(t, .02f, .06f);
                sprite("clock", 0, 0, b, b, 0, at(t, 0, .05f));
                Calendar d = Calendar.getInstance();
                float m = d.get(Calendar.MINUTE) / 60f, h = (d.get(Calendar.HOUR) + m) / 12;
                c.save();
                c.translate(0, 3.3f);
                hand(m - 2 + 2 * k, 15.5f, 3.6f, accent, a);
                hand(h - 1 + k, 10, 4.6f, ink, a);
                c.restore();
                break;
            }
            case "bell": {
                float w = sin(t * 21) * 24 * (float) Math.exp(-t * 4.2f) * at(t, 0, .05f), a = at(t, 0, .05f);
                c.save(); c.translate(0, -27); c.rotate(-w * .9f); sprite("bell_back", 0, 27, 1, 1, 0, a); c.restore();
                c.save(); c.translate(0, -27); c.rotate(w); sprite("bell_front", 0, 27, 1, 1, 0, a); c.restore();
                break;
            }
            case "antenna":
                if (wipe(out(at(t, 0, .14f)))) { sprite("antenna_back", 0, 0, 1, 1, 0, 1); c.restore(); }
                for (int i = 0; i < 2; i++) {
                    float a = .10f + i * .10f, k = .5f + .5f * over(at(t, a, .2f)), q = (float) Math.cos((t - a) * 17);
                    c.save(); c.translate(0, -8); c.scale(k, k);
                    sprite(i == 0 ? "antenna_near" : "antenna_far", 0, 8, 1, 1, 0, at(t, a, .07f) * (t < .75f ? .55f + .45f * q * q : 1));
                    c.restore();
                }
                break;
            case "speaker": {
                float k = (.6f + .4f * over(at(t, 0, .2f))) * (1 + .09f * (bump(at(t, .16f, .13f)) + .7f * bump(at(t, .33f, .13f))));
                sprite("speaker", 0, 0, k, k, 0, at(t, 0, .05f));
                break;
            }
            case "globe": {
                float k = out(at(t, 0, .34f));
                sprite("globe", 0, 0, Math.max(.04f, (float) Math.abs(Math.cos((1 - k) * Math.PI * 1.5))), 1, 0, at(t, 0, .04f));
                break;
            }
            case "tv": {
                /* switches on like an old picture tube */
                float k = out(at(t, .05f, .16f)), w = out(at(t, 0, .09f));
                sprite("tv", 0, 0, .2f + .8f * w, .05f + .95f * k, 0, 1);
                if (k < 1) poly(config.glow, 1 - k, -34 * w, -2, 34 * w, -2, 34 * w, 2, -34 * w, 2);
                break;
            }
            case "bolt": {
                float k = out(at(t, .02f, .11f));
                sprite("bolt_back", 0, 0, 1, 1, 0, at(t, 0, .05f));
                sprite("bolt_front", 0, -54 * (1 - k), 1, 1 + .5f * (1 - k), 0, t > .12f && t < .17f ? 0 : k);
                break;
            }
            case "sliders":
                if (wipe(out(at(t, 0, .14f)))) { sprite("sliders", 0, 0, 1, 1, 0, 1); c.restore(); }
                for (int i = 0; i < 3; i++) {
                    float[] n = KNOBS[i];
                    float x = n[1] + (n[2] - n[1]) * over(at(t, .05f + i * .045f, .26f)), a = at(t, .03f + i * .03f, .05f);
                    dot(x, n[0], 9.6f, paper, a);
                    dot(x, n[0], 6.8f, i == 1 ? accent : ink, a);
                }
                break;
            case "voice": {
                float b = .3f + .7f * over(at(t, 0, .2f));
                c.save(); c.translate(-18, 28); c.scale(b, b); sprite("voice", 18, -28, 1, 1, 0, at(t, 0, .05f)); c.restore();
                for (int i = 0; i < 5; i++) {
                    float k = over(at(t, .10f + i * .025f, .18f)), w = t < 1.1f ? bump(at(t, .2f, .9f)) * sin(t * 17 + i * 1.4f) * 7 : 0;
                    block((i - 2) * 8.4f, -4, 4.6f, Math.max(4.6f, (TALK[i] + w) * k), 2.3f, i == 2 ? accent : 0xFFFFFFFF, at(t, .1f + i * .025f, .04f));
                }
                break;
            }
            case "shop": {
                float b = bump(at(t, .14f, .13f)), k = out(at(t, .02f, .15f));
                sprite("shop_body", 0, 1.5f * b, 1, 1 - .04f * b, 0, at(t, 0, .06f));
                sprite("shop_awning", 0, -40 * (1 - k) + 1.5f * b, 1, 1, 0, at(t, .02f, .05f));
                break;
            }
            default:
                /* an app without an icon in the config: its own launcher icon in a dark ring */
                if (wipe(out(at(t, 0, .22f)))) {
                    dot(0, 0, 40, ink, 1);
                    if (item.own != null) { r.set(-26, -26, 26, 26); p.setColor(0xFFFFFFFF); c.drawBitmap(item.own, null, r, p); }
                    else dot(0, 0, 12, accent, 1);
                    c.restore();
                }
        }
    }

    /** An image from the config, fitted into the disc. */
    private void picture(Bitmap b, String motion, float t) {
        if (b == null) return;
        float x = 0, y = 0, z = 1, deg = 0, squash = 0, w = b.getWidth(), h = b.getHeight(), k = 64 / Math.max(w, h);
        boolean cut = false;
        switch (motion) {
            case "drop": y = -46 * (1 - out(at(t, 0, .17f))); squash = bump(at(t, .15f, .16f)); y += 4 * squash; break;
            case "spin": z = over(at(t, 0, .28f)); deg = -90 * (1 - z); z = .55f + .45f * z; break;
            case "pop": z = (.6f + .4f * over(at(t, 0, .2f))) * (1 + .09f * bump(at(t, .16f, .16f))); break;
            default: cut = true;
        }
        if (cut && !wipe(out(at(t, 0, .26f)))) return;
        c.save();
        c.translate(x, y);
        c.rotate(deg);
        c.scale(z * (1 + .08f * squash), z * (1 - .10f * squash));
        r.set(-w * k / 2, -h * k / 2, w * k / 2, h * k / 2);
        p.setColor(0xFFFFFFFF);
        p.setAlpha(cut ? 255 : alpha(at(t, 0, .05f)));
        c.drawBitmap(b, null, r, p);
        c.restore();
        if (cut) c.restore();
    }

    /* ---------------------------------------------------------------- parts */

    private static float at(float t, float from, float d) { return clamp((t - from) / d); }
    private static int alpha(float a) { return Math.round(255 * clamp(a)); }
    private static float sin(float a) { return (float) Math.sin(a); }

    /** A slanted mask from left to right. False: nothing to draw yet. True: draw, then call restore(). */
    private boolean wipe(float k) {
        if (k <= 0) return false;
        c.save();
        if (k < 1) {
            float x = -75 + k * 150;
            path.rewind();
            path.moveTo(-80, -60); path.lineTo(x + 28, -60); path.lineTo(x - 28, 60); path.lineTo(-80, 60); path.close();
            c.clipPath(path);
        }
        return true;
    }

    private void sprite(String n, float dx, float dy, float sx, float sy, float deg, float a) {
        Bitmap b = sprite(n);
        if (b == null || a < .01f) return;
        c.save();
        c.translate(dx, dy);
        c.rotate(deg);
        c.scale(sx, sy);
        r.set(-50, -50, 50, 50);
        p.setColor(0xFFFFFFFF);
        p.setAlpha(alpha(a));
        c.drawBitmap(b, null, r, p);
        c.restore();
    }

    private void poly(int color, float a, float... q) {
        if (a < .01f) return;
        path.rewind();
        path.moveTo(q[0], q[1]);
        for (int i = 2; i < q.length; i += 2) path.lineTo(q[i], q[i + 1]);
        path.close();
        p.setColor(color); p.setAlpha(alpha(a));
        c.drawPath(path, p);
    }

    private void block(float x, float y, float w, float h, float rad, int color, float a) {
        if (a < .01f || w < .1f || h < .1f) return;
        p.setColor(color); p.setAlpha(alpha(a));
        r.set(x - w / 2, y - h / 2, x + w / 2, y + h / 2);
        rad = Math.min(rad, Math.min(w, h) / 2);
        c.drawRoundRect(r, rad, rad, p);
    }

    private void dot(float x, float y, float rad, int color, float a) {
        if (a < .01f) return;
        p.setColor(color); p.setAlpha(alpha(a));
        c.drawCircle(x, y, rad, p);
    }

    private void hand(float turn, float len, float width, int color, float a) {
        double q = turn * Math.PI * 2;
        s.setColor(color); s.setAlpha(alpha(a)); s.setStrokeWidth(width);
        c.drawLine(0, 0, (float) Math.sin(q) * len, (float) -Math.cos(q) * len, s);
    }

    /** A piece of light runs along a closed outline. */
    private void run(float[] q, float k, float len) {
        int n = q.length / 2;
        float sum = 0;
        float[] l = new float[n];
        for (int i = 0; i < n; i++) { int j = (i + 1) % n; l[i] = (float) Math.hypot(q[j * 2] - q[i * 2], q[j * 2 + 1] - q[i * 2 + 1]); sum += l[i]; }
        path.rewind();
        for (int m = 0; m <= 14; m++) {
            float d = k - len + len * m / 14;
            d = (d % 1 + 1) % 1 * sum;
            int i = 0;
            while (i < n - 1 && d > l[i]) d -= l[i++];
            int j = (i + 1) % n;
            float u = Math.min(1, d / l[i]), x = q[i * 2] + (q[j * 2] - q[i * 2]) * u, y = q[i * 2 + 1] + (q[j * 2 + 1] - q[i * 2 + 1]) * u;
            if (m == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        s.setColor(config.glow); s.setAlpha(255); s.setStrokeWidth(6.4f); c.drawPath(path, s);
        s.setColor(0xFFFFFFFF); s.setAlpha(255); s.setStrokeWidth(3); c.drawPath(path, s);
    }
}
