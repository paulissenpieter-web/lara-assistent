package be.assistent.app;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Het scherm tijdens het bellen. Het gesprek zelf loopt in GesprekDienst en gaat door als dit scherm weg is. */
public class BelActivity extends Activity {
    private final Handler klok = new Handler(Looper.getMainLooper());
    private TextView naam, stand, ik, zij;
    private Keuzes keuzes;
    private String met;
    private boolean begonnen;
    private long gestart;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout k = Scherm.kolom(this);
        k.setGravity(Gravity.CENTER_HORIZONTAL);
        ScrollView rol = new ScrollView(this);
        rol.setFillViewport(true);
        rol.addView(k);
        Scherm.binnenRanden(rol);
        setContentView(rol);
        keuzes = new Keuzes(this);
        kiesWie(getIntent());
        naam = Scherm.tekst(k, keuzes.naam(met), 32);
        naam.setGravity(Gravity.CENTER);
        stand = Scherm.tekst(k, "Verbinden…", 18);
        stand.setGravity(Gravity.CENTER);
        ik = Scherm.tekst(k, "", 16);
        ik.setAlpha(.7f);
        zij = Scherm.tekst(k, "", 20);
        Button op = Scherm.knop(k, "Ophangen", () -> { GesprekDienst.hangOp(); finish(); });
        op.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFB3261E));
        op.setTextColor(0xFFFFFFFF);
        ((LinearLayout.LayoutParams) op.getLayoutParams()).topMargin = Scherm.dp(op, 32);
        op.setMinHeight(Scherm.dp(op, 72));
        begonnen = b != null && b.getBoolean("begonnen");
    }

    private void kiesWie(android.content.Intent i) {
        String w = i == null ? null : i.getStringExtra("wie");
        met = Keuzes.kent(w) ? w : keuzes.belWie();
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putBoolean("begonnen", begonnen); }

    @Override protected void onResume() {
        super.onResume();
        if (!begonnen) {
            begonnen = true;
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin();
            else requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        klok.post(ververs);
    }

    @Override protected void onNewIntent(android.content.Intent i) { super.onNewIntent(i); if (!GesprekDienst.isAanHetBellen()) { kiesWie(i); begonnen = false; } }

    private void begin() {
        gestart = System.currentTimeMillis();
        if (!GesprekDienst.isAanHetBellen()) GesprekDienst.start(this, GesprekDienst.BEL, met);
    }

    @Override public void onRequestPermissionsResult(int nr, String[] w, int[] u) {
        super.onRequestPermissionsResult(nr, w, u);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin();
        else stand.setText("Zonder microfoon kan ik niet bellen. Zet ze aan bij de rechten van de app.");
    }

    private final Runnable ververs = new Runnable() {
        @Override public void run() {
            if (GesprekDienst.isAanHetBellen()) {
                naam.setText(keuzes.naam(GesprekDienst.wie));
                stand.setText(GesprekDienst.toestand);
                ik.setText(GesprekDienst.gezegd);
                zij.setText(GesprekDienst.antwoord);
            } else if (gestart > 0 && System.currentTimeMillis() - gestart > 4000) { finish(); return; }
            klok.postDelayed(this, 250);
        }
    };

    @Override protected void onPause() { super.onPause(); klok.removeCallbacks(ververs); }
}
