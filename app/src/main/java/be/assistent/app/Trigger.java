package be.assistent.app;

import android.content.Context;
import android.content.res.AssetManager;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Luistert naar het triggerwoord, volledig op het toestel. Kent enkel dat woord en "iets anders". */
final class Trigger implements AutoCloseable {
    private static final double ZEKER = .7;
    private static final String MODEL_VERSIE = "nl-0.22";
    private final Model model;
    private final Recognizer oor;
    private final String[] woorden;

    Trigger(Context c, String zin) throws IOException {
        woorden = zin.split(" ");
        model = new Model(pakUit(c).getPath());
        try {
            oor = new Recognizer(model, Wav.HZ, new JSONArray().put(zin).put("[unk]").toString());
        } catch (IOException | RuntimeException e) {
            model.close();
            throw e;
        }
        oor.setWords(true);
    }

    /** Waar zodra het triggerwoord in dit stukje afgerond is. */
    boolean hoor(short[] s) {
        return oor.acceptWaveForm(s, s.length) && zitErin(oor.getResult(), woorden);
    }

    /** Sluit de zin nu af, bv. omdat het stil werd. */
    boolean rondAf() { boolean ja = zitErin(oor.getFinalResult(), woorden); oor.reset(); return ja; }

    void opnieuw() { oor.reset(); }

    static boolean zitErin(String json, String[] woorden) {
        try {
            JSONArray r = new JSONObject(json).optJSONArray("result");
            for (int i = 0; r != null && i + woorden.length <= r.length(); i++) {
                int n = 0;
                while (n < woorden.length && r.getJSONObject(i + n).getString("word").equals(woorden[n])
                        && r.getJSONObject(i + n).getDouble("conf") >= ZEKER) n++;
                if (n == woorden.length) return true;
            }
        } catch (JSONException e) { /* dan is het niets */ }
        return false;
    }

    private static synchronized File pakUit(Context c) throws IOException {
        File doel = new File(c.getNoBackupFilesDir(), "model-" + MODEL_VERSIE), klaar = new File(doel, "klaar");
        if (!klaar.exists()) {
            kopieer(c.getAssets(), "model", doel);
            Files.write(klaar.toPath(), new byte[0]);
        }
        return doel;
    }

    private static void kopieer(AssetManager a, String van, File naar) throws IOException {
        String[] in = a.list(van);
        if (in != null && in.length > 0) {
            Files.createDirectories(naar.toPath());
            for (String n : in) kopieer(a, van + "/" + n, new File(naar, n));
        } else try (InputStream s = a.open(van)) {
            Files.copy(s, naar.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    @Override public void close() { oor.close(); model.close(); }
}
