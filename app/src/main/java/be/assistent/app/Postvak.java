package be.assistent.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** De berichten van de laatste dag, alleen in het werkgeheugen. Er wordt niets van bewaard of doorgestuurd. */
final class Postvak {
    static final class Bericht {
        final String via, groep, van;
        final long tijd;
        String tekst;
        boolean gelezen;
        Bericht(String via, String groep, String van, String tekst, long tijd) { this.via = via; this.groep = groep; this.van = van; this.tekst = tekst; this.tijd = tijd; }
        boolean zelfde(Bericht b) { return tijd == b.tijd && via.equals(b.via) && groep.equals(b.groep) && van.equals(b.van); }
    }
    static final class Uitslag {
        final String tekst;
        final int aantal;
        Uitslag(String tekst, int aantal) { this.tekst = tekst; this.aantal = aantal; }
    }
    interface Uur { String van(long tijd); }

    static final String WHATSAPP = "WhatsApp", SMS = "sms";
    static final long HOUD = 24 * 3600_000L;
    static final int PER_KEER = 8, MAX = 200, MAX_TEKST = 600;
    private final List<Bericht> alle = new ArrayList<>();

    /** Een melding wordt telkens opnieuw getoond met de vorige berichten erbij: die tellen niet dubbel. Een gewijzigd of verwijderd bericht wordt bijgewerkt. */
    synchronized void bij(Bericht b) {
        if (b.tekst.isEmpty() || b.van.isEmpty()) return;
        for (Bericht o : alle) if (o.zelfde(b)) { o.tekst = b.tekst; return; }
        alle.add(b);
        alle.sort(Comparator.comparingLong(x -> x.tijd));
        while (alle.size() > MAX) alle.remove(0);
    }

    /** Je las ze al op je telefoon zelf. */
    synchronized void gezien(String via, String groep, String van) {
        for (Bericht b : alle) if (b.via.equals(via) && b.groep.equals(groep) && (!groep.isEmpty() || b.van.equals(van))) b.gelezen = true;
    }

    synchronized void leeg() { alle.clear(); }

    /** Alleen de nieuwe, of bij een naam alles van die persoon of groep van de laatste dag. */
    synchronized Uitslag lees(String via, String naam, long nu, Uur uur) {
        alle.removeIf(b -> b.tijd < nu - HOUD);
        List<Bericht> kies = new ArrayList<>();
        for (Bericht b : alle) if ((via.isEmpty() || b.via.equals(via)) && (naam.isEmpty() || past(naam, b))) kies.add(b);
        String soort = via.equals(WHATSAPP) ? "WhatsApp-berichten" : via.equals(SMS) ? "sms'en" : "berichten", wie = naam.isEmpty() ? "" : " van " + naam;
        List<Bericht> nieuw = new ArrayList<>(kies);
        nieuw.removeIf(b -> b.gelezen);
        if (kies.isEmpty()) return new Uitslag("Ik vind geen " + soort + wie + " van de laatste dag.", 0);
        String kop;
        int over = 0;
        List<Bericht> lees;
        if (!nieuw.isEmpty()) {
            lees = nieuw.subList(0, Math.min(PER_KEER, nieuw.size()));
            over = nieuw.size() - lees.size();
            kop = nieuw.size() == 1 ? "Je hebt één nieuw bericht" + wie + "." : "Je hebt " + nieuw.size() + " nieuwe " + soort + wie + ".";
        } else {
            lees = naam.isEmpty() ? Collections.singletonList(kies.get(kies.size() - 1)) : kies.subList(Math.max(0, kies.size() - 3), kies.size());
            kop = "Er zijn geen nieuwe " + soort + wie + ". " + (lees.size() == 1 ? "Dit was het laatste." : "Dit waren de laatste " + lees.size() + ".");
        }
        StringBuilder s = new StringBuilder(kop);
        Bericht vorig = null;
        for (Bericht b : lees) {
            boolean verder = vorig != null && vorig.via.equals(b.via) && vorig.groep.equals(b.groep) && vorig.van.equals(b.van);
            s.append("\n");
            if (!verder) s.append(b.via.equals(SMS) ? "Sms" : b.via).append(" van ").append(b.van).append(b.groep.isEmpty() ? "" : " in de groep " + b.groep).append(", om ").append(uur.van(b.tijd)).append(": ");
            s.append(zin(b.tekst));
            b.gelezen = true;
            vorig = b;
        }
        if (over > 0) s.append("\nEr ").append(over == 1 ? "is er nog 1" : "zijn er nog " + over).append(". Zeg nog eens: lees mijn berichten voor.");
        return new Uitslag(s.toString(), lees.size());
    }

    private static boolean past(String naam, Bericht b) {
        List<String> van = Contacten.woorden(b.van), groep = Contacten.woorden(b.groep), vraag = Contacten.woorden(naam.replaceFirst("(?i)^(?:de|het|mijn)\\s+(?=\\S)", ""));
        return !vraag.isEmpty() && (vraag.stream().allMatch(v -> van.stream().anyMatch(x -> Contacten.lijkt(x, v)))
                || vraag.stream().allMatch(v -> groep.stream().anyMatch(x -> Contacten.lijkt(x, v))));
    }

    /** Zonder smileys en links, want die zijn niet voor te lezen. */
    static String zin(String t) {
        String s = t.replaceAll("https?://\\S+", " een link ").replaceAll("[\\p{So}\\p{Sk}\\p{Cs}\\p{Cn}\\x{1F000}-\\x{1FAFF}\\x{FE0F}\\x{200D}\\x{200E}\\x{200F}]+", " ").replaceAll("\\s+", " ").trim();
        if (s.isEmpty()) return "alleen een smiley.";
        if (s.length() > MAX_TEKST) s = s.substring(0, MAX_TEKST) + "… De rest lees je zelf";
        return s.matches(".*[.!?…]") ? s : s + ".";
    }
}
