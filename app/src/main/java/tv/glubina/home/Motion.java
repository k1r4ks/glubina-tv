package tv.glubina.home;

/** Movements that can be interrupted at any moment: a new one always starts from where the old one was caught. */
final class Motion {
    private Motion() { }

    static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    static float lerp(float a, float b, float k) { return a + (b - a) * k; }
    static float smooth(float v) { v = clamp(v); return v * v * (3 - 2 * v); }

    /** Fast start, soft stop. */
    static float out(float k) { float q = 1 - k; return 1 - q * q * q; }
    /** Goes slightly past the target and returns. */
    static float over(float k) { float q = k - 1; return 1 + 2.2f * q * q * q + 1.2f * q * q; }
    /** Up and back down. */
    static float bump(float k) { return (float) Math.sin(Math.PI * clamp(k)); }

    /** A number that travels for {@code d} seconds after a delay of {@code w}. */
    static final class Tween {
        float x, a, b, t = 9, d = 1, w;

        Tween(float x) { this.x = a = b = x; }

        void to(float v, float duration, float wait) { a = x; b = v; t = 0; d = duration; w = wait; }
        void set(float v) { x = a = b = v; t = 9; }

        void step(float h) {
            if (done()) { x = b; return; }
            t += h;
            float k = clamp((t - w) / d);
            x = k >= 1 ? b : a + (b - a) * out(k);
        }

        boolean done() { return t >= w + d; }
    }

    /** A polygon: every corner travels from the place where it was caught. */
    static final class Shape {
        final float[] x, a;
        float[] b;
        float t = 9, d = 1, w;

        Shape(float[] p) { x = p.clone(); a = p.clone(); b = p; }

        void to(float[] p, float duration, float wait) { System.arraycopy(x, 0, a, 0, x.length); b = p; t = 0; d = duration; w = wait; }
        void set(float[] p) { System.arraycopy(p, 0, x, 0, x.length); b = p; t = 9; }

        void step(float h) {
            if (done()) return;
            t += h;
            float k = out(clamp((t - w) / d));
            for (int i = 0; i < x.length; i++) x[i] = a[i] + (b[i] - a[i]) * k;
        }

        boolean done() { return t >= w + d; }
    }

    /** A spring: gives the menu a little inertia. */
    static final class Spring {
        float x, to, v;
        final float k, d;

        Spring(float x, float stiffness, float damping) { this.x = to = x; k = stiffness; d = damping; }

        void step(float h) {
            /* never longer than 1/120 s per step, so a late frame cannot blow the spring up */
            int n = Math.max(2, (int) Math.ceil(h * 120));
            float q = h / n;
            for (int j = 0; j < n; j++) {
                v += (k * (to - x) - d * v) * q;
                x += v * q;
            }
        }

        void set(float q) { x = to = q; v = 0; }
        boolean still(float eps) { return Math.abs(to - x) < eps && Math.abs(v) < eps * 12; }
    }
}
