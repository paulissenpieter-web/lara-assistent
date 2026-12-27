package be.assistent.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/** Instellingen van dit toestel. */
final class Keuzes {
    private final SharedPreferences p;
    Keuzes(Context c) {
        p = c.getSharedPreferences("keuzes", Context.MODE_PRIVATE);
        if (!p.getBoolean("migratie_lara", false)) {
            SharedPreferences.Editor e = p.edit().putBoolean("migratie_lara", true);
            if ("aurora".equalsIgnoreCase(p.getString("naam_" + AURORA, "").trim())) e.putString("naam_" + AURORA, "Lara");
            if ("hallo aurora".equalsIgnoreCase(Tekst.trigger(p.getString("trigger_" + AURORA, "")))) e.putString("trigger_" + AURORA, "hallo lara");
            e.apply();
        }
    }

    /** Eerste adres eerst; het tweede is de uitwijk. */
    List<String> adressen() {
        List<String> uit = new ArrayList<>();
        for (String s : new String[]{"adres1", "adres2"}) {
            String a = Adres.maakNet(p.getString(s, ""));
            if (a != null && !uit.contains(a)) uit.add(a);
        }
        return uit;
    }
    String adres(int n) { return p.getString("adres" + n, ""); }
    void zetAdres(int n, String a) { p.edit().putString("adres" + n, a == null ? "" : a).apply(); }

    String naam() { return p.getString("naam", "Lara"); }
    void zetNaam(String n) { if (!n.isEmpty() && n.length() <= 40) p.edit().putString("naam", n).apply(); }

    // Lara is de privémodus (interne sleutel "aurora" blijft voor compatibiliteit). Barbara is het gewone gesprek, online.
    static final String AURORA = "aurora", BARBARA = "barbara";
    static boolean kent(String wie) { return AURORA.equals(wie) || BARBARA.equals(wie); }

    String naam(String wie) { return p.getString("naam_" + wie, wie.equals(BARBARA) ? "Barbara" : "Lara"); }
    void zetNaam(String wie, String n) { if (!n.isEmpty() && n.length() <= 40) p.edit().putString("naam_" + wie, n).apply(); }

    String trigger(String wie) { String t = Tekst.trigger(p.getString("trigger_" + wie, "")); return t.isEmpty() ? "hallo " + (wie.equals(BARBARA) ? "barbara" : "lara") : t; }
    void zetTrigger(String wie, String t) { p.edit().putString("trigger_" + wie, t).apply(); }
    /** Voor een melding: "hallo lara" of "hallo barbara". */
    String triggers() { return "\"" + trigger(AURORA) + "\" of \"" + trigger(BARBARA) + "\""; }

    boolean thuis() { return p.getBoolean("thuis", false); }
    void zetThuis(boolean aan) { p.edit().putBoolean("thuis", aan).apply(); }

    String auto() { return p.getString("auto", ""); }
    String autoNaam() { return p.getString("auto_naam", ""); }
    void zetAuto(String adres, String naam) { p.edit().putString("auto", adres).putString("auto_naam", naam).apply(); }
    boolean inAuto() { return p.getBoolean("in_auto", false); }
    void zetInAuto(boolean aan) { p.edit().putBoolean("in_auto", aan).apply(); }

    /** Koos je nog geen aparte stem, dan blijft het de stem die je al had. */
    String stem(String wie) { return p.getString("stem_" + wie, p.getString("stem", "")); }
    void zetStem(String wie, String s) { p.edit().putString("stem_" + wie, s).apply(); }

    // Op tijd vertrekken
    boolean vertrek() { return p.getBoolean("vertrek", false); }
    void zetVertrek(boolean aan) { p.edit().putBoolean("vertrek", aan).apply(); }
    long vertrekKijk() { return p.getLong("vertrek_kijk", 0); }
    void zetVertrekKijk(long t) { p.edit().putLong("vertrek_kijk", t).apply(); }
    long vertrekOpen() { return p.getLong("vertrek_open", 0); }
    void zetVertrekOpen(long t) { p.edit().putLong("vertrek_open", t).apply(); }
    String vertrekGepland() { return p.getString("vertrek_gepland", ""); }
    void zetVertrekGepland(String s) { p.edit().putString("vertrek_gepland", s).apply(); }
    String vertrekStand() { return p.getString("vertrek_stand", ""); }
    void zetVertrekStand(String s) { p.edit().putString("vertrek_stand", s).apply(); }
    /** Vroeg de assistent de vorige keer ook om je plaatsen? Dan meten we door als ze even niet te bereiken is. */
    boolean plaatsen() { return p.getBoolean("plaatsen", false); }
    void zetPlaatsen(boolean aan) { p.edit().putBoolean("plaatsen", aan).apply(); }
    String punten() { return p.getString("punten", "[]"); }
    void zetPunten(String s) { p.edit().putString("punten", s).commit(); }
    /** Waar als deze waarschuwing nog niet getoond is; onthoudt ze meteen. */
    boolean nieuweVertrekMelding(String id) {
        List<String> gezien = new ArrayList<>(List.of(p.getString("vertrek_gezien", "").split(" ")));
        if (gezien.contains(id)) return false;
        gezien.add(id);
        p.edit().putString("vertrek_gezien", String.join(" ", gezien.subList(Math.max(0, gezien.size() - 20), gezien.size()))).apply();
        return true;
    }

    // Herinneringen en andere meldingen van de assistent. Niet op de vaste luisteraar thuis, tenzij je dat zelf kiest.
    boolean meldingen() { return p.getBoolean("meldingen", !thuis()); }
    void zetMeldingen(boolean aan) { p.edit().putBoolean("meldingen", aan).apply(); }
    String meldingenKlaar() { return p.getString("meldingen_klaar", "[]"); }
    void zetMeldingenKlaar(String s) { p.edit().putString("meldingen_klaar", s).apply(); }
    boolean meldingenBegonnen() { return p.getBoolean("meldingen_begonnen", false); }
    void zetMeldingenBegonnen() { p.edit().putBoolean("meldingen_begonnen", true).apply(); }
    boolean isGetoond(String id) { return List.of(p.getString("meldingen_getoond", "").split("\n")).contains(id); }
    /** Waar als deze melding nog niet getoond is; onthoudt ze meteen. */
    boolean nieuweMelding(String id) {
        if (isGetoond(id)) return false;
        List<String> al = new ArrayList<>(List.of(p.getString("meldingen_getoond", "").split("\n")));
        al.add(id);
        p.edit().putString("meldingen_getoond", String.join("\n", al.subList(Math.max(0, al.size() - 200), al.size()))).commit();
        return true;
    }
    boolean meldingenGevraagd() { return p.getBoolean("meldingen_gevraagd", false); }
    void zetMeldingenGevraagd() { p.edit().putBoolean("meldingen_gevraagd", true).apply(); }

    // Afspraken in de agenda van dit toestel
    boolean agenda() { return p.getBoolean("agenda", false); }
    void zetAgenda(boolean aan) { p.edit().putBoolean("agenda", aan).apply(); }
    String agendasGemeld() { return p.getString("agendas_gemeld", "[]"); }
    void zetAgendasGemeld(String s) { p.edit().putString("agendas_gemeld", s).apply(); }
    /** Het nummer van dit toestel bij de assistent, willekeurig gekozen. */
    synchronized String toestel() {
        String t = p.getString("toestel", "");
        if (t.isEmpty()) p.edit().putString("toestel", t = java.util.UUID.randomUUID().toString()).commit();
        return t;
    }
    /** Welke afspraak van de assistent welk nummer kreeg in de agenda van Android. */
    String gemaakt(String id) { return p.getString("gemaakt_" + id, ""); }
    void zetGemaakt(String id, String nummer) { p.edit().putString("gemaakt_" + id, nummer).commit(); }

    // Klanten opbellen en timers
    boolean contacten() { return p.getBoolean("contacten", false); }
    void zetContacten(boolean aan) { p.edit().putBoolean("contacten", aan).apply(); }
    String timers() { return p.getString("timers", "[]"); }
    void zetTimers(String s) { p.edit().putString("timers", s).commit(); }

    // WhatsApp en sms voorlezen
    boolean berichten() { return p.getBoolean("berichten", false); }
    void zetBerichten(boolean aan) { p.edit().putBoolean("berichten", aan).apply(); }

    // Documentmappen op dit toestel (via Androids mappenkiezer)
    String documentMappen() { return p.getString("doc_mappen", "[]"); }
    void zetDocumentMappen(String s) { p.edit().putString("doc_mappen", s).apply(); }
    String documentenGemeld() { return p.getString("doc_gemeld", ""); }
    void zetDocumentenGemeld(String s) { p.edit().putString("doc_gemeld", s).apply(); }
    long documentOpen() { return p.getLong("doc_open", 0); }
    void zetDocumentOpen(long t) { p.edit().putLong("doc_open", t).apply(); }

    // Haar tonen als je haar roept en de app niet openstaat. Vraagt "Weergeven over andere apps".
    boolean hologram() { return p.getBoolean("hologram", true); }
    void zetHologram(boolean aan) { p.edit().putBoolean("hologram", aan).apply(); }
    boolean hologramDonker() { return p.getBoolean("hologram_donker", true); }
    void zetHologramDonker(boolean aan) { p.edit().putBoolean("hologram_donker", aan).apply(); }
    boolean hologramGevraagd() { return p.getBoolean("hologram_gevraagd", false); }
    void zetHologramGevraagd() { p.edit().putBoolean("hologram_gevraagd", true).apply(); }
    /** De tekenstijl van Home. Een stijl die de app niet kent, wordt Tekenfilm. */
    String gezicht() { String s = p.getString("gezicht", ""); return java.util.Arrays.asList("aquarel", "strip", "kat").contains(s) ? s : "tekenfilm"; }
    void zetGezicht(String s) { p.edit().putString("gezicht", s).apply(); }

    boolean zelfBijwerken() { return p.getBoolean("bijwerken", true); }
    void zetZelfBijwerken(boolean aan) { p.edit().putBoolean("bijwerken", aan).apply(); }
    String updateStand() { return p.getString("update_stand", ""); }
    void zetUpdateStand(String s) { p.edit().putString("update_stand", s).apply(); }

    // Voor de veilige stand: hoe vaak deze versie na elkaar vroegtijdig stopte.
    int valpartijen() { return p.getInt("val_code", 0) == BuildConfig.VERSION_CODE ? p.getInt("val", 0) : 0; }
    void zetValpartijen(int n) { p.edit().putInt("val_code", BuildConfig.VERSION_CODE).putInt("val", n).commit(); }
    String laatsteFout() { return p.getString("fout", ""); }
    void zetLaatsteFout(String f) { p.edit().putString("fout", f).commit(); }
}
