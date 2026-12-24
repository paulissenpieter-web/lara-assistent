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
    private double gevoed, begin, einde;  // milliseconden sinds het laden; Vosk telt ook door over de zinnen heen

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
        gevoed += Opname.ms(s);
        return oor.acceptWaveForm(s, s.length) && raak(oor.getResult());
    }

    /** Sluit de zin nu af, bv. omdat het stil werd. */
    boolean rondAf() { boolean ja = raak(oor.getFinalResult()); oor.reset(); return ja; }

    private boolean raak(String json) {
        double[] t = plek(json, woorden);
        if (t == null) return false;
        begin = t[0]; einde = t[1];
        return true;
    }

    /** Hoeveel milliseconden geluid er al kwam na het triggerwoord, en hoelang het woord zelf duurde. */
    double sindsEinde() { return gevoed - einde; }
    double duur() { return einde - begin; }

    void opnieuw() { oor.reset(); }

    static boolean zitErin(String json, String[] woorden) { return plek(json, woorden) != null; }

    /** Begin en einde van het triggerwoord in milliseconden, of null. Bij herhaling telt het laatste. */
    static double[] plek(String json, String[] woorden) {
        double[] uit = null;
        try {
            JSONArray r = new JSONObject(json).optJSONArray("result");
            for (int i = 0; r != null && i + woorden.length <= r.length(); i++) {
                int n = 0;
                while (n < woorden.length && r.getJSONObject(i + n).getString("word").equals(woorden[n])
                        && r.getJSONObject(i + n).getDouble("conf") >= ZEKER) n++;
                if (n == woorden.length)
                    uit = new double[]{r.getJSONObject(i).optDouble("start", 0) * 1000, r.getJSONObject(i + n - 1).optDouble("end", 0) * 1000};
            }
        } catch (JSONException e) { /* dan is het niets */ }
        return uit;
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
