package be.assistent.app;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;

/** Neemt een zin op en stopt vanzelf als het stil wordt. */
final class Opname {
    interface Bron { short[] volgende() throws InterruptedException; }

    static final double STILTE = 1800, STILTE_VERSLAG = 3500, MAX = 58_000, MIN_STEM = 200;
    private Opname() {}

    /** Geeft null als er niets gezegd is. 'begin' is geluid van net ervoor, bijvoorbeeld bij onderbreken. */
    static List<short[]> neem(Bron bron, Stem stem, List<short[]> begin, double geenStem, double stilte,
                              BooleanSupplier door, BooleanSupplier klaar, DoubleConsumer niveau) throws InterruptedException {
        List<short[]> stukken = new ArrayList<>();
        stem.opnieuw();
        if (begin != null) for (short[] s : begin) { stukken.add(s); stem.hoor(Stem.niveau(s, s.length), ms(s)); }
        boolean sprak = begin != null;
        while (true) {
            if (!door.getAsBoolean()) return null;
            short[] s = bron.volgende();
            if (s == null) return sprak ? stukken : null;
            double luid = Stem.niveau(s, s.length);
            stukken.add(s);
            stem.hoor(luid, ms(s));
            if (niveau != null) niveau.accept(Math.min(1, luid * 9));
            if (stem.stemMs() >= MIN_STEM) sprak = true;
            if (klaar.getAsBoolean()) return sprak ? stukken : null;
            if (!sprak) {
                if (stem.tijdMs() > geenStem) return null;
                // Lange stilte vooraf niet meesturen: een halve seconde volstaat.
                if (stem.stemMs() == 0) while (stukken.size() > 16) stukken.remove(0);
            } else if (stem.stilMs() > stilte || stukken.size() * ms(s) > MAX) return stukken;
        }
    }

    static double ms(short[] s) { return s.length * 1000.0 / Wav.HZ; }
}
