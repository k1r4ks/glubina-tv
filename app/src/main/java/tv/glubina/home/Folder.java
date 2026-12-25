package tv.glubina.home;

import java.util.ArrayList;
import java.util.List;

/** A list of menu lines and the way it is laid out. */
final class Folder {
    enum Layout {
        /** The whole list is visible, the selected line pushes the others apart. Up to six lines. */
        POSTER,
        /** Big port numbers on the left. Up to four lines. */
        PORTS,
        /** A long list on a slight arc, scrolls. */
        FAN,
        /** Scrolls, with a gear turning behind it. */
        WHEEL
    }

    final String title;
    Layout layout;
    List<Item> items = new ArrayList<>();

    Folder(String title, Layout layout) {
        this.title = title;
        this.layout = layout;
    }
}
