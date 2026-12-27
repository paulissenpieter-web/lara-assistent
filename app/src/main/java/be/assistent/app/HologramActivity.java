package be.assistent.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.FrameLayout;

/** Laat het scherm oplichten en toont haar boven het vergrendelscherm. Er staat nooit een antwoord of afspraak op. */
public class HologramActivity extends Activity {
    private HoloBeeld beeld;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Keuzes k = new Keuzes(this);
        beeld = new HoloBeeld(this, k.gezicht(), k.hologramBeeld(), k.naam(GesprekDienst.wie), Hologram::klikWeg, Hologram::verberg);
        if (!Hologram.toon(this, beeld)) { finish(); return; }
        FrameLayout l = new FrameLayout(this);
        Scherm.binnenRanden(l);
        l.addView(beeld);
        setContentView(l);
    }

    // Bij een scherm dat net aangaat, stopt en start Android dit scherm soms even. Daarom sluit het hier niet.
    @Override protected void onStart() { super.onStart(); if (beeld != null) beeld.loop(true); }
    @Override protected void onStop() { super.onStop(); if (beeld != null) beeld.loop(false); }
    @Override protected void onDestroy() {
        Hologram.schermWeg(this);
        if (beeld != null) beeld.sluit();
        super.onDestroy();
    }
}
