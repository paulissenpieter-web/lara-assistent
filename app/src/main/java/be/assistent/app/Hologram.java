package be.assistent.app;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Display;
import android.view.Gravity;
import android.view.WindowManager;

/**
 * Toont haar terwijl je met haar praat, behalve op Home, want daar staat ze al: als venster boven wat er openstaat,
 * of met HologramActivity als het scherm uit of vergrendeld is. Vraagt "Weergeven over andere apps".
 */
final class Hologram {
    private static final Handler HOOFD = new Handler(Looper.getMainLooper());
    private static final int UITDOVEN = 400;

    // Alleen op de hoofddraad.
    private static boolean gesprek;
    private static HoloBeeld beeld;          // het beeld dat nu te zien is, in het venster of in het scherm
    private static HologramActivity scherm;
    private static WindowManager venster;
    private static String fase = "luister";
    private static Context app;
    private static volatile boolean inBeeld;

    /** De pagina staat op Home. Een oudere pagina meldt dat niet: dan komt er in de app geen venster bij. */
    static volatile boolean paginaOpHome = true;

    private Hologram() {}

    /** Kan het nu op dit toestel? */
    static boolean mag(Context c) { return Settings.canDrawOverlays(c); }

    /** Je riep haar. */
    static void begin(Context c) {
        Context a = c.getApplicationContext();
        HOOFD.post(() -> { app = a; gesprek = true; fase = "luister"; werkBij(); });
    }

    private static boolean opHome() { return App.zichtbaar() && paginaOpHome && GesprekDienst.meekijker != null; }

    /** Zie je haar nu? Zolang dat zo is, blijft ze luisteren. */
    static boolean teZien() { return inBeeld || opHome(); }

    /** Je opende of verliet de app of Home tijdens een gesprek: ze verhuist mee. */
    static void kijkNa() { HOOFD.post(Hologram::werkBij); }

    private static void werkBij() {
        if (!gesprek) return;
        if (opHome()) { if (beeld != null || scherm != null) verberg(); return; }
        if (beeld != null || scherm != null) return;
        Keuzes k = new Keuzes(app);
        if (!mag(app) || App.veiligeStand(app)) return;
        boolean donker = !app.getSystemService(PowerManager.class).isInteractive() || app.getSystemService(KeyguardManager.class).isKeyguardLocked();
        try {
            if (donker) {
                // Boven het vergrendelscherm mag geen los venster staan, een eigen scherm wel.
                if (k.hologramDonker()) app.startActivity(new Intent(app, HologramActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            } else if (k.hologram()) maakVenster(app, k);
        } catch (RuntimeException e) { verberg(); }  // het gesprek zelf gaat gewoon door
    }

    /** Je klikte haar weg: ze stopt met luisteren en wacht weer op het triggerwoord. */
    static void klikWeg() { GesprekDienst.klikWeg(); gesprek = false; verberg(); }

    private static void maakVenster(Context app, Keuzes k) {
        Display d = app.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        Context c = app.createDisplayContext(d).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
        WindowManager w = c.getSystemService(WindowManager.class);
        Rect r = w.getCurrentWindowMetrics().getBounds();
        float dp = c.getResources().getDisplayMetrics().density;
        int hoog = (int) Math.min(r.height() * .55f, 420 * dp), breed = (int) Math.min(r.width(), Math.min(hoog * .95f, 380 * dp));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(breed, hoog, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        p.setTitle("Hologram");
        HoloBeeld b = new HoloBeeld(c, k.gezicht(), k.hologramBeeld(), k.naam(GesprekDienst.wie), Hologram::klikWeg, Hologram::verberg);
        w.addView(b, p);
        venster = w;
        neem(b);
    }

    private static void neem(HoloBeeld b) { beeld = b; inBeeld = true; b.fase(fase); }

    /** Het scherm staat klaar. Geeft false als het gesprek intussen al voorbij is. */
    static boolean toon(HologramActivity a, HoloBeeld b) {
        if (!gesprek || beeld != null) return false;
        scherm = a;
        neem(b);
        return true;
    }
    static void schermWeg(HologramActivity a) { if (scherm == a) { scherm = null; beeld = null; inBeeld = false; } }

    static void fase(String f) { HOOFD.post(() -> { fase = f; if (beeld != null) beeld.fase(f); }); }

    /** Voor de lippen. */
    static final Spreker.Volger VOLGER = new Spreker.Volger() {
        @Override public void zin(String t) { HOOFD.post(() -> { if (beeld != null) beeld.zin(t); }); }
        @Override public void woord(int plaats) { HOOFD.post(() -> { if (beeld != null) beeld.woord(plaats); }); }
        @Override public void stil() { HOOFD.post(() -> { if (beeld != null) beeld.stil(); }); }
    };

    /** Het gesprek is voorbij. */
    static void einde() { HOOFD.post(() -> { gesprek = false; verberg(); }); }

    /** Uit beeld. Een lopend gesprek gaat verder zonder haar. */
    static void verberg() {
        HoloBeeld b = beeld;
        WindowManager w = venster;
        HologramActivity a = scherm;
        beeld = null; venster = null; scherm = null; inBeeld = false;
        if (b != null) b.verdwijn();
        HOOFD.postDelayed(() -> {
            if (a != null) a.finish();
            else if (b != null && w != null) { w.removeViewImmediate(b); b.sluit(); }
        }, b == null ? 0 : UITDOVEN);
    }
}
