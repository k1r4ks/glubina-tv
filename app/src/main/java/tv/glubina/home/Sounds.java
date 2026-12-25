package tv.glubina.home;

import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.util.Log;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Short menu sounds. The files are listed in the "sounds" section of config.json. */
final class Sounds {
    private static final String TAG = "Glubina";

    private final SoundPool pool = new SoundPool.Builder().setMaxStreams(6)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
    /** Event name to its variants; "move" plays them one after another. */
    private final Map<String, int[]> ids = new HashMap<>();
    private final float volume;
    private int waiting;
    boolean on = true;

    Sounds(Files files, Config config) {
        volume = config.volume;
        /* the first sound is needed before it has loaded: play it as soon as it is ready */
        pool.setOnLoadCompleteListener((p, id, status) -> {
            if (status == 0 && id == waiting) { waiting = 0; if (on) p.play(id, volume, volume, 1, 0, 1); }
        });
        for (Map.Entry<String, List<String>> e : config.sounds.entrySet()) {
            int[] list = new int[e.getValue().size()];
            for (int i = 0; i < list.length; i++) list[i] = load(files, e.getValue().get(i));
            ids.put(e.getKey(), list);
        }
    }

    private int load(Files files, String name) {
        String path = files.path(name);
        if (path != null) return pool.load(path, 1);
        try (AssetFileDescriptor f = files.asset(name)) {
            return pool.load(f, 1);
        } catch (IOException e) {
            Log.w(TAG, "No sound " + name + ": " + e);
            return 0;
        }
    }

    void play(String event, int variant) {
        int[] list = ids.get(event);
        if (!on || list == null || list.length == 0) return;
        int id = list[Math.floorMod(variant, list.length)];
        if (id != 0 && pool.play(id, volume, volume, 1, 0, 1) == 0 && event.equals("boot")) waiting = id;
    }

    void release() { pool.release(); }
}
