package be.assistent.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Person;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.Telephony;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.format.DateFormat;
import java.util.Date;
import java.util.List;

/**
 * Leest de meldingen van WhatsApp en sms, als je dat aanzet. Al de rest wordt meteen genegeerd.
 * De berichten blijven in het werkgeheugen van deze telefoon: ze gaan ook niet naar je assistent.
 */
public class Berichten extends NotificationListenerService {
    private static final Postvak vak = new Postvak();
    private static volatile Berichten verbonden;

    static ComponentName wie(Context c) { return new ComponentName(c, Berichten.class); }
    static boolean mag(Context c) { return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(wie(c)); }
    static boolean aan(Context c) { return new Keuzes(c).berichten() && mag(c); }

    static void zetAan(Context c, boolean aan) {
        new Keuzes(c).zetBerichten(aan);
        if (!aan) vak.leeg();
        else if (mag(c)) { if (verbonden != null) verbonden.haalOp(); else requestRebind(wie(c)); }
    }

    /** Wat je hoort, en hoeveel berichten dat waren. */
    static Postvak.Uitslag lees(Context c, String via, String naam) {
        if (!aan(c)) return new Postvak.Uitslag("Ik mag je berichten nog niet lezen. Open de instellingen van de app en zet \"Berichten voorlezen\" aan.", 0);
        if (verbonden == null) {  // Android zette de dienst stil: vraag ze terug en wacht even
            requestRebind(wie(c));
            for (int i = 0; i < 30 && verbonden == null; i++) try { Thread.sleep(100); } catch (InterruptedException e) { break; }
            if (verbonden == null) return new Postvak.Uitslag("Ik kan nu niet aan je berichten. Probeer het straks nog eens.", 0);
        }
        return vak.lees(via, naam, System.currentTimeMillis(), t -> DateFormat.format("HH:mm", new Date(t)).toString());
    }

    @Override public void onListenerConnected() { verbonden = this; haalOp(); }
    @Override public void onListenerDisconnected() { verbonden = null; }
    @Override public void onDestroy() { verbonden = null; super.onDestroy(); }

    private void haalOp() {
        if (!new Keuzes(this).berichten()) return;
        try {
            StatusBarNotification[] er = getActiveNotifications();
            if (er != null) for (StatusBarNotification s : er) onNotificationPosted(s);
        } catch (RuntimeException e) { /* net losgekoppeld */ }
    }

    private String via(String pakket) {
        if (pakket.equals("com.whatsapp") || pakket.equals("com.whatsapp.w4b")) return Postvak.WHATSAPP;
        return pakket.equals(Telephony.Sms.getDefaultSmsPackage(this)) ? Postvak.SMS : "";
    }

    @Override public void onNotificationPosted(StatusBarNotification s) {
        if (s == null || !new Keuzes(this).berichten()) return;
        String via = via(s.getPackageName());
        Notification n = s.getNotification();
        if (via.isEmpty() || n == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        try {
            Bundle x = n.extras;
            Parcelable[] ruw = x.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (ruw == null || ruw.length == 0) {
                if (via.equals(Postvak.SMS) && Notification.CATEGORY_MESSAGE.equals(n.category))
                    vak.bij(new Postvak.Bericht(via, "", tekst(x.getCharSequence(Notification.EXTRA_TITLE)), tekst(x.getCharSequence(Notification.EXTRA_TEXT)), n.when > 0 ? n.when : s.getPostTime()));
                return;
            }
            String titel = groep(x), ander = tekst(x.getCharSequence(Notification.EXTRA_TITLE));
            List<Notification.MessagingStyle.Message> er = Notification.MessagingStyle.Message.getMessagesFromBundleArray(ruw);
            for (Notification.MessagingStyle.Message m : er) {
                Person p = m.getSenderPerson();
                if (p == null) continue;  // wat je zelf schreef
                String van = tekst(p.getName());
                vak.bij(new Postvak.Bericht(via, titel, van.isEmpty() ? ander : van, tekst(m.getText()), m.getTimestamp()));
            }
        } catch (RuntimeException e) { /* een melding die anders in elkaar zit, slaan we over */ }
    }

    /** Verdwijnt een melding omdat je het gesprek zelf opende, dan hoef je die berichten niet meer te horen. */
    @Override public void onNotificationRemoved(StatusBarNotification s, RankingMap r, int reden) {
        if (s == null || reden != REASON_APP_CANCEL && reden != REASON_APP_CANCEL_ALL && reden != REASON_CLICK) return;
        String via = via(s.getPackageName());
        Notification n = s.getNotification();
        if (via.isEmpty() || n == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        try { vak.gezien(via, groep(n.extras), tekst(n.extras.getCharSequence(Notification.EXTRA_TITLE))); } catch (RuntimeException e) { /* niets */ }
    }

    private static String groep(Bundle x) {
        return x.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION) ? tekst(x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)).replaceAll("\\s*\\(\\d+ [^)]*\\)$", "") : "";
    }
    private static String tekst(CharSequence t) { return t == null ? "" : t.toString().trim(); }
}
