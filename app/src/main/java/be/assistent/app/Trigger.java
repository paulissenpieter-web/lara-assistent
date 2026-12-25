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

/** Luistert naar de triggerwoorden, volledig op het toestel. Kent enkel die woorden, enkele begroetingen die erop lijken en "iets anders". */
final class Trigger implements AutoCloseable {
    private static final double ZEKER = .7;
    // Zonder deze begroetingen houdt de herkenner "hallo papa" of "hallo Lara" voor het woord dat er het best op lijkt.
    private static final String[] LIJKT_OP = {"", "lara", "laura", "klara", "papa", "mama", "oma", "opa", "allemaal", "daar"};
    private static final String MODEL_VERSIE = "nl-0.22";
    private final Model model;
    static final String[] ONDERBREEK = {"stop", "nee"};
    private static final double ZEKER_KORT = .9;  // een kort woord moet duidelijker zijn dan "hallo Aurora"
    private final Recognizer oor;
    private Recognizer oorSpreek;  // enkel terwijl de assistent praat: kent ook "stop" en "nee"
    // Woorden die op "stop" lijken. Zonder deze houdt de herkenner "de stoppen zijn gesprongen" voor "stop".
    private static final java.util.List<String> LIJKT_OP_STOP = java.util.List.of("stoppen", "stopcontact", "gestopt");
    private static final double NEE_ECHT = .92, STOP_ECHT = .5;  // "een" en "minuten" lijken meer op "nee" dan iets op "stop"
    private static final double ROND = 400;  // milliseconden voor en na het woord die mee bekeken worden
    private final java.util.ArrayDeque<short[]> laatst = new java.util.ArrayDeque<>();  // de laatste seconden terwijl ze praat
    private String kort = "";
    private double spreekGevoed, kortBegin, kortEinde;  // milliseconden, geteld zoals oorSpreek
    private final String[] zinnen;
    private final String[][] woorden;
    private int welk;
    private double gevoed, begin, einde;  // milliseconden sinds het laden; Vosk telt ook door over de zinnen heen

    Trigger(Context c, String... zinnen) throws IOException {
        this.zinnen = zinnen;
        woorden = new String[zinnen.length][];
        for (int i = 0; i < zinnen.length; i++) woorden[i] = zinnen[i].split(" ");
        model = new Model(pakUit(c).getPath());
        try {
            oor = new Recognizer(model, Wav.HZ, new JSONArray(woordenlijst(zinnen)).toString());
        } catch (IOException | RuntimeException e) {
            model.close();
            throw e;
        }
        oor.setWords(true);
    }

    /** Alles wat de herkenner mag horen. */
    static java.util.List<String> woordenlijst(String... zinnen) {
        java.util.Set<String> uit = new java.util.LinkedHashSet<>(java.util.List.of(zinnen));
        for (String z : zinnen) if (z.contains(" ")) for (String l : LIJKT_OP) uit.add((z.substring(0, z.indexOf(' ')) + " " + l).trim());
        uit.add("[unk]");
        return new java.util.ArrayList<>(uit);
    }

    /** Welk triggerwoord je laatst zei: de plaats in de lijst van de constructor. */
    int welk() { return welk; }

    /** Zoals hoor(), maar terwijl de assistent praat. Dan volstaat ook "stop" of "nee"; zie kort(). */
    boolean hoorTijdensSpreken(short[] s) {
        gevoed += Opname.ms(s);
        if (oorSpreek == null) return oor.acceptWaveForm(s, s.length) && raak(oor.getResult());
        spreekGevoed += Opname.ms(s);
        laatst.add(s);
        if (laatst.size() * Opname.ms(s) > 5000) laatst.poll();
        if (!oorSpreek.acceptWaveForm(s, s.length)) return false;
        String json = oorSpreek.getResult();
        kort = "";
        if (raak(json)) return true;
        kort = kortWoord(json);
        double[] t = kort.isEmpty() ? null : plek(json, new String[]{kort});
        kortBegin = t == null ? 0 : t[0];
        kortEinde = t == null ? 0 : t[1];
        return !kort.isEmpty();
    }

    /** "stop" of "nee" als dat haar onderbrak, anders "". */
    String kort() { return kort; }

    /**
     * Zei iemand echt "stop" of "nee", of was het haar eigen stem uit de luidspreker? De herkenner kent terwijl ze praat maar
     * enkele woorden, en maakt van "hoofdstad" dan "stop". Daarom hier nog eens, met de woorden van haar antwoord erbij.
     */
    boolean echtGezegd(String antwoord) {
        java.util.List<short[]> stuk = new java.util.ArrayList<>();
        double tot = spreekGevoed;
        for (java.util.Iterator<short[]> i = laatst.descendingIterator(); i.hasNext(); ) {
            short[] s = i.next();
            double van = tot - Opname.ms(s);
            if (tot <= kortBegin - ROND) break;
            if (van < kortEinde + ROND) stuk.add(0, s);
            tot = van;
        }
        try (Recognizer r = new Recognizer(model, Wav.HZ, new JSONArray(metAntwoord(antwoord)).toString())) {
            r.setWords(true);
            for (short[] s : stuk) if (r.acceptWaveForm(s, s.length) && kortWoord(r.getResult(), kort)) return true;
            return kortWoord(r.getFinalResult(), kort);
        } catch (IOException | RuntimeException e) { return true; }  // lukt nakijken niet, dan telt wat we hoorden
    }

    private static boolean kortWoord(String json, String woord) {
        try {
            JSONArray r = new JSONObject(json).optJSONArray("result");
            for (int i = 0; r != null && i < r.length(); i++)
                if (r.getJSONObject(i).getString("word").equals(woord) && r.getJSONObject(i).getDouble("conf") >= (woord.equals("nee") ? NEE_ECHT : STOP_ECHT)) return true;
        } catch (JSONException e) { /* dan is het niets */ }
        return false;
    }

    /** De woorden om tussen te kiezen: die van haar antwoord, de onderbreekwoorden en wat daarop lijkt. */
    static java.util.List<String> metAntwoord(String antwoord) {
        java.util.Set<String> uit = new java.util.LinkedHashSet<>(java.util.List.of(ONDERBREEK));
        uit.addAll(LIJKT_OP_STOP);
        for (String w : antwoord.toLowerCase(java.util.Locale.ROOT).split("[^\\p{L}]+")) if (!w.isEmpty()) uit.add(w);
        uit.add("[unk]");
        return new java.util.ArrayList<>(uit);
    }

    /** Hoeveel milliseconden geluid er kwam sinds dat woord begon. */
    double sindsKort() { return spreekGevoed - kortBegin; }

    /** Zet het luisteren naar "stop" en "nee" klaar. Lukt dat niet, dan werkt het triggerwoord nog. */
    void beginSpreken() {
        kort = "";
        laatst.clear();
        try {
            if (oorSpreek == null) {
                java.util.List<String> lijst = woordenlijst(zinnen);
                lijst.addAll(java.util.List.of(ONDERBREEK));
                oorSpreek = new Recognizer(model, Wav.HZ, new JSONArray(lijst).toString());
                oorSpreek.setWords(true);
                spreekGevoed = 0;
            } else oorSpreek.reset();
        } catch (IOException | RuntimeException e) { oorSpreek = null; }
        oor.reset();
    }

    /** Het eerste onderbreekwoord in dit resultaat, of "". */
    static String kortWoord(String json) {
        try {
            JSONArray r = new JSONObject(json).optJSONArray("result");
            for (int i = 0; r != null && i < r.length(); i++)
                for (String w : ONDERBREEK)
                    if (r.getJSONObject(i).getString("word").equals(w) && r.getJSONObject(i).getDouble("conf") >= ZEKER_KORT) return w;
        } catch (JSONException e) { /* dan is het niets */ }
        return "";
    }

    /** Waar zodra een triggerwoord in dit stukje afgerond is. */
    boolean hoor(short[] s) {
        gevoed += Opname.ms(s);
        return oor.acceptWaveForm(s, s.length) && raak(oor.getResult());
    }

    /** Sluit de zin nu af, bv. omdat het stil werd. */
    boolean rondAf() { boolean ja = raak(oor.getFinalResult()); oor.reset(); return ja; }

    private boolean raak(String json) {
        double[] laatst = null;
        for (int i = 0; i < woorden.length; i++) {
            double[] t = plek(json, woorden[i]);
            if (t != null && (laatst == null || t[1] > laatst[1])) { laatst = t; welk = i; }
        }
        if (laatst == null) return false;
        begin = laatst[0]; einde = laatst[1];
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

    @Override public void close() { if (oorSpreek != null) oorSpreek.close(); oor.close(); model.close(); }
}
