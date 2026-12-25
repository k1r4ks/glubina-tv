package tv.glubina.home;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** HDMI ports of the TV: which ones exist, what they are called and how to switch to them. */
final class Inputs {
    private static final class Port {
        String id, label;
        int number;
        boolean connected;
    }

    private static final Pattern NUMBER = Pattern.compile("HDMI\\D{0,3}(\\d)", Pattern.CASE_INSENSITIVE);

    private final Context context;
    private final SharedPreferences prefs;
    private final Config config;
    private final TvInputManager tv;

    Inputs(Context context, SharedPreferences prefs, Config config) {
        this.context = context;
        this.prefs = prefs;
        this.config = config;
        tv = (TvInputManager) context.getSystemService(Context.TV_INPUT_SERVICE);
    }

    private List<Port> ports() {
        List<Port> out = new ArrayList<>();
        if (tv == null) return out;
        List<TvInputInfo> all = tv.getTvInputList();
        for (TvInputInfo info : all) {
            /* entries with a parent are devices found over CEC, not ports */
            if (info.getType() != TvInputInfo.TYPE_HDMI || info.getParentId() != null) continue;
            Port p = new Port();
            p.id = info.getId();
            CharSequence system = info.loadLabel(context), own = info.loadCustomLabel(context);
            p.number = number(String.valueOf(system));
            if (p.number == 0) p.number = number(p.id);
            p.label = own != null && own.length() > 0 ? own.toString() : String.valueOf(system);
            try {
                p.connected = tv.getInputState(p.id) == TvInputManager.INPUT_STATE_CONNECTED;
            } catch (RuntimeException e) {
                p.connected = false;
            }
            out.add(p);
        }
        /* a device found over CEC hangs on its port, so something is plugged in there */
        for (TvInputInfo info : all) if (info.getParentId() != null) for (Port p : out) if (p.id.equals(info.getParentId())) p.connected = true;
        Collections.sort(out, (a, b) -> a.number != b.number ? Integer.compare(a.number, b.number) : a.id.compareTo(b.id));
        /* the TV did not number its ports: count them in order */
        boolean numbered = true;
        for (Port p : out) if (p.number == 0) numbered = false;
        if (!numbered) for (int i = 0; i < out.size(); i++) out.get(i).number = i + 1;
        return out;
    }

    private static int number(String s) {
        Matcher m = NUMBER.matcher(s);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    /** The input behind a menu line: the one chosen with a long press, or the port from the config. Null if missing. */
    String resolve(Item line) {
        List<Port> all = ports();
        String saved = prefs.getString("input." + line.id, null);
        for (Port p : all) if (p.id.equals(saved)) return p.id;
        for (Port p : all) if (p.number == line.port) return p.id;
        return null;
    }

    /** Updates the port number and the note under the line. */
    void describe(Item line) {
        String id = resolve(line);
        for (Port p : ports()) if (p.id.equals(id)) {
            line.shown = p.number;
            line.subtitle = "HDMI " + p.number + (p.connected ? ", " + config.text("connected") : "");
        }
    }

    void assign(Item line, String id) { prefs.edit().putString("input." + line.id, id).apply(); }

    /** All ports as menu lines. */
    List<Item> lines() {
        List<Item> out = new ArrayList<>();
        for (Port p : ports()) {
            Item i = new Item(Item.Kind.PORT, "port" + p.number, "HDMI " + p.number);
            /* a TV cannot tell an empty port from a console that is off, so only a sure thing is mentioned */
            boolean named = !p.label.equalsIgnoreCase(i.title);
            String on = config.text("connected");
            i.subtitle = p.connected ? named ? p.label + ", " + on : on.substring(0, 1).toUpperCase() + on.substring(1) : named ? p.label : "";
            i.target = p.id;
            i.shown = p.number;
            i.icon = "hdmi";
            out.add(i);
        }
        return out;
    }

    static Intent intent(String id) {
        return new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }
}
