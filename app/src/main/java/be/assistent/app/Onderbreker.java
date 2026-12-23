package be.assistent.app;

/**
 * Merkt dat iemand door de assistent heen praat. De microfoon hoort ook wat er na de echo-onderdrukking
 * overblijft van de eigen stem; dat niveau wordt eerst gemeten en telt niet als onderbreken.
 */
final class Onderbreker {
    static final double LEER_MS = 500, NODIG_MS = 320;
    private final double ruis;
    private double tijd, echo, sterk;

    Onderbreker(double ruis) { this.ruis = ruis; }

    boolean hoor(double luid, double ms) {
        tijd += ms;
        if (tijd <= LEER_MS) { echo = Math.max(echo, luid); return false; }
        double drempel = Math.max(.012, Math.max(ruis * 3, Math.min(echo, .1) * 2));
        if (luid > drempel) sterk += ms;
        else {
            sterk = Math.max(0, sterk - ms * .7);
            echo = Math.max(luid, echo * .995);
        }
        return sterk >= NODIG_MS;
    }
}
