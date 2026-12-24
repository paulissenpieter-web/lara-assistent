package be.assistent.app;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Handler;
import android.os.Looper;
import java.io.PrintWriter;
import java.io.StringWriter;

public class App extends Application {
    static final String LUISTER = "luister", VRAAG = "vraag", UPDATE = "update", VERTREK = "vertrek";
    static final int NR_GESPREK = 1, NR_VRAAG = 2, NR_UPDATE = 3, NR_VERTREK = 4;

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
        UpdateTaak.plan(this);
        Vertrek.herstel(this);
        AgendaTaak.plan(this);
    }

    static boolean veiligeStand(android.content.Context c) { return new Keuzes(c).valpartijen() >= 3; }
}
