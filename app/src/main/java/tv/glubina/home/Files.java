package tv.glubina.home;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Finds the config, pictures, fonts, sounds and shaders.
 * A file placed on the TV in Android/data/tv.glubina.home/files wins over the one built into the app,
 * so the launcher can be restyled without rebuilding it.
 */
final class Files {
    private static final String TAG = "Glubina";

    private final Context context;
    private final File own;

    Files(Context context) {
        this.context = context;
        own = context.getExternalFilesDir(null);
    }

    /** The replacement file on the TV, or null. */
    private File replaced(String name) {
        if (own == null || name.contains("..")) return null;
        File f = new File(own, name);
        return f.isFile() ? f : null;
    }

    boolean isReplaced(String name) { return replaced(name) != null; }

    /** Changes when the replacement file changes; 0 if there is none. */
    long stamp(String name) {
        File f = replaced(name);
        return f == null ? 0 : f.lastModified() ^ f.length();
    }

    InputStream open(String name) throws IOException {
        File f = replaced(name);
        return f != null ? new FileInputStream(f) : context.getAssets().open(name);
    }

    String text(String name) throws IOException {
        try (InputStream in = open(name)) { return read(in); }
    }

    /** The version built into the app, whatever lies on the TV. */
    String builtIn(String name) throws IOException {
        try (InputStream in = context.getAssets().open(name)) { return read(in); }
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
        return out.toString("UTF-8");
    }

    /** Null if there is no such picture or it cannot be read. */
    Bitmap picture(String name) {
        try (InputStream in = open(name)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            return BitmapFactory.decodeStream(in, null, o);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            Log.w(TAG, "No picture " + name + ": " + e);
            return null;
        }
    }

    Typeface font(String name) {
        try {
            File f = replaced(name);
            return f != null ? Typeface.createFromFile(f) : Typeface.createFromAsset(context.getAssets(), name);
        } catch (RuntimeException e) {
            Log.w(TAG, "No font " + name + ": " + e);
            return Typeface.DEFAULT_BOLD;
        }
    }

    /** For SoundPool: returns a path on disk, or null if the sound is inside the app. */
    String path(String name) {
        File f = replaced(name);
        return f == null ? null : f.getPath();
    }

    AssetFileDescriptor asset(String name) throws IOException { return context.getAssets().openFd(name); }
}
