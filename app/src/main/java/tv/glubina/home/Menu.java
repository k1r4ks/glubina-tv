package tv.glubina.home;

import static tv.glubina.home.Motion.clamp;
import static tv.glubina.home.Motion.lerp;
import static tv.glubina.home.Motion.out;
import static tv.glubina.home.Motion.smooth;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * The menu: input, movement and drawing. The water and the character behind it are drawn by {@link Water}.
 * All coordinates are on a 1920 x 1080 sheet, whatever the resolution of the TV.
 */
final class Menu {
    static final int LEFT = 0, RIGHT = 1, UP = 2, DOWN = 3, OK = 4, BACK = 5;

    /** What the menu cannot do itself. */
    interface Host {
        /** Events: boot, move, ok, open, back, edge. */
        void sound(String event, int variant);
        /** Starts the line. Returns the text of the error, or null. */
        String open(Item item);
        /** The port was chosen for the line whose OK was held. Returns the text to show. */
        String assign(Item port);
        /** The list of ports for the HDMI line whose OK is held, or null. */
        Folder ports(Item item);
        /** OK is held on an app. */
        void hold(Item item);
        void flip(Item item);
        /** For the screen reader. */
        void say(String text);
    }

    /** What the background needs to know about the menu: shift of the layers, brightness while starting, share of day and night. */
    interface Backdrop { void set(float x, float y, float light, float day, float night); boolean ready(); }

    private static final float W = 1920, H = 1080;
    /** Tilt of the lines, degrees. */
    private static final float TILT = -8;
    /** Size of the menu lettering before a line is stretched to its place. */
    private static final float SIZE = 110;
    /** Length of the impulse around a new line and of the wave between lists, seconds. The lists swap at MIDDLE. */
    private static final float IMPULSE = .34f, WAVE = .31f, MIDDLE = .15f;

    /* parts of the selected plate, from back to front */
    private static final int BLADE = 0, RED = 1, SHADE = 2, EDGE = 3, SHARD = 4, LINE = 5, PARTS = 6;
    /* how long each part opens and how long it waits before that */
    private static final float[] OPENS = {.16f, .17f, .17f, .15f, .18f, .20f}, WAITS = {0, .04f, .015f, .02f, .05f, .03f};
    /* the plate stretched over the whole screen before the wave */
    private static final float[] FULL = {-900, -190, 2700, -420, 2700, 170, -900, 330}, FULL_RED = {-900, 120, 2700, -120, 2700, 300, 2700, 320, -900, 470},
            FULL_LINE = {-900, -220, 2700, -460, 2700, 200, -900, 360};

    /** Corners of a part for a word that is w wide. */
    private static float[] shape(int part, float w) {
        switch (part) {
            case BLADE: return new float[]{-86, -74, w + 138, -126, w + 24, 57, -70, 94};
            case RED: return new float[]{-164, 68, w - 72, 68 - 148 * (w + 92) / (w + 284), w + 120, -80, w - 2, 96, -86, 132};
            case SHADE: return new float[]{-146, 32, w + 80, -122, w - 36, 94, -170, 142};
            case EDGE: return new float[]{-86, -74, -22, -78, -86, 72, -146, 82};
            case SHARD: return new float[]{-140, -24, -67, -50, -140, 40};
            default: return new float[]{-114, -4, w + 100, -140, w - 8, 2, -18, 122};
        }
    }

    /** Where a part comes from and where it goes. dir: 1 down the list, -1 up. */
    private static float[] seed(int part, float w, int dir) {
        boolean down = dir > 0;
        switch (part) {
            case BLADE: return down ? new float[]{-150, -112, w * .34f, -140, w * .30f, -130, -150, -104} : new float[]{w * .70f, 104, w + 190, 62, w + 176, 72, w * .66f, 118};
            case RED: return down ? new float[]{-210, -70, w * .1f, -104, w * .2f, -110, w * .14f, -98, -190, -62} : new float[]{w * .8f, 120, w + 90, 84, w + 170, 70, w + 150, 82, w * .84f, 128};
            case SHADE: return down ? new float[]{-170, -90, w * .3f, -130, w * .26f, -118, -170, -80} : new float[]{w * .7f, 112, w + 160, 70, w + 150, 84, w * .66f, 124};
            case EDGE: return down ? new float[]{-150, -112, -120, -114, -140, -100, -160, -98} : new float[]{w * .5f, 104, w * .54f, 102, w * .5f, 112, w * .46f, 114};
            case SHARD: return down ? new float[]{-210, -60, -190, -66, -210, -50} : new float[]{w + 190, 40, w + 210, 34, w + 190, 50};
            default: return down ? new float[]{-160, -116, w * .3f, -146, w * .26f, -134, -160, -106} : new float[]{w * .7f, 108, w + 196, 64, w + 180, 76, w * .66f, 120};
        }
    }

    /** Scale of the lettering, widest ordinary word, widest selected word. */
    private static float[] sizes(Folder.Layout l) {
        switch (l) {
            case PORTS: return new float[]{1.06f, 540, 590};
            case FAN: return new float[]{.80f, 640, 700};
            case WHEEL: return new float[]{.86f, 620, 690};
            default: return new float[]{1, 640, 770};
        }
    }

    /** One line on the screen. */
    private final class Row {
        final Item it;
        final Labels.Label name;
        final Motion.Spring y = new Motion.Spring(0, 560, 42), x = new Motion.Spring(0, 560, 42), r = new Motion.Spring(TILT, 420, 38);
        /** 0 ordinary, 1 selected: drives the size of the word. */
        final Motion.Spring z = new Motion.Spring(0, 470, 25);
        /** Opacity, focus, note under the line, red strip. */
        final Motion.Tween a = new Motion.Tween(0), f = new Motion.Tween(0), d = new Motion.Tween(0), red = new Motion.Tween(0);
        final Motion.Shape[] p = new Motion.Shape[PARTS];
        final float sx0, sy0, sx1, sy1, w;

        Row(Item item, Folder.Layout layout) {
            it = item;
            name = titles.get(config.caps(item.title), item.spacing);
            float[] q = sizes(layout);
            float own = Math.max(1, name.width);
            sx0 = Math.min(.98f, q[1] / own) * q[0];
            sy0 = .80f * q[0];
            sx1 = Math.min(1.5f, q[2] / own);
            sy1 = 1.34f * Math.min(1, .55f + .45f * sx1 / 1.1f);
            w = own * sx1;
            for (int k = 0; k < PARTS; k++) p[k] = new Motion.Shape(seed(k, w, 1));
        }

        /** The plate opens in 160 ms, the red strip follows 40 ms later, the note 55 ms later. */
        void focus(int dir) {
            for (int k = 0; k < PARTS; k++) {
                if (f.x < .02f) p[k].set(seed(k, w, dir));
                p[k].to(shape(k, w), OPENS[k], WAITS[k]);
            }
            f.to(1, .10f, 0); red.to(1, .05f, .04f); d.to(1, .15f, .055f);
            z.to = 1; z.v += 3.2f;
        }

        void blur(int dir) {
            for (int k = 0; k < PARTS; k++) p[k].to(seed(k, w, -dir), .08f, 0);
            f.to(0, .08f, 0); red.to(0, .06f, 0); d.to(0, .035f, 0);
            z.to = 0;
        }

        /** Stretches over the whole screen before the wave. */
        void grow() {
            p[BLADE].to(FULL, .17f, 0); p[RED].to(FULL_RED, .17f, .02f); p[LINE].to(FULL_LINE, .17f, 0);
            d.to(0, .05f, 0);
            z.to = 1.12f; z.v += 2;
        }

        /** Gathers back on return. */
        void shrink() {
            p[BLADE].set(FULL); p[RED].set(FULL_RED);
            for (int k = 0; k < PARTS; k++) p[k].to(shape(k, w), .2f, k == RED ? .03f : 0);
            f.set(1); red.set(1); z.set(1); d.set(0); d.to(1, .15f, .12f);
            x.set(x.to); a.set(a.b);
        }

        void step(float h) {
            y.step(h); x.step(h); r.step(h); z.step(h); a.step(h); f.step(h); d.step(h); red.step(h);
            for (Motion.Shape q : p) q.step(h);
        }

        boolean still() {
            if (!(y.still(.05f) && x.still(.05f) && r.still(.01f) && z.still(.0008f) && a.done() && f.done() && d.done() && red.done())) return false;
            for (Motion.Shape q : p) if (!q.done()) return false;
            return true;
        }
    }

    /** One open list. */
    private final class Section {
        final Folder folder;
        final List<Row> rows = new ArrayList<>();
        /** Follows the selected line, moves the drawing behind the list. */
        final Motion.Spring g = new Motion.Spring(0, 150, 17);
        int cur;

        Section(Folder folder) { this.folder = folder; fill(); }

        void fill() {
            rows.clear();
            for (Item i : folder.items) rows.add(new Row(i, folder.layout));
            cur = Math.max(0, Math.min(cur, rows.size() - 1));
        }

        /** Gives every line its place. Change the numbers here to change the composition of a list. */
        void place(boolean now) {
            int n = rows.size();
            for (int i = 0; i < n; i++) {
                Row r = rows.get(i);
                /* d: distance from the selected line, m: distance from the middle of the list */
                float d = i - cur, m = i - (n - 1) / 2f, e = Math.abs(d), s = Math.signum(d), x, y, tilt = TILT, a = 1;
                switch (folder.layout) {
                    case POSTER: {
                        float pitch = n > 5 ? 94 : 116, middle = n > 5 ? 574 : 556;
                        x = 250 - 40 * m + (d == 0 ? -8 + 16 * m : 0);
                        y = middle + pitch * m + (d < 0 ? -64 : d > 0 ? 102 : 0);
                        break;
                    }
                    case PORTS: {
                        boolean many = n > 3;
                        x = 436 - (many ? 40 : 62) * m + (d == 0 ? 10 : 0);
                        y = (many ? 538 : 566) + (many ? 148 : 226) * m + (d < 0 ? many ? -34 : -20 : d > 0 ? many ? 66 : 26 : 0);
                        break;
                    }
                    case FAN:
                        x = 262 - 24 * d - 3.2f * d * d;
                        y = 552 + (d == 0 ? 0 : s * (d < 0 ? 146 : 212) + s * (e - 1) * 94) + (d < 0 ? -e * 2 : 0);
                        tilt = TILT - d * 1.72f;
                        a = e > 4 ? 0 : 1 - .13f * Math.max(0, e - 1);
                        break;
                    default:
                        x = 226 + 27 * d;
                        y = 552 + (d == 0 ? 0 : s * (d < 0 ? 150 : 216) + s * (e - 1) * 102);
                        tilt = TILT + d * .69f;
                        a = e > 4 ? 0 : 1 - .10f * Math.max(0, e - 1);
                }
                if (folder.layout != Folder.Layout.POSTER) a *= smooth((y - 196) / 60) * smooth((968 - y) / 70);
                r.y.to = y; r.x.to = x; r.r.to = tilt + r.it.tilt;
                if (now) { r.y.set(y); r.x.set(x); r.r.set(r.r.to); r.a.set(a); }
                else if (r.a.b != a) r.a.to(a, .14f, 0);
            }
            g.to = cur;
            if (now) g.set(cur);
        }

        Row row() { return rows.get(cur); }
    }

    private final Host host;
    private final Config config;
    private final Icons icons;
    private final Labels titles, big, numbers, outlines, clocks, days, dates, notes, ports, hints, keys, messages;
    private Backdrop back;
    /** The still picture of the light mode; null while the graphics chip draws the background. */
    private Bitmap still;
    private ColorFilter light;

    private Section sec;
    private final List<Section> stack = new ArrayList<>();
    private float waveT = -1;
    private int waveDir;
    private boolean waveDone;
    private Runnable waveMid;
    /** The line that is being started, its splash covers the screen. */
    private Item open;
    private String openText = "";
    private float openT;
    private boolean started;
    private Row fxRow;
    private float fxT = 9;
    private int fxDir, fxN;
    private Item badge;
    private float badgeT = 9;
    private final Motion.Spring shiftX = new Motion.Spring(0, 60, 13), shiftY = new Motion.Spring(0, 60, 13);
    private float bootT = 9, waiting;
    private boolean greeted = true;
    private String message = "";
    private float messageT = 99;
    private String time = "", week = "", date = "";
    private float day = -1, night, dayTo, nightTo, moon = .5f;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), s = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private Bitmap crest, tail, gear, clock;
    private Canvas c;

    Menu(Host host, Config config, Typeface title, Typeface text, Icons icons) {
        this.host = host;
        this.config = config;
        this.icons = icons;
        titles = new Labels(title, SIZE, 1.35f, 0, 0); big = new Labels(title, SIZE, 2, 0, -2);
        numbers = new Labels(title, 236, 1, 0, 0); outlines = new Labels(title, 236, 1, 5, 0);
        clocks = new Labels(title, 122, 1, 0, -4); days = new Labels(title, 45, 1, 0, .5f); dates = new Labels(text, 27, 1, 0, 1.2f);
        notes = new Labels(text, 30, 1, 0, -.3f); ports = new Labels(text, 27, 1, 0, -.3f); hints = new Labels(text, 26, 1, 0, 0);
        keys = new Labels(text, 25, 1, 0, 0); messages = new Labels(text, 32, 1, 0, 0);
        s.setStyle(Paint.Style.STROKE);
        prepareWave();
        sec = new Section(config.root);
        sec.cur = config.start;
        sec.place(true);
        sec.row().focus(1);
        show(sec.row().it, 0);
    }

    /** Draws the lettering of a list in advance. May be called off the main thread. */
    void warm(List<Item> items) { for (Item i : items) titles.get(config.caps(i.title), i.spacing); }

    /** The live background or, in light mode, a still picture. */
    void backdrop(Backdrop b, Bitmap picture) { back = b; still = picture; }

    /* ---------------------------------------------------------------- input */

    private void show(Item i, float t) { badge = i; badgeT = t; }

    /** The lines run in one after another. */
    private void arrive(int dir, boolean returning) {
        if (sec.rows.isEmpty()) return;
        for (int i = 0; i < sec.rows.size(); i++) {
            Row r = sec.rows.get(i);
            int d = Math.abs(i - sec.cur);
            float a = r.a.b;
            if (a <= 0) continue;
            r.a.set(0); r.a.to(a, .16f, .03f + d * .028f);
            r.x.x = r.x.to - dir * (150 + d * 46); r.x.v = 0;
        }
        Row r = sec.row();
        if (returning) r.shrink(); else r.focus(dir);
        show(r.it, -.06f);
    }

    void key(int k) {
        if (bootT < .5f || waveT >= 0 && !waveDone) return;
        if (open != null) { if (k == BACK) { host.sound("back", 0); close(); } return; }
        int n = sec.rows.size();
        if (k == BACK || k == LEFT) {
            if (stack.isEmpty()) { if (k == LEFT) host.sound("edge", 0); }
            else { host.sound("back", 0); up(); }
            return;
        }
        if (n == 0) { host.sound("edge", 0); return; }
        if (k == UP || k == DOWN) { if (n > 1) select((sec.cur + (k == DOWN ? 1 : -1) + n) % n); else host.sound("edge", 0); return; }
        final Row r = sec.row();
        final Item it = r.it;
        if (it.kind == Item.Kind.SWITCH) {
            host.flip(it);
            host.sound("move", 0); host.say(it.title + ". " + it.subtitle);
            r.d.set(0); r.d.to(1, .18f, 0); r.z.v += 4;
            pulse(r, 1); show(it, 0);
            return;
        }
        if (it.kind == Item.Kind.PORT) {
            host.sound("ok", 0);
            message(host.assign(it));
            up();
            return;
        }
        fxT = 9;
        if (it.folder != null) { host.sound("ok", 0); host.say(it.title); enter(it.folder); return; }
        host.sound("open", 0);
        host.say(it.title);
        r.grow();
        wave(1, () -> {
            open = it; openT = 0; started = false;
            openText = it.kind == Item.Kind.HDMI ? config.text("switching", it.shown) : config.text("opening");
        });
    }

    private void enter(final Folder f) {
        sec.row().grow();
        wave(1, () -> { stack.add(sec); sec = new Section(f); sec.place(true); arrive(1, false); });
    }

    private void select(int i) {
        int old = sec.cur, dir = i > old ? 1 : -1;
        sec.row().blur(dir);
        sec.cur = i;
        sec.place(false);
        Row r = sec.row();
        /* from the last line to the first one: distant lines must not fly across the whole screen */
        if (Math.abs(i - old) > 1 && sec.rows.size() > 6) for (Row q : sec.rows) if (q.a.x < .05f) { q.y.set(q.y.to); q.y.x -= dir * 60; q.x.set(q.x.to); }
        r.focus(dir);
        pulse(r, dir);
        show(r.it, 0);
        shiftX.v -= dir * 22; shiftY.v += dir * 64;
        host.sound("move", i);
        host.say(r.it.title);
    }

    private void pulse(Row r, int dir) { fxRow = r; fxDir = dir; fxT = 0; fxN = (fxN + 1) % 1000; }

    private void wave(int dir, Runnable mid) { waveT = 0; waveDir = dir; waveDone = false; waveMid = mid; }

    private void up() { wave(-1, () -> { sec = stack.remove(stack.size() - 1); sec.place(true); arrive(-1, true); }); }

    private void close() { wave(-1, () -> { open = null; sec.place(true); arrive(-1, true); }); }

    /** OK is held down. */
    void hold() {
        if (bootT < .5f || waveT >= 0 || open != null || sec.rows.isEmpty()) return;
        Item a = sec.row().it;
        if (a.kind == Item.Kind.HDMI) {
            Folder f = host.ports(a);
            if (f == null) return;
            host.sound("ok", 0);
            message(f.title);
            enter(f);
        } else if (a.kind == Item.Kind.APP) host.hold(a);
    }

    /** The Home button: fold everything. */
    void home() {
        if (open == null && stack.isEmpty()) return;
        wave(-1, () -> {
            open = null;
            if (!stack.isEmpty()) sec = stack.get(0);
            stack.clear();
            sec.place(true);
            arrive(-1, true);
        });
    }

    /** The screen is visible again after an app. The app may have covered the menu in the middle of the wave. */
    void resume() { if (open != null && (waveT < 0 || waveDone)) close(); }

    void boot() { bootT = 0; waiting = 0; sec.place(true); arrive(1, false); badgeT = -.75f; greeted = false; }

    void message(String m) { message = m.length() > 110 ? m.substring(0, 109) + "…" : m; messageT = 0; host.say(m); }

    /** The contents of a folder have changed. */
    void changed(Folder f) {
        if (sec.folder != f) { for (Section q : stack) if (q.folder == f) q.fill(); return; }
        boolean same = sec.rows.size() == f.items.size();
        for (int i = 0; same && i < sec.rows.size(); i++) same = sec.rows.get(i).it == f.items.get(i);
        if (same) return;
        boolean empty = sec.rows.isEmpty();
        sec.fill();
        sec.place(true);
        if (sec.rows.isEmpty()) return;
        if (empty) arrive(1, false);
        else { sec.row().focus(1); show(sec.row().it, 9); }
    }

    /** By day the light is closer to turquoise, in the evening deep blue, at night indigo. */
    void time(String time, String week, String date) {
        this.time = time; this.week = config.caps(week); this.date = config.caps(date);
        Calendar n = Calendar.getInstance();
        float h = n.get(Calendar.HOUR_OF_DAY) + n.get(Calendar.MINUTE) / 60f;
        dayTo = config.daylight ? smooth((h - 6.5f) / 3) * (1 - smooth((h - 16) / 3)) : 0;
        nightTo = config.daylight ? Math.max(1 - smooth((h - 5) / 2.5f), smooth((h - 21) / 2.2f)) : 0;
        if (day < 0) { day = dayTo; night = nightTo; }
        /* the same as the end of water.frag, for the still picture */
        float q = nightTo * .75f, d = dayTo * .6f;
        light = q + d < .01f ? null : new ColorMatrixColorFilter(new float[]{
                (1 + .25f * d) * (1 - .50f * q), 0, 0, 0, 5.6f * q,
                0, (1 + .36f * d) * (1 - .50f * q), 0, 0, 11 * d + q,
                0, 0, (1 + .10f * d) * (1 - .20f * q), 0, 9 * d + 10 * q,
                0, 0, 0, 1, 0});
        /* the real phase of the moon: 0 new, .5 full */
        double a = (n.getTimeInMillis() / 1000.0 - 947182440) / 2551442.9;
        moon = (float) (a - Math.floor(a));
        clock = null;
    }

    /** False: nothing moves, there is no need to draw. */
    boolean busy() {
        if (bootT < 2 || waveT >= 0 || fxT < IMPULSE || badgeT < Icons.LONGEST || messageT < 3.4f || open != null) return true;
        if (Math.abs(day - dayTo) + Math.abs(night - nightTo) > .004f) return true;
        if (!(shiftX.still(.04f) && shiftY.still(.04f) && sec.g.still(.003f))) return true;
        for (Row r : sec.rows) if (!r.still()) return true;
        return false;
    }

    /* ---------------------------------------------------------------- frame */

    private void step(float h) {
        /* start together with the first frame of the background */
        if (bootT < .02f && back != null && !back.ready() && waiting < 1.2f) { waiting += h; h = 0; }
        else if (!greeted) { greeted = true; host.sound("boot", 0); }
        bootT = Math.min(9, bootT + h);
        for (Row r : sec.rows) r.step(h);
        sec.g.step(h);
        fxT = Math.min(9, fxT + h);
        badgeT = Math.min(9, badgeT + h);
        messageT = Math.min(99, messageT + h);
        shiftX.to = stack.size() * -9 + (open != null ? -14 : 0);
        shiftY.to = -(sec.cur - (sec.rows.size() - 1) / 2f) * (sec.rows.size() > 6 ? 1.6f : 3.5f);
        shiftX.step(h); shiftY.step(h);
        float k = 1 - (float) Math.exp(-h * 2.4f);
        day += (dayTo - day) * k;
        night += (nightTo - night) * k;
        if (open != null) {
            openT += h;
            if (!started && openT > .03f) {
                started = true;
                String error = host.open(open);
                if (error != null) { host.sound("back", 0); close(); message(error); }
            }
            /* the app never appeared: bring the menu back instead of hanging on the splash */
            else if (started && openT > 6 && waveT < 0) close();
        }
        if (waveT >= 0) {
            waveT += h;
            if (!waveDone && waveT >= MIDDLE) { waveDone = true; waveMid.run(); }
            if (waveT >= WAVE) waveT = -1;
        }
    }

    void frame(Canvas canvas, int width, int height, float dt) {
        step(Math.min(.05f, dt) * config.speed);
        c = canvas;
        float k = Math.min(width / W, height / H), lum = out(clamp(bootT / .7f));
        if (back != null) back.set(shiftX.x, shiftY.x, lum, Math.max(0, day), night);
        c.save();
        c.translate((width - W * k) / 2, (height - H * k) / 2);
        c.scale(k, k);
        if (still != null) {
            rect.set(0, 0, W, H);
            p.setColor(0xFFFFFFFF);
            p.setColorFilter(light);
            c.drawBitmap(still, null, rect, p);
            p.setColorFilter(null);
            if (lum < .99f) { p.setColor(0xFF000000); p.setAlpha(alpha(1 - lum)); c.drawRect(0, 0, W, H, p); }
        }
        draw();
        c.restore();
    }

    private void draw() {
        float k = out(clamp((bootT - .35f) / .4f));
        int sky = mix(mix(config.sky, config.skyDay, Math.max(0, day)), config.skyNight, night), shade = mix(config.shadow, config.ink, night);
        icons.paper = open != null || !config.daylight ? config.white : mix(mix(0xFFEBEDF3, 0xFFFFFFFF, Math.max(0, day)), 0xFF9896D6, night);
        if (open != null) drawSplash();
        else {
            drawBehind(sky);
            if (config.badge) drawBadge();
            /* the selected line goes last, over its neighbours */
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i < sec.rows.size(); i++) {
                if ((i == sec.cur) != (pass == 1)) continue;
                if (bootT < 1.4f && bootT < .45f + Math.abs(i - sec.cur) * .05f) continue;
                drawRow(sec.rows.get(i), sky, shade);
            }
            if (fxT < IMPULSE) drawImpulse();
            if (config.clock) drawClock(k);
            if (sec.rows.isEmpty()) messages.draw(c, messages.get(config.text("loading")), 250, 560, config.white, k);
            if (config.hints) drawHints(k);
        }
        if (waveT >= 0) drawWave(waveT / WAVE, waveDir);
        if (messageT < 3.4f) drawMessage();
    }

    private void drawRow(Row r, int sky, int shade) {
        float a = r.a.x;
        if (a < .01f) return;
        float f = r.f.x, z = r.z.x, sx = lerp(r.sx0, r.sx1, z), sy = lerp(r.sy0, r.sy1, z);
        int white = config.white;
        c.save();
        c.translate(r.x.x, r.y.x);
        c.rotate(r.r.x);
        boolean port = r.it.shown > 0 && sec.folder.layout == Folder.Layout.PORTS;
        if (port) {
            String q = String.valueOf(r.it.shown);
            float b = a * (.55f + .45f * f);
            c.save();
            c.skew(-.22f, 0);
            if (sec.rows.size() > 3) { c.translate(-100, 0); c.scale(.64f, .64f); }
            numbers.draw(c, numbers.get(q), -318, 0, mix(config.deep, config.electric, f), b);
            outlines.draw(c, outlines.get(q), -318, 0, f > .5f ? white : sky, b);
            c.restore();
        }
        if (f > .01f) {
            float v = a * Math.min(1, f * 2.5f);
            poly(r.p[SHADE].x, config.ink, v);
            poly(r.p[RED].x, config.red, v * r.red.x);
            line(r.p[LINE].x, config.sky, 3.5f, v * .9f);
            poly(r.p[SHARD].x, white, v);
            poly(r.p[BLADE].x, white, v);
            poly(r.p[EDGE].x, config.edge, v);
        }
        float d = r.d.x;
        String note = r.it.subtitle;
        if (!note.isEmpty()) {
            if (d > .01f) {
                Labels.Label l = notes.get(note);
                float w = l.width, x = 8 - 34 * (1 - d), y = 136;
                quad(config.ink, a * d, x - 24, y - 26, x + w + 62, y - 26, x + w + 34, y + 26, x - 40, y + 26);
                notes.draw(c, l, x + 2, y, white, a * d);
            } else if (port && f < .5f) ports.draw(c, ports.get(note), 6, 74, white, a * .85f * (1 - f * 2));
        }
        if (f < .98f) {
            c.save();
            c.skew(r.it.slant, 0);
            c.scale(sx, sy);
            titles.draw(c, r.name, 0, 6 / sy, shade, a * (1 - f));
            titles.draw(c, r.name, 0, 0, mix(sky, white, f), a);
            c.restore();
        }
        if (f > .01f) {
            c.save();
            /* while the plate opens, the letters turn dark only where it already is */
            if (f < .98f || !r.p[BLADE].done()) { trace(r.p[BLADE].x); c.clipPath(path); }
            c.skew(r.it.slant, 0);
            c.scale(sx, sy);
            titles.draw(c, r.name, 0, 0, config.ink, a);
            c.restore();
        }
        c.restore();
    }

    private static float random(double n) { double x = Math.sin(n * 127.1 + 311.7) * 43758.5453; return (float) (x - Math.floor(x)); }

    /** A short impulse around the new line: the outline spreads, splinters fly in the direction of the movement. */
    private void drawImpulse() {
        float k = fxT / IMPULSE, w = fxRow.w, e = out(k), gx = 1 + .05f * e, gy = 1 + .62f * e;
        int white = config.white, sky = config.sky;
        c.save();
        c.translate(fxRow.x.x, fxRow.y.x);
        c.rotate(fxRow.r.x);
        float[] o = shape(BLADE, w);
        for (int i = 0; i < 8; i += 2) { o[i] = w / 2 + (o[i] - w / 2) * gx; o[i + 1] = -10 + (o[i + 1] + 10) * gy; }
        line(o, k < .4f ? white : sky, 7 * (1 - k) + 1, (1 - k) * .9f);
        for (int i = 0; i < 9; i++) {
            float a = random(fxN * 13 + i), b = random(fxN * 7 + i * 3 + 1);
            boolean right = i < 6;
            float x0 = right ? w + 96 : -120, y0 = right ? -70 + a * 70 : 20 + a * 60, angle = (right ? -.5f + a * .95f : (float) Math.PI - .4f + a * .8f) + fxDir * .25f, v = 70 + b * 210;
            float x = x0 + cos(angle) * v * e, y = y0 + sin(angle) * v * e, z = (7 + b * 19) * (1 - k), q = angle + a * 2 + k * 2;
            triangle(i % 3 == 0 ? white : i % 3 == 1 ? sky : config.red, 1, x + cos(q) * z * 1.7f, y + sin(q) * z * 1.7f, x + cos(q + 2.3f) * z, y + sin(q + 2.3f) * z, x + cos(q - 2.3f) * z, y + sin(q - 2.3f) * z);
        }
        for (int i = 0; i < 3; i++) {
            float y = fxDir * (-120 - i * 26), x = -160 + e * (w * .7f + i * 120), l = (230 + i * 70) * (1 - k);
            triangle(i == 1 ? white : sky, (1 - k) * .8f, x - l, y, x, y - 3, x, y + 3);
        }
        c.restore();
    }

    /** Lays a circle with a radius of 50 exactly onto the round badge of the picture; vertical lines stay vertical. */
    private void disc(float x, float y, float k) {
        c.translate(x, y);
        c.skew(0, config.badgeSlope);
        c.scale(config.badgeW / 50 * k, config.badgeH / 50 * k);
    }

    private void drawIcon(Item i, float t) {
        /* icons that fly in must not run over the rim; an octagon is much cheaper to clip than a circle */
        if (t < Icons.LONGEST) {
            path.rewind();
            for (int k = 0; k < 8; k++) { float a = (k + .5f) * .7854f, x = cos(a) * 53, y = sin(a) * 53; if (k == 0) path.moveTo(x, y); else path.lineTo(x, y); }
            path.close();
            c.clipPath(path);
        }
        c.scale(1.12f, 1.12f);
        icons.draw(c, i, t);
    }

    private void drawBadge() {
        c.save();
        disc(config.badgeX, config.badgeY, 1);
        if (badgeT >= 0 && badgeT < .42f) {
            float k = badgeT / .42f, o = out(k);
            stroke(config.glow, 5.6f * (1 - k) + .7f, 1 - k); c.drawCircle(0, 0, 54 + 36 * o, s);
            stroke(config.white, 2, (1 - k) * .55f); c.drawCircle(0, 0, 54 + 64 * o, s);
        }
        if (badgeT >= 0) drawIcon(badge, badgeT);
        c.restore();
    }

    /** The clock changes once a minute, so it is drawn once a minute. */
    private void drawClock(float k) {
        if (clock == null) {
            clock = Bitmap.createBitmap(1000, 200, Bitmap.Config.ARGB_8888);
            Canvas on = c;
            c = new Canvas(clock);
            paintClock(mix(mix(config.sky, config.skyDay, dayTo), config.skyNight, nightTo));
            c = on;
        }
        p.setColor(0xFFFFFFFF); p.setAlpha(alpha(k));
        float x = 92 - 60 * (1 - k) - 20;
        rect.set(x, 6, x + 1000, 206);
        c.drawBitmap(clock, null, rect, p);
    }

    private void paintClock(int sky) {
        int white = config.white;
        c.translate(20, 100);
        if (config.moon) {
            c.save();
            c.translate(52, 0);
            stroke(sky, 2.5f, 1);
            for (int i = 0; i < 48; i++) {
                float a = i / 48f * 6.2832f, m = i % 12 == 0 ? 61 : 55;
                c.drawLine(cos(a) * 51, sin(a) * 51, cos(a) * m, sin(a) * m, s);
            }
            p.setColor(config.ink); c.drawCircle(0, 0, 43, p);
            stroke(white, 3.5f, 1); c.drawCircle(0, 0, 43, s);
            float q = cos(moon * 6.2832f);
            float[] lit = new float[84], star = new float[16];
            for (int i = 0; i <= 20; i++) {
                float y = -1 + i / 10f, l = (float) Math.sqrt(Math.max(0, 1 - y * y)) * 38;
                lit[i * 2] = moon < .5f ? l : -l; lit[i * 2 + 1] = y * 38;
                lit[82 - i * 2] = (moon < .5f ? q : -q) * l; lit[83 - i * 2] = y * 38;
            }
            poly(lit, white, 1);
            for (int i = 0; i < 8; i++) {
                float a = i * .7854f - 1.5708f, m = i % 2 == 0 ? 26 : 7;
                star[i * 2] = -30 + cos(a) * m; star[i * 2 + 1] = -30 + sin(a) * m;
            }
            poly(star, config.glow, 1);
            c.restore();
            c.translate(142, 0);
        }
        c.skew(-.20f, 0);
        Labels.Label l = clocks.get(time);
        clocks.draw(c, l, 0, 0, white, 1);
        if (week.isEmpty() && date.isEmpty()) return;
        float w = l.width + 30;
        quad(config.red, 1, w - 4, -49, w + 4, -49, w + 4, 49, w - 4, 49);
        days.draw(c, days.get(week), w + 24, -26, white, 1);
        dates.draw(c, dates.get(date), w + 24, 28, sky, 1);
    }

    private float hintX;

    private void drawHints(float k) {
        hintX = 94;
        key("↑", 46, k); hintX -= 2; key("↓", 46, k); hint(config.text("select"), k);
        key("OK", 58, k); hint(config.text("ok"), k);
        if (!stack.isEmpty()) { key("←", 46, k); hint(config.text("back"), k); }
    }

    private void key(String q, float w, float k) {
        Labels.Label l = keys.get(q);
        c.save();
        c.translate(hintX, 994);
        c.skew(-.18f, 0);
        quad(config.white, k, 0, -21, w, -21, w, 21, 0, 21);
        keys.draw(c, l, (w - l.width) / 2, 0, config.ink, k);
        c.restore();
        hintX += w + 12;
    }

    private void hint(String q, float k) {
        Labels.Label l = hints.get(q);
        hints.draw(c, l, hintX + 2, 994, config.white, k);
        hintX += l.width + 44;
    }

    /** Top right, where it does not cover the list. */
    private void drawMessage() {
        Labels.Label l = messages.get(message);
        float a = smooth(messageT / .18f) * (1 - smooth((messageT - 3) / .4f)), z = Math.min(1, 1000 / Math.max(1, l.width)), w = l.width * z, x = 1796 - w + 60 * (1 - a), y = 106;
        quad(config.red, a, x - 40, y - 38, x + w + 54, y - 38, x + w + 38, y + 46, x - 56, y + 46);
        quad(config.ink, a, x - 28, y - 38, x + w + 40, y - 38, x + w + 26, y + 36, x - 42, y + 36);
        c.save();
        c.translate(x, y);
        c.scale(z, z);
        messages.draw(c, l, 0, 0, config.white, a);
        c.restore();
    }

    /** A quiet drawing behind the list: the outline of a socket, rings from the headphones or a gear. */
    private void drawBehind(int sky) {
        float g = sec.g.x;
        if (sec.folder.layout == Folder.Layout.POSTER) return;
        c.save();
        switch (sec.folder.layout) {
            case WHEEL:
                if (gear == null) prepareGear();
                c.translate(330, 1010);
                c.rotate(g * 45);
                rect.set(-560, -560, 560, 560);
                p.setColor(sky); p.setAlpha(51);
                c.drawBitmap(gear, null, rect, p);
                break;
            case FAN:
                for (int i = 0; i < 5; i++) {
                    float r = 385 + i * 175 + (g * 46 % 175 + 175) % 175, a = .20f * clamp((r - 430) / 220) * clamp((1320 - r) / 260);
                    if (a < .01f) continue;
                    stroke(sky, 4, a);
                    rect.set(config.badgeX - r, config.badgeY - r, config.badgeX + r, config.badgeY + r);
                    c.drawArc(rect, 146, 80, false, s);
                }
                break;
            default:
                c.translate(560, 590);
                c.rotate(TILT);
                line(new float[]{-523, -354, 407, -354, 384, 138, 282, 400, -397, 400, -551, 131}, sky, 6, .20f);
        }
        c.restore();
    }

    private void prepareGear() {
        gear = Bitmap.createBitmap(560, 560, Bitmap.Config.ALPHA_8);
        Canvas on = new Canvas(gear);
        on.scale(.5f, .5f);
        on.translate(560, 560);
        path.rewind();
        for (int i = 0; i < 8; i++) for (int j = 0; j < 4; j++) {
            float a = i / 8f * 6.2832f + (j == 0 ? -.27f : j == 1 ? -.19f : j == 2 ? .19f : .27f), r = j == 0 || j == 3 ? 430 : 540;
            if (i == 0 && j == 0) path.moveTo(cos(a) * r, sin(a) * r); else path.lineTo(cos(a) * r, sin(a) * r);
        }
        path.close();
        stroke(0xFFFFFFFF, 6, 1);
        on.drawPath(path, s);
        on.drawCircle(0, 0, 215, s);
    }

    /* The wave between lists: two ready pictures, the front and the tail, with a solid colour between them. */
    private static final float WQ = .5f;
    private static final int CREST_X = -340, CREST_W = 860, TAIL_X = -1270, TAIL_W = 1360;

    private static float edge(float y, float amp, float phase, float u) {
        return (540 - y) * .5f + sin(y * .0105f + phase + u * 7) * amp + sin(y * .0235f - phase - u * 9) * amp * .42f;
    }

    private void prepareWave() {
        int[] colors = {config.ink, config.glow, config.white, config.electric};
        float[][] front = {{158, 46, 2.2f}, {110, 46, 2}, {57, 34, 1.3f}, {0, 30, .6f}}, rear = {{-948, 20, 1}, {-379, 30, .4f}, {-316, 30, .2f}, {-237, 26, 0}};
        crest = Bitmap.createBitmap(Math.round(CREST_W * WQ), Math.round(H * WQ), Bitmap.Config.ARGB_8888);
        tail = Bitmap.createBitmap(Math.round(TAIL_W * WQ), Math.round(H * WQ), Bitmap.Config.ARGB_8888);
        for (int side = 0; side < 2; side++) {
            Canvas on = new Canvas(side == 0 ? crest : tail);
            on.scale(WQ, WQ);
            on.translate(side == 0 ? -CREST_X : -TAIL_X, 0);
            for (int i = 0; i < 4; i++) {
                float[] q = side == 0 ? front[i] : rear[i];
                float far = side == 0 ? CREST_X - 10 : TAIL_X + TAIL_W + 10;
                path.rewind();
                path.moveTo(far, -20);
                for (int y = -20; y <= 1100; y += 20) path.lineTo(q[0] + edge(y, q[1], q[2], side == 0 ? .3f : .7f), y);
                path.lineTo(far, 1100);
                path.close();
                p.setColor(colors[i]);
                on.drawPath(path, p);
            }
        }
    }

    private static float ease(float v) { return v < .5f ? 2 * v * v : 1 - (2 - 2 * v) * (2 - 2 * v) / 2; }

    private void drawWave(float u, int dir) {
        c.save();
        if (dir < 0) { c.translate(W, 0); c.scale(-1, 1); }
        boolean first = u < .5f;
        float x = -620 + 3160 * ease(clamp(first ? u * 2 : u * 2 - 1));
        p.setColor(config.electric);
        if (first) { if (x + CREST_X > 0) c.drawRect(-2, -2, x + CREST_X + 1, H + 2, p); }
        else if (x + TAIL_X + TAIL_W < W) c.drawRect(x + TAIL_X + TAIL_W - 1, -2, W + 2, H + 2, p);
        if (first) rect.set(x + CREST_X, 0, x + CREST_X + CREST_W, H); else rect.set(x + TAIL_X, 0, x + TAIL_X + TAIL_W, H);
        p.setColor(0xFFFFFFFF);
        c.drawBitmap(first ? crest : tail, null, rect, p);
        c.restore();
    }

    /** While the app is starting, its name and icon stay on the screen. */
    private void drawSplash() {
        float k = out(clamp(openT / .32f));
        Labels.Label l = big.get(config.caps(open.title));
        float z = Math.min(2.3f, 1050 / Math.max(1, l.width)), w = l.width * z;
        p.setColor(config.electric); c.drawRect(-2, -2, W + 2, H + 2, p);
        quad(config.deep, 1, 900, -20, 1960, -20, 1960, 1100, 420, 1100);
        quad(config.ink, 1, 1180 + 80 * (1 - k), -20, 1960, -20, 1960, 1100, 700 + 80 * (1 - k), 1100);
        c.save();
        c.translate(150 - 90 * (1 - k), 560);
        c.rotate(TILT);
        quad(config.red, k, -400, -40, w + 150, -150, w + 20, 170, -400, 220);
        quad(config.white, k, -400, -140, w + 210, -196, w + 50, 120, -400, 160);
        c.save();
        c.skew(-.24f, 0);
        c.scale(z, z);
        big.draw(c, l, 0, 0, config.ink, k);
        c.restore();
        messages.draw(c, messages.get(openText), 10, 262, config.white, clamp(openT * 5 - .6f));
        c.restore();
        c.save();
        c.translate(1580, 470);
        c.skew(0, .165f);
        c.scale(4.33f * (.86f + .14f * k), 5.16f * (.86f + .14f * k));
        disk(55, config.electric); disk(53, config.ink); disk(50, config.white);
        drawIcon(open, Math.max(0, openT - .05f));
        c.restore();
    }

    /* ---------------------------------------------------------------- simple shapes */

    private static float sin(float a) { return (float) Math.sin(a); }
    private static float cos(float a) { return (float) Math.cos(a); }
    private static int alpha(float a) { return Math.round(255 * clamp(a)); }

    static int mix(int a, int b, float k) {
        if (k <= 0) return a;
        if (k >= 1) return b;
        return 0xFF000000 | Math.round(lerp(a >> 16 & 255, b >> 16 & 255, k)) << 16 | Math.round(lerp(a >> 8 & 255, b >> 8 & 255, k)) << 8 | Math.round(lerp(a & 255, b & 255, k));
    }

    private void trace(float[] q) {
        path.rewind();
        path.moveTo(q[0], q[1]);
        for (int i = 2; i < q.length; i += 2) path.lineTo(q[i], q[i + 1]);
        path.close();
    }

    private void poly(float[] q, int color, float a) {
        if (a < .01f) return;
        trace(q);
        p.setColor(color); p.setAlpha(alpha(a));
        c.drawPath(path, p);
    }

    private void line(float[] q, int color, float width, float a) {
        if (a < .01f) return;
        trace(q);
        stroke(color, width, a);
        c.drawPath(path, s);
    }

    private void stroke(int color, float width, float a) { s.setColor(color); s.setAlpha(alpha(a)); s.setStrokeWidth(width); }

    private void quad(int color, float a, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3) {
        if (a < .01f) return;
        path.rewind();
        path.moveTo(x0, y0); path.lineTo(x1, y1); path.lineTo(x2, y2); path.lineTo(x3, y3); path.close();
        p.setColor(color); p.setAlpha(alpha(a));
        c.drawPath(path, p);
    }

    private void triangle(int color, float a, float x0, float y0, float x1, float y1, float x2, float y2) {
        if (a < .01f) return;
        path.rewind();
        path.moveTo(x0, y0); path.lineTo(x1, y1); path.lineTo(x2, y2); path.close();
        p.setColor(color); p.setAlpha(alpha(a));
        c.drawPath(path, p);
    }

    private void disk(float r, int color) { p.setColor(color); p.setAlpha(255); c.drawCircle(0, 0, r, p); }
}
