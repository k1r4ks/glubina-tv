package tv.glubina.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;
import javax.microedition.khronos.opengles.GL10;

/**
 * The living background: water, light rays, hair, cable and bubbles. It is drawn by the graphics chip in a layer
 * of its own under the menu, so the menu is not redrawn while only the background moves.
 */
final class Water extends GLSurfaceView implements GLSurfaceView.Renderer, Menu.Backdrop, Choreographer.FrameCallback {
    /** The TV cannot keep up even with a reduced background: time to switch to light mode. */
    interface Slow { void tooSlow(); }

    private static final String TAG = "Glubina";
    private static final int GRAINS = 46, BUBBLES = 13;

    private final Files files;
    private final Config config;
    private final Slow slow;
    private volatile float shiftX, shiftY, light, day, night;
    private volatile boolean ready, pending, broken;
    private boolean running, small;
    private int fps, ticks, late, bad, told;
    private long quiet, next;
    private final long start = System.nanoTime();

    private int water, grain, width = 1920, height = 1080;
    private final int[] textures = new int[2], buffers = new int[2];
    private int wSize, wShift, wTime, wLight, wDay, wNight, gSize, gShift, gTime, gLight;

    Water(Context c, Files files, Config config, Slow slow) {
        super(c);
        this.files = files;
        this.config = config;
        this.slow = slow;
        fps = Math.max(5, Math.min(60, config.backgroundFps));
        setEGLContextClientVersion(2);
        setEGLConfigChooser(Water::choose);
        setPreserveEGLContextOnPause(true);
        getHolder().setFixedSize(1920, 1080);
        setRenderer(this);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
        setFocusable(false);
    }

    /** Ordinary colour without transparency; if there is none, anything that can do OpenGL ES 2. */
    private static EGLConfig choose(EGL10 egl, EGLDisplay display) {
        EGLConfig[] found = new EGLConfig[1];
        int[] n = new int[1];
        for (int[] bits : new int[][]{{8, 8, 8, 0}, {8, 8, 8, 8}, {5, 6, 5, 0}, {0, 0, 0, 0}}) {
            int[] want = {EGL10.EGL_RED_SIZE, bits[0], EGL10.EGL_GREEN_SIZE, bits[1], EGL10.EGL_BLUE_SIZE, bits[2], EGL10.EGL_ALPHA_SIZE, bits[3],
                    EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE};
            if (egl.eglChooseConfig(display, want, found, 1, n) && n[0] > 0) return found[0];
        }
        throw new IllegalArgumentException("no suitable EGL config");
    }

    /* ---------------------------------------------------------------- called by the menu */

    @Override public void set(float x, float y, float light, float day, float night) { shiftX = x; shiftY = y; this.light = light; this.day = day; this.night = night; }
    @Override public boolean ready() { return ready || broken; }

    void start() {
        if (running) return;
        running = true;
        ticks = late = bad = 0;
        /* right after power-on the TV is busy with its own start, do not judge its speed then */
        quiet = Math.max(SystemClock.elapsedRealtime() + 4000, 120000);
        onResume();
        Choreographer.getInstance().postFrameCallback(this);
    }

    void stop() {
        if (!running) return;
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
        onPause();
    }

    @Override public void doFrame(long now) {
        if (!running) return;
        Choreographer.getInstance().postFrameCallback(this);
        if (now < next - 4_000_000) return;
        next = Math.max(now, next) + 1_000_000_000L / fps;
        if (ready && SystemClock.elapsedRealtime() > quiet) { ticks++; if (pending) late++; }
        if (ticks >= 150) judge();
        if (!running || pending) return;
        pending = true;
        requestRender();
    }

    /** If the background is late twice in a row, make it lighter: fewer frames, then fewer pixels, then a still picture. */
    private void judge() {
        if (told++ < 3) Log.i(TAG, "Background: " + late + " of " + ticks + " frames late, " + width + "x" + height + " at " + fps + " fps");
        bad = late > ticks / 3 ? bad + 1 : 0;
        ticks = late = 0;
        if (bad < 2) return;
        bad = 0;
        if (fps > 30) fps = 30;
        else if (!small) { small = true; getHolder().setFixedSize(1280, 720); }
        else slow.tooSlow();
    }

    /* ---------------------------------------------------------------- graphics chip */

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig c) {
        try {
            water = program("attribute vec2 a;void main(){gl_Position=vec4(a,0.,1.);}", files.text("shaders/water.frag"));
            grain = program(files.text("shaders/bubbles.vert"), files.text("shaders/bubbles.frag"));
            wSize = at(water, "size"); wShift = at(water, "shift"); wTime = at(water, "time"); wLight = at(water, "light"); wDay = at(water, "day"); wNight = at(water, "night");
            gSize = at(grain, "size"); gShift = at(grain, "shift"); gTime = at(grain, "time"); gLight = at(grain, "light");
            GLES20.glUseProgram(water);
            GLES20.glUniform1i(at(water, "picture"), 0); GLES20.glUniform1i(at(water, "motion"), 1); GLES20.glUniform1f(at(water, "rays"), config.rays);
            GLES20.glUseProgram(grain);
            GLES20.glUniform1i(at(grain, "motion"), 1);
            GLES20.glGenTextures(2, textures, 0);
            texture(0, config.background);
            texture(1, config.motionMap);
            GLES20.glGenBuffers(2, buffers, 0);
            buffer(0, new float[]{-1, -1, 3, -1, -1, 3});
            buffer(1, grains());
            int e = GLES20.glGetError();
            if (e != 0) throw new IllegalStateException("OpenGL error " + e);
            Log.i(TAG, "Background is drawn by " + GLES20.glGetString(GLES20.GL_RENDERER));
        } catch (RuntimeException | IOException | OutOfMemoryError e) {
            Log.e(TAG, "The background did not start", e);
            broken = true;
            post(slow::tooSlow);
        }
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) { width = w; height = h; GLES20.glViewport(0, 0, w, h); }

    @Override public void onDrawFrame(GL10 gl) {
        if (broken) { pending = false; return; }
        /* after 1000 turns every wave of the shader is back at its start, so the clock can wrap without a jump */
        float t = (float) ((System.nanoTime() - start) / 1e9 % 6283.185);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glUseProgram(water);
        GLES20.glUniform2f(wSize, width, height); GLES20.glUniform2f(wShift, shiftX, shiftY); GLES20.glUniform1f(wTime, t);
        GLES20.glUniform1f(wLight, light); GLES20.glUniform1f(wDay, day); GLES20.glUniform1f(wNight, night);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffers[0]);
        GLES20.glEnableVertexAttribArray(0); GLES20.glDisableVertexAttribArray(1);
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, 0);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3);
        if (config.bubbles) {
            GLES20.glUseProgram(grain);
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glUniform2f(gSize, width, height); GLES20.glUniform2f(gShift, shiftX, shiftY); GLES20.glUniform1f(gTime, t); GLES20.glUniform1f(gLight, light);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffers[1]);
            GLES20.glEnableVertexAttribArray(1);
            GLES20.glVertexAttribPointer(0, 4, GLES20.GL_FLOAT, false, 32, 0);
            GLES20.glVertexAttribPointer(1, 4, GLES20.GL_FLOAT, false, 32, 16);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, GRAINS * 6);
        }
        ready = true;
        pending = false;
    }

    private static int at(int program, String name) { return GLES20.glGetUniformLocation(program, name); }

    private static int program(String vert, String frag) {
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, vert));
        GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, frag));
        GLES20.glBindAttribLocation(p, 0, "a");
        GLES20.glBindAttribLocation(p, 1, "b");
        GLES20.glLinkProgram(p);
        int[] ok = new int[1];
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(GLES20.glGetProgramInfoLog(p));
        return p;
    }

    private static int shader(int kind, String source) {
        int s = GLES20.glCreateShader(kind);
        GLES20.glShaderSource(s, source);
        GLES20.glCompileShader(s);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(GLES20.glGetShaderInfoLog(s));
        return s;
    }

    /** Without a motion map the texture is black: nothing stands out, the whole picture just follows the menu a little. */
    private void texture(int unit, String name) {
        Bitmap b = name == null ? Bitmap.createBitmap(new int[]{0xFF000000, 0xFF000000}, 2, 1, Bitmap.Config.ARGB_8888) : files.picture(name);
        if (b == null) throw new IllegalStateException("no picture " + name);
        int[] max = new int[1];
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, max, 0);
        int side = Math.min(max[0], 3840);
        if (Math.max(b.getWidth(), b.getHeight()) > side) {
            float k = side / (float) Math.max(b.getWidth(), b.getHeight());
            b = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
        }
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[unit]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0);
        b.recycle();
    }

    private void buffer(int i, float[] v) {
        FloatBuffer f = ByteBuffer.allocateDirect(v.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        f.put(v).position(0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffers[i]);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, v.length * 4, f, GLES20.GL_STATIC_DRAW);
    }

    private static double random(double n) { double x = Math.sin(n * 127.1 + 311.7) * 43758.5453; return x - Math.floor(x); }

    /** Bubbles and specks: the place, speed and size of each one are set once. */
    private static float[] grains() {
        float[] v = new float[GRAINS * 48], corner = {-1, -1, 1, -1, 1, 1, -1, -1, 1, 1, -1, 1};
        int k = 0;
        for (int i = 0; i < GRAINS; i++) {
            boolean b = i < BUBBLES;
            double size = b ? 5 + Math.pow(random(i + 40), 2.2) * 26 : 1.6 + random(i + 40) * 3.4, speed = b ? .014 + .020 * random(i + 80) + size * .0007 : .003 + .006 * random(i + 80);
            for (int j = 0; j < 6; j++) {
                v[k++] = (float) random(i + 9); v[k++] = (float) random(i + 21); v[k++] = corner[j * 2]; v[k++] = corner[j * 2 + 1];
                v[k++] = (float) speed; v[k++] = (float) random(i + 3); v[k++] = b ? 1 : 0; v[k++] = (float) size;
            }
        }
        return v;
    }
}
