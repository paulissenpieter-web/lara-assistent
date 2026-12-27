package be.assistent.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tekst klaarmaken om voor te lezen, en korte bevelen herkennen. */
final class Tekst {
    private Tekst() {}

    private static final Pattern UUR = Pattern.compile("\\b(\\d{1,2}):(\\d\\d)\\b");

    static String spreekbaar(String t) {
        t = t.replaceAll("(\\d{1,2}:\\d\\d)\\s*[-–]\\s*(\\d{1,2}:\\d\\d)", "$1 tot $2");
        Matcher m = UUR.matcher(t);
        StringBuffer uit = new StringBuffer();  // StringBuilder kan hier pas vanaf Android 14
        while (m.find()) {
            int minuten = Integer.parseInt(m.group(2));
            m.appendReplacement(uit, Integer.parseInt(m.group(1)) + " uur" + (minuten > 0 ? " " + minuten : ""));
        }
        m.appendTail(uit);
        return uit.toString().replaceAll("https?://\\S+", "een link").replaceAll("(?m)^\\s*[-•*]\\s+", "")
                .replaceAll("[*_#`>|]", "").replace("⚠", "Let op:").replaceAll("(\\d) ?x (?=\\S)", "$1 ")
                .replaceAll("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{23E9}-\\x{23FA}\\x{FE0F}\\x{200D}]", "").trim();
    }

    /** Per zin, want een korte zin is sneller te onderbreken. Android weigert ook heel lange stukken. */
    static List<String> zinnen(String tekst) {
        List<String> uit = new ArrayList<>();
        for (String z : spreekbaar(tekst).split("\\n+|(?<=[.!?])\\s+")) {
            String rest = z.trim();
            while (rest.length() > 400) {
                int knip = rest.lastIndexOf(' ', 400);
                if (knip < 1) knip = 400;
                uit.add(rest.substring(0, knip));
                rest = rest.substring(knip).trim();
            }
            if (rest.matches("(?s).*[\\p{L}\\p{N}].*")) uit.add(rest);
        }
        return uit;
    }

    private static String kaal(String t) {
        return t.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N} ]", " ").replaceAll("\\s+", " ").trim();
    }

    /** Alleen als de hele zin een afscheid is; "stop de oven om 5 uur" is dat niet. */
    static boolean isAfscheid(String t, String... namen) {
        StringBuilder wie = new StringBuilder("lara( croft)?");
        for (String n : namen) if (!kaal(n).isEmpty()) wie.append("|").append(Pattern.quote(kaal(n)));
        return kaal(t).matches("(ok[eé]? )?(ophangen|hang( maar)? op|je mag ophangen|be[eë]indig( het)? gesprek|stop( maar)? met luisteren"
                + "|dat was het|dat is alles|tot straks|tot later|dag|daag|doei|slaapwel)( bedankt| dank je| (" + wie + "))*");
    }

    /** "Stop" terwijl ze praat: ze zwijgt en luistert. Het gesprek blijft open. */
    static boolean isStop(String t) {
        return kaal(t).matches("(ok[eé]? |ja |nee )?(stop|zwijg|wacht)( (stop|maar|even|eens|nu|lara|aurora|barbara))*");
    }

    /** Zegt ze dit woord zelf in haar antwoord? Dan mag het haar niet onderbreken. */
    static boolean zegtZelf(String antwoord, String woord) { return (" " + kaal(antwoord) + " ").contains(" " + woord); }

    /** "2026-12-29 14:00" als tijdstip voor Android. Een hele dag telt daar in UTC. */
    static long moment(String t, boolean heledag, java.time.ZoneId zone) {
        return java.time.LocalDateTime.parse(t.replace(' ', 'T')).atZone(heledag ? java.time.ZoneOffset.UTC : zone).toInstant().toEpochMilli();
    }

    /** De duur van een afspraak zoals agenda's ze schrijven. */
    static String duurVan(long begin, long einde, boolean heledag) {
        long s = (einde - begin) / 1000;
        return heledag ? "P" + Math.max(1, s / 86_400) + "D" : "P" + s + "S";
    }

    /** De overgeslagen keren van een reeks, met deze erbij. */
    static String metUitzondering(String al, long moment) {
        String nieuw = java.time.Instant.ofEpochMilli(moment).atOffset(java.time.ZoneOffset.UTC).format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"));
        return al.isEmpty() ? nieuw : al.contains(nieuw) ? al : al + "," + nieuw;
    }

    /** Dezelfde herhaling, maar gestopt vlak voor dit moment. */
    static String regelTot(String regel, long vanaf, boolean heledag) {
        java.time.OffsetDateTime laatste = java.time.Instant.ofEpochMilli(vanaf).minusSeconds(1).atOffset(java.time.ZoneOffset.UTC);
        return regel.replaceAll("(?i);?(UNTIL|COUNT)=[^;]*", "").replaceAll("^;", "")
                + ";UNTIL=" + laatste.format(java.time.format.DateTimeFormatter.ofPattern(heledag ? "yyyyMMdd" : "yyyyMMdd'T'HHmmss'Z'"));
    }

    /** De assistent kent namen zonder dubbele spaties en tot 200 tekens, en noemt een lege naam "Zonder titel". */
    static boolean zelfdeNaam(String inAgenda, String gekend) {
        String a = (inAgenda == null ? "" : inAgenda).replaceAll("\\s+", " ").trim(), b = gekend.replaceAll("\\s+", " ").trim();
        if (a.isEmpty()) a = "Zonder titel";
        return a.equals(b) || b.length() >= 190 && a.startsWith(b);
    }

    /** Hoort dit nummer uit de agendalink bij deze afspraak? Google zet er "@google.com" achter en bij één keer uit een reeks de datum. */
    static boolean zelfdeUid(String uid, String sync, String uid2445) {
        if (uid.isEmpty()) return false;
        return uid.equals(uid2445) || !sync.isEmpty() && uid.split("@")[0].equals(sync.split("_")[0]);
    }

    /** Het triggerwoord zoals de herkenner het verwacht: kleine letters zonder leestekens. */
    static String trigger(String t) { return kaal(t == null ? "" : t); }

    /** Zoals zonderTrigger, als we zeker zijn dat het triggerwoord vooraan zit: dan mag het ook fout opgeschreven zijn ("Hallo Laura"). */
    static String naTrigger(String tekst, String trigger) {
        String zonder = zonderTrigger(tekst, trigger);
        if (!zonder.equals(tekst.trim())) return zonder;
        String[] woorden = zonder.split("\\s+");
        int beste = (int) begint(woorden, trigger)[1];
        return beste < 0 ? zonder : String.join(" ", java.util.Arrays.copyOfRange(woorden, beste, woorden.length));
    }

    /** De luisteraar hoorde Barbara, maar opgeschreven lijkt het meer op Lara (privé): dan houden we het privé. Omgekeerd niet. */
    static boolean tochPrive(String tekst, String prive, String barbara) {
        String[] woorden = tekst.trim().split("\\s+");
        double[] a = begint(woorden, prive);
        return a[1] > 0 && a[0] < begint(woorden, barbara)[0];
    }

    /** Hoe ver het begin van de zin van het triggerwoord ligt, en hoeveel woorden dat begin telt (-1: het lijkt er niet op). */
    private static double[] begint(String[] woorden, String trigger) {
        int n = trigger.split(" ").length, beste = -1;
        double laagst = .34;
        for (int k = Math.max(1, n - 1); k <= Math.min(n + 1, woorden.length); k++) {
            String begin = kaal(String.join(" ", java.util.Arrays.copyOf(woorden, k)));
            double ver = afstand(begin, trigger) / (double) trigger.length();
            if (ver < laagst) { laagst = ver; beste = k; }
        }
        return new double[]{laagst, beste};
    }

    /** Te gelijkaardig om uit elkaar te houden. "hallo lara" en "hallo barbara" verschillen net genoeg. */
    static boolean lijktOp(String a, String b) { return afstand(a, b) < 4; }

    private static int afstand(String a, String b) {
        int[] rij = new int[b.length() + 1];
        for (int j = 0; j < rij.length; j++) rij[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int schuin = rij[0];
            rij[0] = i;
            for (int j = 1; j < rij.length; j++) {
                int hier = Math.min(Math.min(rij[j], rij[j - 1]) + 1, schuin + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                schuin = rij[j];
                rij[j] = hier;
            }
        }
        return rij[b.length()];
    }

    /** Haalt een triggerwoord vooraan de zin weg. */
    static String zonderTrigger(String tekst, String trigger) {
        String[] woorden = tekst.trim().split("\\s+");
        int n = trigger.split(" ").length;
        if (trigger.isEmpty() || woorden.length < n) return tekst.trim();
        StringBuilder begin = new StringBuilder();
        for (int i = 0; i < n; i++) begin.append(i > 0 ? " " : "").append(woorden[i]);
        if (!kaal(begin.toString()).equals(trigger)) return tekst.trim();
        return String.join(" ", java.util.Arrays.copyOfRange(woorden, n, woorden.length)).trim();
    }

    /** 90 wordt "1 minuut en 30 seconden". */
    static String duur(int s) {
        int[] n = {s / 3600, s % 3600 / 60, s % 60};
        String[] een = {"uur", "minuut", "seconde"}, meer = {"uur", "minuten", "seconden"};
        StringBuilder uit = new StringBuilder();
        for (int i = 0; i < 3; i++) if (n[i] > 0) uit.append(uit.length() > 0 ? " en " : "").append(n[i]).append(" ").append(n[i] == 1 ? een[i] : meer[i]);
        return uit.toString();
    }
}
