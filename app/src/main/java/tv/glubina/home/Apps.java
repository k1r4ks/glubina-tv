package tv.glubina.home;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Everything on the TV that has a launch button of its own. */
final class Apps {
    private static final int SIZE = 192;

    private final Context context;
    private final Config config;
    private final PackageManager pm;
    private final Map<String, Item> cache = new HashMap<>();

    Apps(Context context, Config config) {
        this.context = context;
        this.config = config;
        pm = context.getPackageManager();
    }

    /** The first of these packages that is installed and can be started, or null. */
    String installed(String[] packages) {
        for (String p : packages) if (launch(p) != null) return p;
        return null;
    }

    Intent launch(String pkg) {
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        return i == null ? null : i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }

    /** Slow, reads names of all apps: call it off the main thread. */
    synchronized List<Item> load() {
        Set<String> found = new HashSet<>();
        for (String category : new String[]{Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER}) {
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0)) found.add(r.activityInfo.packageName);
        }
        found.remove(context.getPackageName());
        for (Map.Entry<String, Config.Look> e : config.apps.entrySet()) if (e.getValue().hidden) found.remove(e.getKey());
        cache.keySet().retainAll(found);
        List<Item> out = new ArrayList<>();
        for (String pkg : found) {
            Item i = cache.get(pkg);
            if (i == null) {
                try {
                    cache.put(pkg, i = make(pkg, pm.getApplicationInfo(pkg, 0)));
                } catch (PackageManager.NameNotFoundException e) {
                    continue;
                }
            }
            out.add(i);
        }
        Collator order = Collator.getInstance(config.locale);
        Collections.sort(out, (a, b) -> order.compare(a.title, b.title));
        return out;
    }

    synchronized void forget(String pkg) { cache.remove(pkg); }

    private Item make(String pkg, ApplicationInfo info) {
        Item i = new Item(Item.Kind.APP, pkg, String.valueOf(info.loadLabel(pm)).trim());
        i.packages = new String[]{pkg};
        Config.Look look = config.apps.get(pkg);
        if (look != null) {
            if (look.title != null) i.title = look.title;
            if (look.subtitle != null) i.subtitle = look.subtitle;
            i.icon = look.icon;
            i.motion = look.motion;
        }
        return i;
    }

    /** The app's own icon. Slow, call it off the main thread. */
    Bitmap icon(Item i) {
        try {
            Drawable d = context.getPackageManager().getApplicationIcon(i.packages[0]);
            Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            if (d instanceof AdaptiveIconDrawable) {
                /* the layers of an adaptive icon are half as big again as its visible part */
                for (Drawable l : new Drawable[]{((AdaptiveIconDrawable) d).getBackground(), ((AdaptiveIconDrawable) d).getForeground()}) {
                    if (l == null) continue;
                    l.setBounds(-SIZE / 4, -SIZE / 4, SIZE + SIZE / 4, SIZE + SIZE / 4);
                    l.draw(c);
                }
            } else {
                int w = Math.max(1, d.getIntrinsicWidth()), h = Math.max(1, d.getIntrinsicHeight());
                float k = SIZE / (float) Math.max(w, h);
                int iw = Math.round(w * k), ih = Math.round(h * k);
                d.setBounds((SIZE - iw) / 2, (SIZE - ih) / 2, (SIZE + iw) / 2, (SIZE + ih) / 2);
                d.draw(c);
            }
            return b;
        } catch (PackageManager.NameNotFoundException | RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }
}
