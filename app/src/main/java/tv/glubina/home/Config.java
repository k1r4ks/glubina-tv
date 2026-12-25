package tv.glubina.home;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * Everything config.json can change. Every section is optional: what is missing keeps the value it has here.
 * The format is described in docs/CUSTOMIZE.md.
 */
final class Config {
    static final String FILE = "config.json";

    /** How one app from the list of installed apps is shown. */
    static final class Look {
        String title, subtitle, icon, motion = "wipe";
        boolean hidden;
    }

    /* colours */
    int ink = 0xFF030E35, deep = 0xFF002689, electric = 0xFF0055FF, sky = 0xFF60DDFF, red = 0xFFFF1734, white = 0xFFFFFFFF;
    int edge = 0xFF56EDFF, glow = 0xFF00E0FF, skyDay = 0xFFA6EEFF, skyNight = 0xFF7CC4FF, shadow = 0xFF001C66;
    int iconInk = 0xFF04105A, iconAccent = 0xFF00C8FF;

    /* background */
    String background = "background/background.webp", motionMap = "background/motion.webp";
    boolean daylight = true, bubbles = true;
    float rays = 1;
    int backgroundFps = 30;

    /** The round badge that shows the icon of the selected line: centre, half width, half height, slope of its horizontals. */
    boolean badge = true;
    float badgeX = 1516.1f, badgeY = 671.8f, badgeW = 65.6f, badgeH = 78.2f, badgeSlope = .165f;

    /* text */
    String titleFont = "fonts/title.ttf", textFont = "fonts/text.ttf";
    boolean capitals = true;
    Locale locale = Locale.ENGLISH;
    private final Map<String, String> words = new HashMap<>();

    /* clock */
    boolean clock = true, moon = true;
    String timePattern = "HH:mm", weekdayPattern = "EEEE", datePattern = "d MMMM";

    /* sounds and movement */
    float volume = .7f, speed = 1;
    final Map<String, List<String>> sounds = new HashMap<>();

    /* menu */
    Folder root;
    int start;
    boolean hints = true;
    final Map<String, Look> apps = new LinkedHashMap<>();
    /** All lines of the kind, wherever they are in the menu. */
    final List<Item> hdmi = new ArrayList<>(), pinned = new ArrayList<>(), switches = new ArrayList<>();
    /** Folders that show all installed apps. */
    final List<Folder> everything = new ArrayList<>();

    private Config() {
        String[] w = {"select", "Select", "ok", "Open", "back", "Back", "opening", "Opening", "switching", "Switching to HDMI %d", "loading", "Loading apps",
                "connected", "device connected", "on", "On", "off", "Off", "notInstalled", "%s is not installed on this TV", "noInput", "HDMI %d was not found. Hold OK to choose another input",
                "noInputs", "This TV did not report any HDMI inputs", "whichInput", "Which input should “%s” open?", "assigned", "%1$s now opens %2$s",
                "refused", "The TV refused to open “%s”", "badConfig", "config.json was not used: %s", "lightMode", "The TV could not keep up, light mode is on"};
        for (int i = 0; i < w.length; i += 2) words.put(w[i], w[i + 1]);
        sounds.put("boot", Arrays.asList("sounds/boot.ogg"));
        List<String> move = new ArrayList<>();
        for (int i = 0; i < 8; i++) move.add("sounds/move" + i + ".ogg");
        sounds.put("move", move);
        sounds.put("ok", Arrays.asList("sounds/ok.ogg"));
        sounds.put("open", Arrays.asList("sounds/open.ogg"));
        sounds.put("back", Arrays.asList("sounds/back.ogg"));
        sounds.put("edge", Arrays.asList("sounds/edge.ogg"));
    }

    /** A message or label, see the "text" section. */
    String text(String key, Object... values) {
        String s = words.get(key);
        if (s == null) return key;
        if (values.length == 0) return s;
        try {
            return String.format(locale, s, values);
        } catch (RuntimeException e) {
            /* somebody removed or broke the %s in their translation: show it as it is */
            return s;
        }
    }

    String caps(String s) { return capitals ? s.toUpperCase(locale) : s; }

    /** Throws an exception whose message says what is wrong and where. */
    static Config read(String json) throws JSONException {
        Object all;
        try {
            all = new JSONTokener(json).nextValue();
        } catch (JSONException e) {
            /* the message holds the position and the whole file: turn it into a line number */
            Matcher m = Pattern.compile("(?s)(.*?) at character (\\d+) of .*").matcher(String.valueOf(e.getMessage()));
            if (!m.matches()) throw e;
            int line = 1, end = Math.min(json.length(), Integer.parseInt(m.group(2)));
            for (int i = 0; i < end; i++) if (json.charAt(i) == '\n') line++;
            throw new JSONException("line " + line + ": " + m.group(1));
        }
        if (!(all instanceof JSONObject)) throw new JSONException("the file must start with {");
        Config c = new Config();
        c.fill((JSONObject) all);
        return c;
    }

    private void fill(JSONObject o) throws JSONException {
        if (o.has("language")) locale = Locale.forLanguageTag(o.getString("language"));
        speed = Math.max(.25f, Math.min(4, number(o, "speed", speed)));
        hints = o.optBoolean("hints", hints);

        JSONObject c = section(o, "colors");
        ink = color(c, "ink", ink); deep = color(c, "deep", deep); electric = color(c, "electric", electric); sky = color(c, "sky", sky);
        red = color(c, "red", red); white = color(c, "white", white); edge = color(c, "edge", edge); glow = color(c, "glow", glow);
        skyDay = color(c, "skyDay", c.has("sky") ? sky : skyDay); skyNight = color(c, "skyNight", c.has("sky") ? sky : skyNight);
        shadow = color(c, "shadow", shadow); iconInk = color(c, "iconInk", iconInk); iconAccent = color(c, "iconAccent", iconAccent);

        JSONObject b = section(o, "background");
        background = b.optString("image", background);
        /* a new picture without a map of its own must not move like the old one */
        motionMap = b.has("motionMap") ? b.isNull("motionMap") ? null : b.getString("motionMap") : b.has("image") ? null : motionMap;
        daylight = b.optBoolean("daylight", daylight); bubbles = b.optBoolean("bubbles", bubbles);
        rays = number(b, "rays", rays);
        backgroundFps = b.optInt("fps", backgroundFps);

        if (o.has("badge") && o.isNull("badge")) badge = false;
        else {
            JSONObject g = section(o, "badge");
            badgeX = number(g, "x", badgeX); badgeY = number(g, "y", badgeY);
            badgeW = number(g, "width", badgeW * 2) / 2; badgeH = number(g, "height", badgeH * 2) / 2; badgeSlope = number(g, "slope", badgeSlope);
        }

        JSONObject f = section(o, "fonts");
        titleFont = f.optString("title", titleFont); textFont = f.optString("text", textFont); capitals = f.optBoolean("capitals", capitals);

        if (o.has("clock") && o.isNull("clock")) clock = false;
        else {
            JSONObject t = section(o, "clock");
            timePattern = t.optString("time", timePattern); weekdayPattern = t.optString("weekday", weekdayPattern); datePattern = t.optString("date", datePattern);
            moon = t.optBoolean("moon", moon);
        }

        JSONObject t = section(o, "text");
        for (Iterator<String> i = t.keys(); i.hasNext(); ) {
            String k = i.next();
            if (!words.containsKey(k)) throw new JSONException("text." + k + ": no such text, the names are " + words.keySet());
            words.put(k, t.getString(k));
        }

        JSONObject s = section(o, "sounds");
        volume = Math.max(0, Math.min(1, number(s, "volume", volume)));
        for (Iterator<String> i = s.keys(); i.hasNext(); ) {
            String k = i.next();
            if (k.equals("volume")) continue;
            if (!sounds.containsKey(k)) throw new JSONException("sounds." + k + ": no such sound, the names are " + sounds.keySet());
            sounds.put(k, strings(s, k));
        }

        JSONObject a = section(o, "apps");
        for (Iterator<String> i = a.keys(); i.hasNext(); ) {
            String pkg = i.next();
            JSONObject q = a.getJSONObject(pkg);
            Look l = new Look();
            l.title = q.has("title") ? q.getString("title") : null;
            l.subtitle = q.has("subtitle") ? q.getString("subtitle") : null;
            l.icon = q.has("icon") ? q.getString("icon") : null;
            checkIcon(l.icon, "apps." + pkg);
            l.motion = q.optString("motion", l.motion);
            l.hidden = q.optBoolean("hidden", false);
            apps.put(pkg, l);
        }

        if (!o.has("menu")) throw new JSONException("there is no \"menu\"");
        root = new Folder("", null);
        root.items = lines(o.getJSONArray("menu"), "menu");
        if (root.items.isEmpty()) throw new JSONException("menu: it is empty");
        root.layout = layout(o, "layout", root.items.size() <= 6 ? Folder.Layout.POSTER : Folder.Layout.FAN, "");
        start = Math.max(0, Math.min(root.items.size() - 1, o.optInt("start", 1) - 1));
    }

    private List<Item> lines(JSONArray list, String at) throws JSONException {
        List<Item> out = new ArrayList<>();
        for (int i = 0; i < list.length(); i++) {
            String here = at + "[" + (i + 1) + "]";
            try {
                out.add(line(list.getJSONObject(i), here));
            } catch (JSONException e) {
                String m = String.valueOf(e.getMessage());
                throw m.startsWith("menu[") ? e : new JSONException(here + ": " + m);
            }
        }
        return out;
    }

    private Item line(JSONObject o, String at) throws JSONException {
        String type = o.optString("type", "");
        String title = o.optString("title", "");
        if (title.isEmpty()) throw new JSONException(at + ": there is no \"title\"");
        String id = o.optString("id", at);
        Item i;
        switch (type) {
            case "app":
                i = new Item(Item.Kind.APP, id, title);
                i.packages = strings(o, "packages").toArray(new String[0]);
                pinned.add(i);
                break;
            case "folder": {
                i = new Item(Item.Kind.FOLDER, id, title);
                i.folder = new Folder(title, null);
                i.folder.items = lines(o.getJSONArray("items"), at + ".items");
                boolean ports = !i.folder.items.isEmpty() && i.folder.items.size() <= 4;
                for (Item q : i.folder.items) ports &= q.kind == Item.Kind.HDMI;
                i.folder.layout = layout(o, "layout", ports ? Folder.Layout.PORTS : Folder.Layout.FAN, at);
                break;
            }
            case "apps":
                i = new Item(Item.Kind.APPS, id, title);
                i.folder = new Folder(title, layout(o, "layout", Folder.Layout.FAN, at));
                everything.add(i.folder);
                break;
            case "hdmi":
                i = new Item(Item.Kind.HDMI, id, title);
                i.port = i.shown = o.getInt("port");
                i.subtitle = "HDMI " + i.port;
                hdmi.add(i);
                break;
            case "settings":
                i = new Item(Item.Kind.ACTION, id, title);
                i.target = o.optString("action", "android.settings.SETTINGS");
                break;
            case "link":
                i = new Item(Item.Kind.ACTION, id, title);
                i.target = "android.intent.action.VIEW";
                i.link = o.getString("url");
                break;
            case "switch":
                i = new Item(Item.Kind.SWITCH, id, title);
                i.target = o.getString("switch");
                if (!i.target.equals("sounds") && !i.target.equals("light")) throw new JSONException(at + ": the switch can be \"sounds\" or \"light\", not \"" + i.target + "\"");
                switches.add(i);
                break;
            default:
                throw new JSONException(at + ": unknown type \"" + type + "\"");
        }
        i.subtitle = o.optString("subtitle", i.subtitle);
        i.icon = o.has("icon") ? o.getString("icon") : i.kind == Item.Kind.HDMI ? "hdmi" : null;
        checkIcon(i.icon, at);
        i.motion = o.optString("motion", i.motion);
        i.slant = number(o, "slant", i.slant); i.spacing = number(o, "spacing", i.spacing); i.tilt = number(o, "tilt", i.tilt);
        return i;
    }

    private static void checkIcon(String icon, String at) throws JSONException {
        if (icon != null && icon.indexOf('.') < 0 && !Icons.NAMES.contains(icon)) throw new JSONException(at + ".icon: there is no icon \"" + icon + "\". Use an image file or one of " + Icons.NAMES);
    }

    private static Folder.Layout layout(JSONObject o, String key, Folder.Layout other, String at) throws JSONException {
        if (!o.has(key)) return other;
        try {
            return Folder.Layout.valueOf(o.getString(key).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new JSONException((at.isEmpty() ? "" : at + ".") + key + ": it can be poster, ports, fan or wheel");
        }
    }

    private static JSONObject section(JSONObject o, String key) throws JSONException { return o.has(key) ? o.getJSONObject(key) : new JSONObject(); }

    /** A string or a list of strings. */
    private static List<String> strings(JSONObject o, String key) throws JSONException {
        Object v = o.get(key);
        List<String> out = new ArrayList<>();
        if (v instanceof JSONArray) for (int i = 0; i < ((JSONArray) v).length(); i++) out.add(((JSONArray) v).getString(i));
        else out.add(o.getString(key));
        return out;
    }

    private static float number(JSONObject o, String key, float other) throws JSONException { return o.has(key) ? (float) o.getDouble(key) : other; }

    private static int color(JSONObject o, String key, int other) throws JSONException {
        if (!o.has(key)) return other;
        String s = o.getString(key);
        if (!s.matches("#[0-9a-fA-F]{6}")) throw new JSONException("colors." + key + ": write it as #RRGGBB, not \"" + s + "\"");
        return 0xFF000000 | Integer.parseInt(s.substring(1), 16);
    }
}
