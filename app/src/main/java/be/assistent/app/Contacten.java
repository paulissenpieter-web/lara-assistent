package be.assistent.app;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Zoekt een telefoonnummer in de contacten van deze telefoon. De lijst verlaat de telefoon niet. */
final class Contacten {
    static final class Mens {
        final String naam, nummer;
        Mens(String naam, String nummer) { this.naam = naam; this.nummer = nummer; }
    }
    static final class Keuze {
        final String tekst, nummer;
        Keuze(String tekst, String nummer) { this.tekst = tekst; this.nummer = nummer; }
    }
    private static final Set<String> STIL = Set.of("de", "het", "van", "den", "der", "en", "mevrouw", "mevr", "meneer", "mijnheer", "dhr", "klant", "familie", "fam", "mijn");
    private Contacten() {}

    static boolean mag(Context c) { return c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED; }
    static boolean aan(Context c) { return new Keuzes(c).contacten() && mag(c); }

    static boolean isNummer(String n) { return n.matches("\\+?[0-9]{3,15}"); }

    /** Iedereen met een nummer: eerst het gekozen standaardnummer, dan een gsm-nummer, dan wat er staat. */
    static List<Mens> lijst(Context c) {
        Map<Long, Mens> uit = new LinkedHashMap<>();
        String[] velden = {Phone.CONTACT_ID, Phone.DISPLAY_NAME_PRIMARY, Phone.NUMBER};
        try (Cursor r = c.getContentResolver().query(Phone.CONTENT_URI, velden, null, null,
                Phone.IS_SUPER_PRIMARY + " DESC, " + Phone.TYPE + " = " + Phone.TYPE_MOBILE + " DESC, " + Phone._ID)) {
            while (r != null && r.moveToNext()) {
                String naam = r.getString(1), nummer = r.getString(2) == null ? "" : r.getString(2).replaceAll("[^0-9+]", "");
                if (naam != null && isNummer(nummer)) uit.putIfAbsent(r.getLong(0), new Mens(naam, nummer));
            }
        }
        return new ArrayList<>(uit.values());
    }

    static List<String> woorden(String s) {
        List<String> alle = new ArrayList<>(), kern = new ArrayList<>();
        for (String w : Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (w.isEmpty()) continue;
            alle.add(w);
            if (!STIL.contains(w)) kern.add(w);
        }
        return kern.isEmpty() ? alle : kern;
    }

    /** Eén letter verschil mag bij langere namen: "Jansens" is ook "Janssens". */
    static boolean lijkt(String a, String b) {
        if (a.equals(b)) return true;
        if (Math.min(a.length(), b.length()) < 5 || Math.abs(a.length() - b.length()) > 1) return false;
        int i = 0, x = a.length(), y = b.length();
        while (i < Math.min(x, y) && a.charAt(i) == b.charAt(i)) i++;
        while (x > i && y > i && a.charAt(x - 1) == b.charAt(y - 1)) { x--; y--; }
        return x - i <= 1 && y - i <= 1;
    }

    /** Alleen als alle woorden kloppen en er één persoon overblijft, staat het nummer klaar. */
    static Keuze zoek(List<Mens> alle, String naam) {
        List<String> vraag = woorden(naam);
        List<Mens> goed = new ArrayList<>(), gelijk = new ArrayList<>(), half = new ArrayList<>();
        int meeste = 0;
        for (Mens m : alle) {
            List<String> w = woorden(m.naam);
            int raak = 0, precies = 0;
            for (String v : vraag) {
                if (w.stream().anyMatch(x -> lijkt(x, v))) raak++;
                if (w.contains(v)) precies++;
            }
            if (raak == 0) continue;
            if (raak == vraag.size()) goed.add(m);
            if (precies == vraag.size() && w.size() == vraag.size()) gelijk.add(m);
            if (raak > meeste) { meeste = raak; half.clear(); }
            if (raak == meeste) half.add(m);
        }
        if (gelijk.size() == 1) goed = gelijk;
        if (goed.size() == 1) return new Keuze("Ik zet het nummer van " + goed.get(0).naam + " klaar. Tik op bellen.", goed.get(0).nummer);
        if (goed.size() > 1) return new Keuze("Ik vind meer dan één " + naam + ": " + som(goed) + ". Zeg de volledige naam, bijvoorbeeld: bel " + goed.get(0).naam + ".", "");
        if (!half.isEmpty()) return new Keuze("Ik vind " + naam + " niet precies. Bedoel je " + som(half) + "? Zeg dan bijvoorbeeld: bel " + half.get(0).naam + ".", "");
        return new Keuze("Ik vind " + naam + " niet in je contacten.", "");
    }

    private static String som(List<Mens> m) {
        StringBuilder s = new StringBuilder();
        int n = Math.min(4, m.size());
        for (int i = 0; i < n; i++) s.append(i == 0 ? "" : i == n - 1 && n == m.size() ? " of " : ", ").append(m.get(i).naam);
        return s + (m.size() > n ? " en nog " + (m.size() - n) + " anderen" : "");
    }
}
