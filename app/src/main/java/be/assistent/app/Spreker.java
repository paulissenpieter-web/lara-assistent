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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Leest voor met een Nederlandse stem van het toestel zelf. Stemmen die internet nodig hebben, worden niet gebruikt. */
final class Spreker {
    private final TextToSpeech tts;
    private final CountDownLatch klaar = new CountDownLatch(1);
    private final Keuzes keuzes;
    private volatile boolean gelukt;
    private volatile String laatste = "";
    private volatile boolean spreekt;
    private volatile Runnable naAfloop;

    Spreker(Context c) {
        keuzes = new Keuzes(c);
        tts = new TextToSpeech(c.getApplicationContext(), status -> { gelukt = status == TextToSpeech.SUCCESS; klaar.countDown(); });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { einde(id); }
            @Override public void onError(String id) { einde(id); }
            @Override public void onError(String id, int code) { einde(id); }
            @Override public void onStop(String id, boolean onderbroken) { einde(id); }
        });
    }

    private void einde(String id) {
        if (!id.equals(laatste)) return;
        spreekt = false;
        Runnable r = naAfloop;
        naAfloop = null;
        if (r != null) r.run();
    }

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
        List<Voice> er = stemmen();
        if (er.isEmpty()) return "Er staat nog geen Nederlandse stem op dit toestel. Installeer er een in de instellingen van Android, bij Tekst-naar-spraak.";
        Voice stem = er.get(0);
        for (Voice s : er) if (s.getName().equals(keuzes.stem())) stem = s;
        stop();
        List<String> zinnen = Tekst.zinnen(tekst);
        if (zinnen.isEmpty()) { if (daarna != null) daarna.run(); return null; }
        tts.setVoice(stem);
        tts.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(alsGesprek ? AudioAttributes.USAGE_VOICE_COMMUNICATION : AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        String reeks = Long.toString(System.nanoTime());
        laatste = reeks + "-" + (zinnen.size() - 1);
        naAfloop = daarna;
        spreekt = true;
        for (int i = 0; i < zinnen.size(); i++) {
            if (tts.speak(zinnen.get(i), TextToSpeech.QUEUE_ADD, new Bundle(), reeks + "-" + i) != TextToSpeech.SUCCESS) {
                spreekt = false; naAfloop = null; tts.stop();
                return "Het voorlezen lukte niet.";
            }
        }
        return null;
    }

    boolean spreekt() { return spreekt; }
    void stop() { naAfloop = null; spreekt = false; laatste = ""; tts.stop(); }
    void sluit() { stop(); tts.shutdown(); }
}
