package be.assistent.app;

/**
 * Hoort of er iemand spreekt, op het geluidsniveau. Volgt de ruis in de kamer of auto:
 * snel naar beneden, traag naar boven. Zelfde aanpak als de webpagina.
 */
final class Stem {
    private final double vloer, factor;
    private double ruis = .01;
    private double stemMs, stilMs, reeksMs, gatMs, tijdMs;

    Stem() { this(.006, 2.5); }
    /** Lagere waarden horen ook iemand verder in de kamer, maar gaan vaker af op lawaai. */
    Stem(double vloer, double factor) { this.vloer = vloer; this.factor = factor; }

    static double niveau(short[] d, int n) {
        double som = 0;
        for (int i = 0; i < n; i++) som += (double) d[i] * d[i];
        return n == 0 ? 0 : Math.sqrt(som / n) / 32768;
    }

    /** Neemt een stukje geluid op in de telling. Geeft waar als dit stukje stem lijkt. */
    boolean hoor(double luid, double ms) {
        tijdMs += ms;
        boolean stem = luid > Math.max(vloer, ruis * factor);
        ruis = luid < ruis ? ruis * .8 + luid * .2 : Math.min(ruis * Math.pow(1.01, ms / 64), .08);
        if (stem) { stemMs += ms; stilMs = 0; reeksMs += ms; gatMs = 0; }
        else { stilMs += ms; gatMs += ms; if (gatMs > 200) reeksMs = 0; }
        return stem;
    }

    double stemMs() { return stemMs; }
    double stilMs() { return stilMs; }
    double reeksMs() { return reeksMs; }  // hoelang er nu zonder grote pauze gesproken wordt
    double tijdMs() { return tijdMs; }
    double ruis() { return ruis; }

    /** Hoeveel milliseconden stem er zit in de laatste 'laatste' milliseconden van deze stukken. */
    double stemIn(java.util.List<short[]> stukken, double laatste) {
        double som = 0, terug = 0;
        for (int i = stukken.size() - 1; i >= 0 && terug < laatste; i--) {
            short[] s = stukken.get(i);
            double ms = Opname.ms(s);
            terug += ms;
            if (niveau(s, s.length) > Math.max(vloer, ruis * factor)) som += ms;
        }
        return som;
    }

    /** Nieuwe opname; wat over de ruis geleerd is, blijft. */
    void opnieuw() { stemMs = stilMs = reeksMs = gatMs = tijdMs = 0; }
}
