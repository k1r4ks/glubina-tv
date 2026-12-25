package tv.glubina.home;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONException;

/** The home screen of the TV: connects the menu to the system. */
public final class HomeActivity extends Activity implements Menu.Host {
    private static final String TAG = "Glubina";
    /** The opening animation plays once per start of the process, not on every press of Home. */
    private static boolean greeted;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private Files files;
    private Config config;
    private long stamp;
    private Sounds sounds;
    private Inputs inputs;
    private Apps apps;
    private Menu menu;
    private FrameLayout frame;
    private HomeView view;
    private Water water;
    /** The HDMI line that is getting another port. */
    private Item choosing;
    private boolean okDown, okHeld, visible;

    private final BroadcastReceiver clock = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { tick(); }
    };
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (i.getData() != null) apps.forget(i.getData().getSchemeSpecificPart());
            reload();
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setBackgroundDrawable(new ColorDrawable(0xFF000000));
        prefs = getSharedPreferences("glubina", MODE_PRIVATE);
        files = new Files(this);
        String problem = readConfig();
        sounds = new Sounds(files, config);
        sounds.on = prefs.getBoolean("sounds", true);
        inputs = new Inputs(this, prefs, config);
        apps = new Apps(this, config);
        removeUnavailable(config.root);

        Icons icons = new Icons(files, config);
        menu = new Menu(this, config, files.font(config.titleFont), files.font(config.textFont), icons);
        worker.execute(icons::warm);
        view = new HomeView(this, menu);
        frame = new FrameLayout(this);
        frame.addView(view);
        setContentView(frame);
        light(prefs.getBoolean("light", false));
        describeSwitches();
        view.requestFocus();
        view.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

        IntentFilter changed = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        changed.addAction(Intent.ACTION_PACKAGE_REMOVED);
        changed.addAction(Intent.ACTION_PACKAGE_CHANGED);
        changed.addDataScheme("package");
        registerReceiver(packages, changed);
        reload();
        if (!greeted) { greeted = true; menu.boot(); }
        if (problem != null) menu.message(problem);
    }

    /** Reads config.json from the TV; if it has a mistake, takes the built-in one and says what is wrong. */
    private String readConfig() {
        stamp = files.stamp(Config.FILE);
        String problem = null;
        if (files.isReplaced(Config.FILE)) {
            try {
                config = Config.read(files.text(Config.FILE));
                return null;
            } catch (IOException | JSONException | RuntimeException e) {
                Log.w(TAG, "Bad " + Config.FILE, e);
                problem = e.getMessage();
            }
        }
        try {
            config = Config.read(files.builtIn(Config.FILE));
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("The built-in " + Config.FILE + " is broken", e);
        }
        return problem == null ? null : config.text("badConfig", problem);
    }

    /** Settings screens this TV does not have are not shown at all. */
    private void removeUnavailable(Folder f) {
        for (Iterator<Item> i = f.items.iterator(); i.hasNext(); ) {
            Item it = i.next();
            if (it.kind == Item.Kind.ACTION && it.link == null && f.items.size() > 1 && new Intent(it.target).resolveActivity(getPackageManager()) == null) i.remove();
            else if (it.kind == Item.Kind.FOLDER) removeUnavailable(it.folder);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        /* a new config was copied to the TV while another app was open */
        if (files.stamp(Config.FILE) != stamp) { restart(); }
        IntentFilter time = new IntentFilter(Intent.ACTION_TIME_TICK);
        time.addAction(Intent.ACTION_TIME_CHANGED);
        time.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(clock, time);
        tick();
        okDown = false;
        for (Item i : config.hdmi) inputs.describe(i);
        menu.resume();
        visible = true;
        if (water != null) water.start();
        view.start();
    }

    @Override protected void onPause() {
        visible = false;
        view.stop();
        if (water != null) water.stop();
        unregisterReceiver(clock);
        super.onPause();
    }

    @Override protected void onDestroy() {
        unregisterReceiver(packages);
        worker.shutdownNow();
        sounds.release();
        super.onDestroy();
    }

    /** Home was pressed while the home screen is already open. */
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (files.stamp(Config.FILE) != stamp) { restart(); return; }
        menu.home();
        view.invalidate();
    }

    private void restart() {
        greeted = false;
        view.post(this::recreate);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT: k = Menu.LEFT; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: k = Menu.RIGHT; break;
            case KeyEvent.KEYCODE_DPAD_UP: k = Menu.UP; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: k = Menu.DOWN; break;
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_BUTTON_B: k = Menu.BACK; break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A: k = Menu.OK; break;
            default: return super.dispatchKeyEvent(e);
        }
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (k == Menu.OK) {
            /* a short press works on release, a long one opens the properties */
            if (down && e.getRepeatCount() == 0) { okDown = true; okHeld = false; }
            else if (down && okDown && !okHeld && e.getEventTime() - e.getDownTime() > 550) { okHeld = true; menu.hold(); }
            else if (!down) { if (okDown && !okHeld && !e.isCanceled()) menu.key(k); okDown = false; }
        } else if (down && (e.getRepeatCount() == 0 || (e.getRepeatCount() % 2 == 0 && (k == Menu.UP || k == Menu.DOWN)))) {
            /* holding a key leafs through the list but does not fall through the folders */
            menu.key(k);
        }
        view.invalidate();
        return true;
    }

    /* ---------------------------------------------------------------- Menu.Host */

    @Override public void sound(String event, int variant) { sounds.play(event, variant); }

    @Override public void say(String text) { if (view != null) view.announceForAccessibility(text); }

    @Override public String open(Item i) {
        try {
            Intent go;
            switch (i.kind) {
                case HDMI: {
                    String id = inputs.resolve(i);
                    if (id == null) return config.text("noInput", i.port);
                    go = Inputs.intent(id);
                    break;
                }
                case ACTION:
                    go = i.link == null ? new Intent(i.target) : new Intent(i.target, Uri.parse(i.link));
                    go.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    break;
                default: {
                    String pkg = apps.installed(i.packages);
                    if (pkg == null) return config.text("notInstalled", i.title);
                    go = apps.launch(pkg);
                }
            }
            startActivity(go);
            return null;
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.w(TAG, "Did not open: " + i.id, e);
            return config.text("refused", i.title);
        }
    }

    @Override public Folder ports(Item line) {
        List<Item> all = inputs.lines();
        if (all.isEmpty()) { menu.message(config.text("noInputs")); return null; }
        choosing = line;
        Folder f = new Folder(config.text("whichInput", line.title), all.size() <= 4 ? Folder.Layout.PORTS : Folder.Layout.FAN);
        f.items = all;
        return f;
    }

    @Override public String assign(Item port) {
        if (choosing == null) return port.title;
        inputs.assign(choosing, port.target);
        inputs.describe(choosing);
        String done = config.text("assigned", choosing.title, port.title);
        choosing = null;
        return done;
    }

    /** The system page of the app: uninstall, clear data, permissions. */
    @Override public void hold(Item i) {
        String pkg = apps.installed(i.packages);
        if (pkg == null) { menu.message(config.text("notInstalled", i.title)); return; }
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException e) {
            menu.message(config.text("refused", i.title));
        }
    }

    @Override public void flip(Item i) {
        if (i.target.equals("sounds")) {
            sounds.on = !sounds.on;
            prefs.edit().putBoolean("sounds", sounds.on).apply();
        } else {
            boolean on = water != null;
            prefs.edit().putBoolean("light", on).apply();
            light(on);
        }
        describeSwitches();
    }

    /* ---------------------------------------------------------------- the rest */

    private void describeSwitches() {
        for (Item i : config.switches) i.subtitle = config.text((i.target.equals("sounds") ? sounds.on : water == null) ? "on" : "off");
    }

    /** Light mode: a still picture instead of the living water. */
    private void light(boolean on) {
        if (water != null) { water.stop(); frame.removeView(water); water = null; }
        if (on) {
            Bitmap picture = files.picture(config.background);
            menu.backdrop(null, picture);
        } else {
            water = new Water(this, files, config, () -> {
                if (water == null) return;
                Log.i(TAG, "Light mode was switched on automatically");
                light(true);
                describeSwitches();
                menu.message(config.text("lightMode"));
            });
            frame.addView(water, 0);
            menu.backdrop(water, null);
            if (visible) water.start();
        }
        view.invalidate();
    }

    private void reload() {
        if (worker.isShutdown() || config.everything.isEmpty()) return;
        worker.execute(() -> {
            final List<Item> list = apps.load();
            menu.warm(list);
            runOnUiThread(() -> {
                for (Folder f : config.everything) { f.items = list; menu.changed(f); }
                view.invalidate();
            });
            /* the list is on the screen already, icons follow one by one */
            for (final Item i : list) {
                if (i.icon != null || i.own != null) continue;
                final Bitmap b = apps.icon(i);
                runOnUiThread(() -> { i.own = b; view.invalidate(); });
            }
        });
    }

    private void tick() {
        Date now = new Date();
        menu.time(format(config.timePattern, now), format(config.weekdayPattern, now), format(config.datePattern, now));
        view.invalidate();
    }

    private String format(String pattern, Date d) {
        try {
            return pattern.isEmpty() ? "" : new SimpleDateFormat(pattern, config.locale).format(d);
        } catch (IllegalArgumentException e) {
            return pattern;
        }
    }
}
