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
    static boolean isAfscheid(String t) {
        return kaal(t).matches("(ok[eé]? )?(ophangen|hang( maar)? op|je mag ophangen|be[eë]indig( het)? gesprek|stop( maar)?( met luisteren)?"
                + "|dat was het|dat is alles|tot straks|tot later|dag|daag|doei|slaapwel)( bedankt| dank je| lara( croft)?)*");
    }

    /** Het triggerwoord zoals de herkenner het verwacht: kleine letters zonder leestekens. */
    static String trigger(String t) { return kaal(t == null ? "" : t); }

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
}
