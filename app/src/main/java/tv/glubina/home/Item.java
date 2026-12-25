package tv.glubina.home;

import android.graphics.Bitmap;

/** One line of the menu. */
final class Item {
    enum Kind {
        /** Starts an installed app. */
        APP,
        /** Opens another list. */
        FOLDER,
        /** A folder that fills itself with everything installed on the TV. */
        APPS,
        /** Switches the TV to an HDMI port. The port can be changed with a long press on OK. */
        HDMI,
        /** One physical port in the "which port?" list that a long press opens. */
        PORT,
        /** Starts an Android intent: a settings screen or a link. */
        ACTION,
        /** Flips a setting of the launcher itself. */
        SWITCH
    }

    final Kind kind;
    /** Unique within the menu; saved choices are stored under it. */
    final String id;
    String title;
    String subtitle = "";
    /** Built-in icon name or an image file, see docs/CUSTOMIZE.md. */
    String icon;
    /** How an image icon appears: wipe, drop, spin or pop. */
    String motion = "wipe";
    /** Lettering of the line: slant of the letters, letter spacing, extra tilt of the line in degrees. */
    float slant = -.24f, spacing = -2, tilt;

    /** APP: package names, the first installed one is started. */
    String[] packages = {};
    /** FOLDER and APPS. */
    Folder folder;
    /** HDMI: the port from the config. HDMI and PORT: the port that is opened now. */
    int port, shown;
    /** ACTION: intent action. PORT: input id. SWITCH: name of the setting. */
    String target;
    /** ACTION: link to open, or null. */
    String link;
    /** The app's own launcher icon, used when no icon is set. */
    Bitmap own;

    Item(Kind kind, String id, String title) {
        this.kind = kind;
        this.id = id;
        this.title = title;
    }
}
