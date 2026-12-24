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

    /** Stuurt een zin al door terwijl we nog even afwachten of er meer komt. */
    interface Vroeg {
        double na();                     // na hoeveel stilte, in milliseconden
        void stuur(List<short[]> tot);
        void verder();                   // er wordt toch verder gesproken
        boolean af();                    // de zin is zeker af: niet langer wachten
    }

    static List<short[]> neem(Bron bron, Stem stem, List<short[]> begin, double geenStem, double stilte,
                              BooleanSupplier door, BooleanSupplier klaar, DoubleConsumer niveau) throws InterruptedException {
        return neem(bron, stem, begin, geenStem, stilte, door, klaar, niveau, null);
    }

    /** Geeft null als er niets gezegd is. 'begin' is geluid van net ervoor, bijvoorbeeld bij onderbreken. */
    static List<short[]> neem(Bron bron, Stem stem, List<short[]> begin, double geenStem, double stilte,
                              BooleanSupplier door, BooleanSupplier klaar, DoubleConsumer niveau, Vroeg vroeg) throws InterruptedException {
        List<short[]> stukken = new ArrayList<>();
        stem.opnieuw();
        if (begin != null) for (short[] s : begin) { stukken.add(s); stem.hoor(Stem.niveau(s, s.length), ms(s)); }
        boolean sprak = begin != null, gestuurd = false;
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
                // Begin je net op dat moment te praten, dan krijg je nog een seconde.
                if (stem.tijdMs() > geenStem && (stem.reeksMs() == 0 || stem.tijdMs() > geenStem + 1000)) return null;
                // Lange stilte vooraf niet meesturen: een halve seconde volstaat.
                if (stem.stemMs() == 0) while (stukken.size() > 16) stukken.remove(0);
                continue;
            }
            if (vroeg != null) {
                if (!gestuurd && stem.stilMs() > vroeg.na()) { gestuurd = true; vroeg.stuur(new ArrayList<>(stukken)); }
                else if (gestuurd && stem.stilMs() == 0) { gestuurd = false; vroeg.verder(); }
                else if (gestuurd && vroeg.af()) return stukken;
            }
            if (stem.stilMs() > stilte || stukken.size() * ms(s) > MAX) return stukken;
        }
    }

    static double ms(short[] s) { return s.length * 1000.0 / Wav.HZ; }
}
