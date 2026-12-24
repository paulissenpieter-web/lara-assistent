package be.assistent.app;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Leest voor met een Nederlandse stem van het toestel zelf. Stemmen die internet nodig hebben, worden niet gebruikt. */
final class Spreker {
    private final TextToSpeech tts;
    private final CountDownLatch klaar = new CountDownLatch(1);
    private final Keuzes keuzes;
    private volatile boolean gelukt;
    private volatile String laatste = "";
    private final ConcurrentHashMap<String, String> teksten = new ConcurrentHashMap<>();  // per zin die nog moet klinken, voor wie meevolgt

    /** Volgt het spreken: welke zin begint, en waar in die zin het volgende woord staat. Niet elke stem meldt de woorden. */
    interface Volger { void zin(String tekst); void woord(int plaats); default void stil() { } }
    volatile Volger volger;
    private volatile String wie = Keuzes.AURORA;
    private volatile boolean spreekt;
    private volatile Runnable naAfloop;
    private boolean open;      // er kunnen nog zinnen bijkomen
    private int zinNr;
    private volatile long begon;  // System.nanoTime bij het eerste woord, 0 als er nog niets klonk

    Spreker(Context c) {
        keuzes = new Keuzes(c);
        tts = new TextToSpeech(c.getApplicationContext(), status -> { gelukt = status == TextToSpeech.SUCCESS; klaar.countDown(); });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) {
                if (begon == 0) begon = System.nanoTime();
                Volger v = volger;
                String t = teksten.get(id);
                if (v != null && t != null) v.zin(t);
            }
            @Override public void onRangeStart(String id, int van, int tot, int frame) {
                Volger v = volger;
                if (v != null && teksten.containsKey(id)) v.woord(van);
            }
            @Override public void onDone(String id) { einde(id); }
            @Override public void onError(String id) { einde(id); }
            @Override public void onError(String id, int code) { einde(id); }
            @Override public void onStop(String id, boolean onderbroken) { einde(id); }
        });
    }

    /** Met de stem van wie het volgende antwoord klinkt. */
    void wordt(String w) { if (Keuzes.kent(w)) wie = w; }

    private void einde(String id) {
        teksten.remove(id);
        Runnable r;
        synchronized (this) {
            if (!id.equals(laatste)) return;
            laatste = "";
            if (open) return;
            spreekt = false;
            r = naAfloop;
            naAfloop = null;
        }
        meldStil();
        if (r != null) r.run();
    }

    private void meldStil() { Volger v = volger; if (v != null) v.stil(); }

    private boolean wacht() {
        try { return klaar.await(8, TimeUnit.SECONDS) && gelukt; }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); return false; }
    }

    /** Nederlandse stemmen op het toestel, Vlaamse eerst. Niet op de hoofddraad. */
    List<Voice> stemmen() {
        List<Voice> uit = new ArrayList<>();
        if (!wacht()) return uit;
        Set<Voice> alle = tts.getVoices();
        if (alle != null) for (Voice s : alle) {
            Locale l = s.getLocale();
            boolean nl = l.getLanguage().equals("nl") || l.getLanguage().equals("nld");
            if (nl && !s.isNetworkConnectionRequired() && !s.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) uit.add(s);
        }
        uit.sort(Comparator.comparing((Voice s) -> !s.getLocale().getCountry().startsWith("BE")).thenComparing(s -> -s.getQuality()).thenComparing(Voice::getName));
        return uit;
    }

    /** Begint te spreken. Geeft een foutmelding, of null als het lukt. Niet op de hoofddraad. */
    String zeg(String tekst, boolean alsGesprek, Runnable daarna) {
        String fout = open(alsGesprek);
        if (fout != null) return fout;
        List<String> zinnen = Tekst.zinnen(tekst);
        synchronized (this) { naAfloop = daarna; }
        if (!voeg(zinnen)) return "Het voorlezen lukte niet.";
        sluitAf();
        return null;
    }

    /** Begint een antwoord dat nog groeit: daarna 'voeg' per zin, en op het einde 'sluitAf'. Niet op de hoofddraad. */
    String open(boolean alsGesprek) {
        List<Voice> er = stemmen();
        if (er.isEmpty()) return "Er staat nog geen Nederlandse stem op dit toestel. Installeer er een in de instellingen van Android, bij Tekst-naar-spraak.";
        Voice stem = er.get(0);
        for (Voice s : er) if (s.getName().equals(keuzes.stem(wie))) stem = s;
        stop();
        tts.setVoice(stem);
        tts.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(alsGesprek ? AudioAttributes.USAGE_VOICE_COMMUNICATION : AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        synchronized (this) { open = spreekt = true; begon = 0; }
        return null;
    }

    boolean voeg(List<String> zinnen) {
        for (String z : zinnen) {
            synchronized (this) {
                if (!spreekt) return true;  // intussen onderbroken
                laatste = "z" + ++zinNr;
                if (volger != null) teksten.put(laatste, z);
                if (tts.speak(z, TextToSpeech.QUEUE_ADD, new Bundle(), laatste) == TextToSpeech.SUCCESS) continue;
            }
            stop();
            return false;
        }
        return true;
    }

    /** Er komt niets meer bij: na de laatste zin is het spreken klaar. */
    void sluitAf() {
        Runnable r;
        synchronized (this) {
            open = false;
            if (!laatste.isEmpty()) return;
            spreekt = false;
            r = naAfloop;
            naAfloop = null;
        }
        if (r != null) r.run();
    }
    long begon() { return begon; }

    boolean spreekt() { return spreekt; }
    void stop() {
        synchronized (this) { naAfloop = null; open = spreekt = false; laatste = ""; teksten.clear(); }
        tts.stop();
        meldStil();
    }
    void sluit() { stop(); tts.shutdown(); }
}
