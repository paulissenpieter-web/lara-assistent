package be.assistent.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

final class Meldingen {
    private Meldingen() {}

    /** Eén tik start het luisteren. Android geeft de microfoon enkel na zo'n tik, niet vanzelf vanuit de achtergrond. */
    static void vraagStart(Context c, String tekst) { vraag(c, tekst, GesprekDienst.LUISTER, 10); }
    static void vraagAuto(Context c, String auto) { vraag(c, "Verbonden met " + auto + ". Tik om te luisteren tijdens de rit.", GesprekDienst.AUTO, 11); }

    private static void vraag(Context c, String tekst, String wat, int nr) {
        PendingIntent tik = PendingIntent.getForegroundService(c, nr, new Intent(c, GesprekDienst.class).setAction(wat), PendingIntent.FLAG_IMMUTABLE);
        toon(c, App.NR_VRAAG, new Notification.Builder(c, App.VRAAG).setContentTitle(new Keuzes(c).naam()).setContentText(tekst)
                .setStyle(new Notification.BigTextStyle().bigText(tekst)).setContentIntent(tik).setAutoCancel(true));
    }

    static void update(Context c, String titel, String tekst, Intent bij) {
        Intent doel = bij != null ? bij : new Intent(c, InstellingenActivity.class);
        PendingIntent tik = PendingIntent.getActivity(c, 20, doel, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        toon(c, App.NR_UPDATE, new Notification.Builder(c, App.UPDATE).setContentTitle(titel).setContentText(tekst)
                .setStyle(new Notification.BigTextStyle().bigText(tekst)).setContentIntent(tik).setAutoCancel(true));
    }

    /** Op een vergrendeld scherm staat alleen de titel: in de tekst kan een klantnaam zitten. */
    static void vertrek(Context c, String titel, String tekst) {
        PendingIntent tik = PendingIntent.getActivity(c, 30, new Intent(c, HoofdActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification kort = new Notification.Builder(c, App.VERTREK).setSmallIcon(R.drawable.melding).setContentTitle(titel).build();
        toon(c, App.NR_VERTREK, new Notification.Builder(c, App.VERTREK).setContentTitle(titel).setContentText(tekst)
                .setStyle(new Notification.BigTextStyle().bigText(tekst)).setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(kort).setContentIntent(tik).setAutoCancel(true));
    }

    static boolean mag(Context c) { return c.getSystemService(NotificationManager.class).areNotificationsEnabled(); }

    /** Een melding van de assistent: id, soort, titel, tekst en naar. Op een vergrendeld scherm staat alleen de titel. */
    static void app(Context c, org.json.JSONObject m) {
        String id = m.optString("id"), titel = m.optString("titel"), tekst = m.optString("tekst"), naar = m.optString("naar");
        Intent open = new Intent(c, HoofdActivity.class).setData(android.net.Uri.parse("melding:" + android.net.Uri.encode(id)));
        if (naar.matches("[a-z][a-z0-9-]{0,30}")) open.putExtra("naar", naar);
        PendingIntent tik = PendingIntent.getActivity(c, 50, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String kanaal = "timer".equals(m.optString("soort")) ? App.TIMER : App.HERINNER;
        Notification kort = new Notification.Builder(c, kanaal).setSmallIcon(R.drawable.melding).setContentTitle(titel).build();
        c.getSystemService(NotificationManager.class).notify("app:" + id, 1, new Notification.Builder(c, kanaal).setSmallIcon(R.drawable.melding)
                .setContentTitle(titel).setContentText(tekst).setStyle(new Notification.BigTextStyle().bigText(tekst)).setCategory(Notification.CATEGORY_REMINDER)
                .setWhen(m.optLong("ms")).setShowWhen(true).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(kort).setContentIntent(tik).setAutoCancel(true).build());
    }

    /** Een ander scherm openen vraagt een tik als de app niet openstaat. */
    static void open(Context c, String titel, Intent wat) {
        PendingIntent tik = PendingIntent.getActivity(c, 40, wat, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        toon(c, App.NR_OPEN, new Notification.Builder(c, App.VRAAG).setContentTitle(titel).setContentText("Tik om te openen")
                .setTimeoutAfter(10 * 60_000L).setContentIntent(tik).setAutoCancel(true));
    }

    /** Blijft rinkelen tot je stopt, hoogstens een minuut. */
    static void timer(Context c, int id, String naam, String duur) {
        PendingIntent stop = Klok.tik(c, Klok.STOP, id);
        Notification n = new Notification.Builder(c, App.TIMER).setSmallIcon(R.drawable.melding).setContentTitle(naam.isEmpty() ? "Je timer is af" : "Timer " + naam + " is af")
                .setContentText(duur + (duur.startsWith("1 ") && !duur.contains(" en ") ? " is om" : " zijn om")).setCategory(Notification.CATEGORY_ALARM).setTimeoutAfter(60_000).setAutoCancel(true)
                .setContentIntent(stop).addAction(new Notification.Action.Builder(null, "Stop", stop).build()).build();
        n.flags |= Notification.FLAG_INSISTENT;
        c.getSystemService(NotificationManager.class).notify("timer", id, n);
    }
    static void timerWeg(Context c, int id) { c.getSystemService(NotificationManager.class).cancel("timer", id); }

    private static void toon(Context c, int nr, Notification.Builder b) {
        c.getSystemService(NotificationManager.class).notify(nr, b.setSmallIcon(R.drawable.melding).build());
    }
}
