package be.assistent.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.NoiseSuppressor;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Leest de microfoon op een eigen draad, in stukjes van 32 ms. */
final class Microfoon implements Opname.Bron {
    static final int STUK = 512;
    static final double MS = STUK * 1000.0 / Wav.HZ;
    private static final short[] EINDE = new short[0];

    /** Hoe luid het nu is, voor het beeld dat meeluistert. */
    static volatile double luid;

    private final AudioRecord rec;
    private final AcousticEchoCanceler echo;
    private final NoiseSuppressor ruis;
    private final ArrayBlockingQueue<short[]> rij = new ArrayBlockingQueue<>(400);  // ruim 12 seconden
    private volatile boolean open = true;

    @SuppressLint("MissingPermission")  // de dienst start enkel met toestemming
    Microfoon(Context c, boolean gesprek) throws java.io.IOException {
        int min = AudioRecord.getMinBufferSize(Wav.HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord r;
        try {
            r = new AudioRecord.Builder().setContext(c)
                    .setAudioSource(gesprek ? MediaRecorder.AudioSource.VOICE_COMMUNICATION : MediaRecorder.AudioSource.VOICE_RECOGNITION)
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(Wav.HZ).setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(Math.max(min, STUK * 16)).build();
        } catch (RuntimeException e) {
            throw new java.io.IOException("De microfoon is niet beschikbaar.");
        }
        rec = r;
        echo = AcousticEchoCanceler.isAvailable() ? AcousticEchoCanceler.create(rec.getAudioSessionId()) : null;
        if (echo != null) echo.setEnabled(true);
        ruis = gesprek && NoiseSuppressor.isAvailable() ? NoiseSuppressor.create(rec.getAudioSessionId()) : null;
        if (ruis != null) ruis.setEnabled(true);
        rec.startRecording();
        if (rec.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) { ruimOp(); throw new java.io.IOException("Een andere app gebruikt de microfoon."); }
        new Thread(this::lees, "microfoon").start();
    }

    private void lees() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
        while (open) {
            short[] s = new short[STUK];
            int n = 0;
            while (open && n < STUK) {
                int k = rec.read(s, n, STUK - n);
                if (k <= 0) { open = false; break; }
                n += k;
            }
            if (n == STUK) luid = Stem.niveau(s, n);
            if (n == STUK) while (!rij.offer(s)) rij.poll();  // te traag verwerkt: het oudste weg
        }
        while (!rij.offer(EINDE)) rij.poll();
        luid = 0;
        ruimOp();
    }

    private void ruimOp() {
        if (echo != null) echo.release();
        if (ruis != null) ruis.release();
        try { rec.stop(); } catch (IllegalStateException e) { /* stond al stil */ }
        rec.release();
    }

    /** Volgende stukje geluid; null als de microfoon weg is. */
    @Override public short[] volgende() throws InterruptedException {
        short[] s = rij.poll(3, TimeUnit.SECONDS);
        return s == null || s.length == 0 ? null : s;
    }

    /** Android geeft een app zonder zichtbaar scherm soms alleen stilte, zonder foutmelding. */
    boolean gedempt() {
        if (!open) return false;
        android.media.AudioRecordingConfiguration c = rec.getActiveRecordingConfiguration();
        return c != null && c.isClientSilenced();
    }

    void leeg() { rij.removeIf(s -> s.length > 0); }
    void sluit() { open = false; }
}
