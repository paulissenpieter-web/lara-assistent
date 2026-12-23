package be.assistent.app;

/** Een antwoord dat nog groeit: geeft telkens de zinnen die af zijn en nog niet voorgelezen werden. */
final class Stroom {
    private volatile String deel = "";
    private String gezegd = "";

    void groeit(String tekst) { deel = tekst; }
    String deel() { return deel; }

    /** Is er een afgeronde zin die nog niet voorgelezen is? */
    boolean heeftZin() { return einde(deel) > 0; }

    private int einde(String t) {
        if (!t.startsWith(gezegd)) return 0;
        int tot = 0;
        for (int i = gezegd.length(); i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == '\n' || (Character.isWhitespace(c) && i > 0 && ".!?".indexOf(t.charAt(i - 1)) >= 0)) tot = i + 1;
        }
        return tot == 0 || t.substring(gezegd.length(), tot).isBlank() ? 0 : tot;
    }

    /** De nieuwe, afgeronde zinnen. Leeg als er nog niets te zeggen valt. */
    String nieuw() {
        String t = deel;
        int tot = einde(t);
        if (tot == 0) return "";
        String uit = t.substring(gezegd.length(), tot);
        gezegd = t.substring(0, tot);
        return uit;
    }

    /** Wat er van het volledige antwoord nog rest. Null als dat antwoord anders begint dan wat al gezegd is. */
    String rest(String volledig) {
        String al = gezegd.strip();
        return volledig.strip().startsWith(al) ? volledig.strip().substring(al.length()) : null;
    }
}
