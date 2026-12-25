package tv.glubina.home;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import android.view.animation.AnimationUtils;

/** Runs frames while something in the menu moves and sleeps when everything stands still. */
final class HomeView extends View {
    private final Menu menu;
    private long last;
    private boolean running;

    HomeView(Context c, Menu menu) {
        super(c);
        this.menu = menu;
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    void start() { running = true; last = 0; invalidate(); }
    void stop() { running = false; }

    @Override protected void onDraw(Canvas c) {
        /* the time of the frame, not of the call: movements stay even when a frame is prepared late */
        long now = AnimationUtils.currentAnimationTimeMillis();
        /* after a sleep the first step is shown at once, so the remote responds within the same frame */
        float dt = last == 0 ? 1 / 60f : (now - last) / 1000f;
        menu.frame(c, getWidth(), getHeight(), Math.max(0, dt));
        boolean busy = menu.busy();
        last = busy ? now : 0;
        if (running && busy) postInvalidateOnAnimation();
    }
}
