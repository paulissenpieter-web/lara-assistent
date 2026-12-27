package be.assistent.app;

import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.net.Uri;
import android.provider.Settings;
import java.io.IOException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Wat de assistent bij een antwoord aan deze telefoon kan vragen. Alleen deze vaste lijst; iets anders gebeurt niet.
 * Bellen doet de app nooit zelf: ze zet het nummer klaar en jij tikt op bellen.
 */
final class Opdracht {
    static final String KAN = "timer navigeer bel locatie berichten document document_bewaar deel mappen auto";
    private final Context c;
    private final Server server;
    private Intent klaar, anders;
    private String titel = "";

    Opdracht(Context c, Server server) { this.c = c; this.server = server; }

    /** Doet een opdracht, of zet ze klaar tot start(). Geeft de tekst die het antwoord vervangt, of "". Niet op de hoofddraad. */
    String doe(JSONObject o) { return doe(o, null); }

    String doe(JSONObject o, Server.Voortgang voortgang) {
        try {
            switch (o.optString("soort")) {
                case "timer": Klok.zet(c, o.getInt("id"), o.getInt("seconden"), o.optString("naam")); return "";
                case "timer_weg": Klok.stop(c, o.getInt("id")); return "";
                case "navigeer": return navigeer(o.getString("adres"));
                case "bel": return bel(o);
                case "locatie": return locatie(o);
                case "berichten": return berichten(o);
                case "document": return document(o, voortgang);
                default: return "";
            }
        } catch (JSONException | IOException e) { return ""; }
    }

    /** Alle opdrachten van een antwoord. */
    String doeAlles(JSONArray alle) {
        String uit = "";
        for (int i = 0; alle != null && i < alle.length(); i++) {
            JSONObject o = alle.optJSONObject(i);
            String t = o == null ? "" : doe(o);
            if (!t.isEmpty()) uit = t;
        }
        return uit;
    }

    boolean wacht() { return klaar != null; }

    /** Mag er nu een ander scherm open? Vanuit de achtergrond laat Android dat niet toe, tenzij "Weergeven over andere apps" aanstaat. */
    private boolean magOpenen() {
        return (App.zichtbaar() || Settings.canDrawOverlays(c)) && !c.getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    /** Wat je erbij moet horen als er eerst een tik nodig is. */
    String hint() { return klaar == null || magOpenen() ? "" : " Tik op de melding op je telefoon."; }

    /** Opent wat klaarstaat: de navigatie of de telefoon. */
    void start() {
        Intent i = klaar, tweede = anders;
        klaar = anders = null;
        if (i == null) return;
        if (!magOpenen()) { Meldingen.open(c, titel, i); return; }
        try { c.startActivity(i); }
        catch (ActivityNotFoundException e) {
            try { if (tweede != null) c.startActivity(tweede); } catch (ActivityNotFoundException f) { /* geen kaarten-app */ }
        }
    }

    private void zetKlaar(String t, Intent i, Intent uitwijk) {
        titel = t;
        klaar = i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        anders = uitwijk == null ? null : uitwijk.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private String navigeer(String adres) {
        if (adres.trim().isEmpty()) return "";
        zetKlaar("Start de navigatie", new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(adres) + "&mode=d")),
                new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(adres))));
        return "";
    }

    private String bel(JSONObject o) throws JSONException, IOException {
        String nummer = o.optString("nummer"), tekst;
        if (nummer.isEmpty()) {
            if (!Contacten.aan(c)) tekst = "Ik mag nog niet in je contacten kijken. Open de instellingen van de app en zet \"Nummers opzoeken om te bellen\" aan.";
            else {
                Contacten.Keuze k = Contacten.zoek(Contacten.lijst(c), o.getString("naam"));
                tekst = k.tekst;
                nummer = k.nummer;
            }
        } else tekst = "";
        if (Contacten.isNummer(nummer)) zetKlaar("Bel nu", new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", nummer, null)), null);
        if (tekst.isEmpty()) return "";
        return klaar(o, new JSONObject().put("tekst", tekst), tekst);
    }

    private String locatie(JSONObject o) throws JSONException, IOException {
        Location l = Vertrek.magLocatie(c) ? Vertrek.meet(c) : null;
        JSONObject v = new JSONObject();
        if (l != null) v.put("lat", l.getLatitude()).put("lon", l.getLongitude());
        return klaar(o, v, "");
    }

    /** De assistent krijgt alleen te horen dat er iets voorgelezen is, niet wat of van wie. */
    private String berichten(JSONObject o) throws JSONException {
        String via = o.optString("via");
        Postvak.Uitslag u = Berichten.lees(c, via.equals("whatsapp") ? Postvak.WHATSAPP : via.equals("sms") ? Postvak.SMS : "", o.optString("naam"));
        String kort = u.aantal == 0 ? "Er was niets om voor te lezen, of ik mocht er niet aan." : u.aantal == 1 ? "Ik las 1 bericht voor op je telefoon." : "Ik las " + u.aantal + " berichten voor op je telefoon.";
        String antwoord = klaar(o, new JSONObject().put("tekst", kort), kort);
        return antwoord.contains(kort) ? antwoord.replace(kort, u.tekst) : u.tekst;
    }

    private String document(JSONObject o, Server.Voortgang voortgang) throws JSONException {
        String actie = o.optString("actie"), sleutel = o.optString("sleutel"), naam = o.optString("naam");
        if ("open".equals(actie)) {
            Intent i = Documenten.open(c, sleutel);
            if (i == null) return klaar(o, new JSONObject().put("actie", "open").put("tekst", "Ik vind " + naam + " niet meer op je telefoon"), "Ik vind " + naam + " niet meer op je telefoon.");
            zetKlaar("Open " + naam, i, null);
            return "";
        }
        if ("lees".equals(actie)) {
            if (voortgang != null) voortgang.op(-1, "Ik haal " + naam + " op van je telefoon…");
            String fout = Documenten.upload(c, server, sleutel, voortgang);
            if (!fout.isEmpty()) {
                return klaar(o, new JSONObject().put("actie", "lees").put("gelukt", false).put("tekst", fout), fout);
            }
            if (voortgang != null) voortgang.op(-1, "Ik lees " + naam + " volledig uit op je server…");
            return klaar(o, new JSONObject().put("actie", "lees").put("gelukt", true).put("sleutel", sleutel), "Het lezen van " + naam + " duurde te lang.", 420_000);
        }
        if ("bewaar".equals(actie)) {
            Documenten.OpslagResultaat r = Documenten.slaOp(c, server, sleutel, naam, o.optString("mime"), voortgang);
            return klaar(o, new JSONObject()
                    .put("actie", "bewaar")
                    .put("gelukt", r.gelukt)
                    .put("sleutel", sleutel)
                    .put("tekst", r.tekst), r.tekst, 60_000);
        }
        return "";
    }

    private String klaar(JSONObject o, JSONObject v, String anders) throws JSONException {
        return klaar(o, v, anders, 60_000);
    }

    private String klaar(JSONObject o, JSONObject v, String anders, int wacht) throws JSONException {
        try {
            String t = server.json("/api/opdracht-klaar", v.put("nr", o.getString("nr")), wacht).optString("tekst");
            return t.isEmpty() ? anders : t;
        } catch (IOException e) { return anders; }
    }
}
