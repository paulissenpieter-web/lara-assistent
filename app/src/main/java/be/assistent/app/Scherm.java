package be.assistent.app;

import android.app.Activity;
import android.graphics.Insets;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Kleine hulpjes om schermen te bouwen. */
final class Scherm {
    private Scherm() {}

    static int dp(View v, int n) { return Math.round(n * v.getResources().getDisplayMetrics().density); }

    /** Android tekent achter de statusbalk en het toetsenbord; hier komt de inhoud ertussen. */
    static void binnenRanden(View v) {
        v.setOnApplyWindowInsetsListener((w, in) -> {
            Insets r = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            w.setPadding(r.left, r.top, r.right, r.bottom);
            return WindowInsets.CONSUMED;
        });
    }

    static LinearLayout kolom(Activity a) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = dp(l, 20);
        l.setPadding(p, p, p, p);
        return l;
    }

    static TextView tekst(ViewGroup bij, String t, int grootte) {
        TextView v = new TextView(bij.getContext());
        v.setText(t);
        v.setTextSize(grootte);
        v.setPadding(0, dp(v, 6), 0, dp(v, 6));
        bij.addView(v);
        return v;
    }

    static TextView kop(ViewGroup bij, String t) {
        TextView v = tekst(bij, t, 18);
        v.setTypeface(null, android.graphics.Typeface.BOLD);
        v.setPadding(0, dp(v, 24), 0, dp(v, 4));
        v.setAccessibilityHeading(true);
        return v;
    }

    static Button knop(ViewGroup bij, String t, Runnable r) {
        Button b = new Button(bij.getContext());
        b.setText(t);
        b.setAllCaps(false);
        b.setOnClickListener(v -> r.run());
        bij.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return b;
    }
}
