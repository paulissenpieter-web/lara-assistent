package be.assistent.app;

import android.app.Activity;
import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.io.PrintWriter;
import java.io.StringWriter;

public class App extends Application {
    static final String LUISTER = "luister", VRAAG = "vraag", UPDATE = "update", VERTREK = "vertrek", TIMER = "timer", HERINNER = "herinner";
    static final int NR_GESPREK = 1, NR_VRAAG = 2, NR_UPDATE = 3, NR_VERTREK = 4, NR_OPEN = 5;
    private static volatile int open;

    @Override public void onCreate() {
        super.onCreate();
        Keuzes k = new Keuzes(this);
        // Crasht een nieuwe versie telkens, dan opent de app in een veilige stand waarin bijwerken nog kan.
        Thread.UncaughtExceptionHandler gewoon = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((draad, fout) -> {
            StringWriter w = new StringWriter();
            fout.printStackTrace(new PrintWriter(w));
            k.zetLaatsteFout(w.toString().substring(0, Math.min(3000, w.getBuffer().length())));
            k.zetValpartijen(k.valpartijen() + 1);
            if (gewoon != null) gewoon.uncaughtException(draad, fout);
        });
        new Handler(Looper.getMainLooper()).postDelayed(() -> k.zetValpartijen(0), 60_000);

        NotificationManager m = getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel(LUISTER, "Gesprek en luisteren", NotificationManager.IMPORTANCE_LOW));
        m.createNotificationChannel(new NotificationChannel(VRAAG, "Auto en starten", NotificationManager.IMPORTANCE_HIGH));
        m.createNotificationChannel(new NotificationChannel(UPDATE, "Updates", NotificationManager.IMPORTANCE_DEFAULT));
        m.createNotificationChannel(new NotificationChannel(VERTREK, "Op tijd vertrekken", NotificationManager.IMPORTANCE_HIGH));
        m.createNotificationChannel(new NotificationChannel(HERINNER, "Herinneringen", NotificationManager.IMPORTANCE_HIGH));
        NotificationChannel timer = new NotificationChannel(TIMER, "Timer", NotificationManager.IMPORTANCE_HIGH);
        timer.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        timer.enableVibration(true);
        m.createNotificationChannel(timer);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityStarted(Activity a) { if (a instanceof HologramActivity) return; open++; Hologram.kijkNa(); }
            @Override public void onActivityStopped(Activity a) { if (a instanceof HologramActivity) return; open--; Hologram.kijkNa(); }
            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityResumed(Activity a) {}
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) {}
        });
        UpdateTaak.plan(this);
        Vertrek.herstel(this);
        Klok.herstel(this);
        AppMeldingen.herstel(this);
        AgendaTaak.plan(this);
    }

    /** Staat er nu een scherm van de app open? */
    static boolean zichtbaar() { return open > 0; }

    static boolean veiligeStand(android.content.Context c) { return new Keuzes(c).valpartijen() >= 3; }
}
