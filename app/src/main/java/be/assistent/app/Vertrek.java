package be.assistent.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.location.LocationRequest;
import android.os.CancellationSignal;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Op tijd vertrekken. De server rekent; de app meet af en toe een keer de locatie en toont de waarschuwing.
 * Dezelfde metingen vertellen haar wanneer je op een bekende plaats aankomt en vertrekt.
 * Er loopt dus geen dienst: een alarm start een korte taak, en die zet het volgende alarm.
 */
final class Vertrek {
    static final String KIJK = "be.assistent.VERTREK_KIJK", MELD = "be.assistent.VERTREK_MELD";
    private static final long OPNIEUW = 15 * 60_000L, METING_GELDIG = 4 * 60_000L;
    private static final Object slot = new Object();
    private Vertrek() {}

    static boolean magLocatie(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }
    static boolean magAltijd(Context c) {
        return magLocatie(c) && c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    static String recht(Context c) { return magAltijd(c) ? "altijd" : magLocatie(c) ? "gebruik" : "nee"; }

    /** Alarmen verdwijnen bij een herstart, een update of een gedwongen stop. Daarom zetten we ze bij elke start opnieuw. */
    static void herstel(Context c) {
        Keuzes k = new Keuzes(c);
        if (!k.vertrek()) return;
        zetAlarm(c, KIJK, Math.max(System.currentTimeMillis() + 10_000, k.vertrekKijk()));
        VertrekAntwoord.Melding m = VertrekAntwoord.Melding.lees(k.vertrekGepland());
        if (m != null) zetAlarm(c, MELD, m.om);
    }

    static void zetAan(Context c, boolean aan) {
        Keuzes k = new Keuzes(c);
        k.zetVertrek(aan);
        if (aan) { k.zetVertrekStand("Nog niet gekeken."); VertrekTaak.start(c); return; }
        k.zetVertrekStand("");
        k.zetPlaatsen(false);
        k.zetPunten("[]");
        plan(c, null);
        c.getSystemService(AlarmManager.class).cancel(tik(c, KIJK));
    }

    private static PendingIntent tik(Context c, String wat) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, VertrekOntvanger.class).setAction(wat), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static void zetAlarm(Context c, String wat, long wanneer) {
        AlarmManager a = c.getSystemService(AlarmManager.class);
        if (a.canScheduleExactAlarms()) a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, wanneer, tik(c, wat));
        else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, wanneer, tik(c, wat));
    }

    static void planKijk(Context c, long wacht) {
        long wanneer = System.currentTimeMillis() + wacht;
        new Keuzes(c).zetVertrekKijk(wanneer);
        zetAlarm(c, KIJK, wanneer);
    }

    /** Vervangt de waarschuwing die klaarstaat. Null haalt ze weg. */
    private static void plan(Context c, VertrekAntwoord.Melding m) {
        new Keuzes(c).zetVertrekGepland(m == null ? "" : m.bewaar());
        if (m == null) c.getSystemService(AlarmManager.class).cancel(tik(c, MELD));
        else zetAlarm(c, MELD, m.om);
    }

    /** Toont de klaargezette waarschuwing, ook zonder verbinding. */
    static void meldGepland(Context c) {
        synchronized (slot) {
            Keuzes k = new Keuzes(c);
            VertrekAntwoord.Melding m = VertrekAntwoord.Melding.lees(k.vertrekGepland());
            if (!k.vertrek() || m == null || m.om > System.currentTimeMillis() + 60_000) return;
            plan(c, null);
            if (!m.verlopen(System.currentTimeMillis())) toon(c, m);
        }
    }

    private static void toon(Context c, VertrekAntwoord.Melding m) {
        if (!new Keuzes(c).nieuweVertrekMelding(m.id)) return;
        Meldingen.vertrek(c, m.titel, m.tekst);
        GesprekDienst.zegInAuto(m.spreek);
    }

    private static JSONObject vraag(Context c, Keuzes k) throws JSONException {
        return new JSONObject().put("recht", recht(c)).put("toestel", k.toestel()).put("thuis", k.thuis()).put("auto", k.inAuto());
    }

    private static double nauwkeurig(Location l) { return l.hasAccuracy() ? l.getAccuracy() : 1000; }
    private static String tijd(Location l) { return Instant.ofEpochMilli(l.getTime()).atZone(ZoneId.systemDefault()).toOffsetDateTime().toString(); }

    /** Zonder verbinding wacht de meting op dit toestel. */
    private static boolean bewaarPunt(Context c, Keuzes k, Location l) {
        if (l == null) l = meet(c);
        if (l == null) return false;
        try { k.zetPunten(Punten.voegToe(k.punten(), l.getLatitude(), l.getLongitude(), nauwkeurig(l), l.getTime(), tijd(l))); return true; }
        catch (JSONException e) { return false; }
    }

    /** Eén ronde. Niet op de hoofddraad. */
    static void kijk(Context c) {
        Keuzes k = new Keuzes(c);
        if (!k.vertrek()) return;
        planKijk(c, OPNIEUW);  // gaat er hieronder iets mis, dan proberen we het later vanzelf opnieuw
        String stand;
        // Met "bij gebruik van de app" kan meten alleen terwijl de app openstaat.
        boolean magNu = magAltijd(c) || magLocatie(c) && App.zichtbaar();
        Location l = null;
        try {
            Server server = new Server(c);
            VertrekAntwoord a = server.vertrek(vraag(c, k).put("punten", Punten.lees(k.punten())));
            k.zetPunten("[]");
            k.zetPlaatsen(a.plaatsen && !k.thuis());
            boolean gemeten = true;
            boolean nodig = a.aan && a.locatieNodig;
            if (nodig) {
                l = magNu ? meet(c) : null;
                gemeten = l != null;
                if (l != null) a = server.vertrek(vraag(c, k).put("lat", l.getLatitude()).put("lon", l.getLongitude())
                        .put("nauwkeurig", nauwkeurig(l)).put("tijd", tijd(l)));
            }
            if (a.nieuws) MeldingTaak.start(c);
            synchronized (slot) {
                if (!k.vertrek()) return;  // net uitgezet
                if (a.melding != null) toon(c, a.melding);
                // Zonder meting weet de server niets nieuws: laat dan staan wat al klaarstond.
                if (a.gepland != null || gemeten || !a.aan) plan(c, a.gepland);
                planKijk(c, a.wacht);
            }
            stand = !a.aan ? "Staat nog uit bij Instellingen van je assistent." : !magNu ? "Ik mag je locatie nu niet gebruiken. Kies \"Altijd toestaan\"."
                    : !gemeten ? "Je locatie was niet te vinden. Staat de locatie van je telefoon aan?"
                    : nodig ? "Gelukt, ik heb je locatie." : a.plaatsen ? "Gelukt." : "Gelukt. Er komt geen afspraak met een adres aan, dus ik hoefde je locatie niet te meten.";
            if (a.aan && magNu && !magAltijd(c)) stand += " Let op: ik kijk nu enkel als de app openstaat. Kies \"Altijd toestaan\" om vanzelf gewaarschuwd te worden.";
        } catch (IOException | JSONException e) {
            stand = "Niet gelukt: " + e.getMessage();
            if (k.plaatsen() && k.vertrek() && magNu && bewaarPunt(c, k, l)) stand += " Waar je bent, geef ik door zodra er weer verbinding is.";
        }
        k.zetVertrekStand("Laatst gekeken om " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + ". " + stand);
    }

    /** Meet één keer, hoogstens 25 seconden. Null als het niet lukt. */
    @SuppressLint("MissingPermission")
    static Location meet(Context c) {
        LocationManager m = c.getSystemService(LocationManager.class);
        Location beste = null;
        for (String bron : new String[]{LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
            if (!m.hasProvider(bron) || !m.isProviderEnabled(bron)) continue;
            Location l = m.getLastKnownLocation(bron);
            if (l != null && vers(l) && (beste == null || l.getTime() > beste.getTime())) beste = l;
        }
        if (beste != null) return beste;
        for (String bron : new String[]{LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER}) {
            if (!m.hasProvider(bron) || !m.isProviderEnabled(bron)) continue;
            CancellationSignal stop = new CancellationSignal();
            CompletableFuture<Location> uit = new CompletableFuture<>();
            LocationRequest vraag = new LocationRequest.Builder(0).setQuality(LocationRequest.QUALITY_BALANCED_POWER_ACCURACY).setDurationMillis(25_000).build();
            m.getCurrentLocation(bron, vraag, stop, Runnable::run, uit::complete);
            try { Location l = uit.get(25, TimeUnit.SECONDS); if (l != null && vers(l)) return l; }
            catch (TimeoutException | ExecutionException e) { stop.cancel(); }
            catch (InterruptedException e) { stop.cancel(); Thread.currentThread().interrupt(); return null; }
        }
        return null;
    }

    private static boolean vers(Location l) {
        return System.currentTimeMillis() - l.getTime() < METING_GELDIG && (!l.hasAccuracy() || l.getAccuracy() <= 2000);
    }
}
