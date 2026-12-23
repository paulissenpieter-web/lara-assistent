package be.assistent.app;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Haalt een nieuwe versie van de app op, controleert ze en laat Android ze installeren. */
final class Bijwerker {
    private static final Object slot = new Object();
    private Bijwerker() {}

    /** Geeft een tekst voor het scherm. Niet op de hoofddraad. */
    static String kijk(Context c, boolean installeer) {
        Keuzes k = new Keuzes(c);
        String uitslag;
        synchronized (slot) {
            try { uitslag = doe(c, installeer); }
            catch (IOException e) { uitslag = "Niet gelukt: " + e.getMessage(); }
            catch (RuntimeException e) { uitslag = "Niet gelukt: onverwachte fout bij het bijwerken."; }
        }
        k.zetUpdateStand(uitslag);
        return uitslag;
    }

    private static String doe(Context c, boolean installeer) throws IOException {
        if (BuildConfig.UPDATE_ADRES.isEmpty()) return "Automatische updates zijn nog niet ingesteld in deze versie.";
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        haal(BuildConfig.UPDATE_ADRES, b, 100_000);
        Uitgave u = Uitgave.lees(b.toString("UTF-8"), BuildConfig.UPDATE_ADRES);
        if (u.code <= BuildConfig.VERSION_CODE) return "Je hebt de nieuwste versie (" + BuildConfig.VERSION_NAME + ").";
        if (!installeer) return "Versie " + u.naam + " staat klaar.";
        if (GesprekDienst.isBezig()) return "Versie " + u.naam + " staat klaar. Ik wacht tot het gesprek voorbij is.";
        File f = new File(c.getCacheDir(), "update.apk");
        try {
            try (OutputStream o = new FileOutputStream(f)) { haal(u.link, o, u.grootte); }
            if (f.length() != u.grootte || !sha256(f).equals(u.sha256)) throw new IOException("het gedownloade bestand klopt niet.");
            controleer(c, f, u.code);
            if (GesprekDienst.isBezig()) return "Versie " + u.naam + " staat klaar. Ik wacht tot het gesprek voorbij is.";
            geefAanAndroid(c, f);
            return "Versie " + u.naam + " wordt geïnstalleerd.";
        } finally {
            f.delete();
        }
    }

    /** Volgt doorverwijzingen (GitHub doet dat), maar enkel via https, en nooit meer dan 'max' bytes. */
    private static void haal(String link, OutputStream uit, long max) throws IOException {
        for (int stap = 0; stap < 6; stap++) {
            URL url = new URL(link);
            if (!"https".equals(url.getProtocol())) throw new IOException("onveilige link.");
            HttpURLConnection v = (HttpURLConnection) url.openConnection();
            try {
                v.setInstanceFollowRedirects(false);
                v.setConnectTimeout(15_000);
                v.setReadTimeout(30_000);
                v.setRequestProperty("Cache-Control", "no-cache");
                int code = v.getResponseCode();
                if (code >= 300 && code < 400 && v.getHeaderField("Location") != null) { link = new URL(url, v.getHeaderField("Location")).toString(); continue; }
                if (code != 200) throw new IOException("de downloadsite antwoordde met code " + code + ".");
                try (InputStream in = v.getInputStream()) {
                    byte[] b = new byte[65536];
                    long samen = 0;
                    for (int n; (n = in.read(b)) > 0; ) {
                        if ((samen += n) > max) throw new IOException("de download is groter dan verwacht.");
                        uit.write(b, 0, n);
                    }
                }
                return;
            } finally { v.disconnect(); }
        }
        throw new IOException("te veel doorverwijzingen.");
    }

    static String sha256(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest m = MessageDigest.getInstance("SHA-256");
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) m.update(b, 0, n);
            StringBuilder s = new StringBuilder();
            for (byte x : m.digest()) s.append(String.format("%02x", x));
            return s.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }

    /** Android weigert een andere sleutel ook zelf; zo weten we het voor we iets vragen. */
    private static void controleer(Context c, File f, int code) throws IOException {
        PackageManager pm = c.getPackageManager();
        PackageManager.PackageInfoFlags vlag = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES);
        PackageInfo nieuw = pm.getPackageArchiveInfo(f.getPath(), vlag), oud;
        try { oud = pm.getPackageInfo(c.getPackageName(), vlag); }
        catch (PackageManager.NameNotFoundException e) { throw new IOException(e); }
        if (nieuw == null || !c.getPackageName().equals(nieuw.packageName) || nieuw.getLongVersionCode() != code)
            throw new IOException("dit is niet de juiste app.");
        if (nieuw.signingInfo == null || oud.signingInfo == null || !tekens(nieuw).equals(tekens(oud)))
            throw new IOException("de update is niet met onze sleutel ondertekend.");
    }

    private static Set<Signature> tekens(PackageInfo p) { return new HashSet<>(Arrays.asList(p.signingInfo.getApkContentsSigners())); }

    private static void geefAanAndroid(Context c, File f) throws IOException {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        p.setSize(f.length());
        p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        int id = pi.createSession(p);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(f); OutputStream uit = s.openWrite("app", 0, f.length())) {
                byte[] b = new byte[65536];
                for (int n; (n = in.read(b)) > 0; ) uit.write(b, 0, n);
                s.fsync(uit);
            }
            // Android vult de uitslag zelf in, dus deze moet aanpasbaar zijn. Het doel ligt vast.
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, InstallatieOntvanger.class),
                    PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender());
        } catch (IOException | RuntimeException e) {
            try { pi.abandonSession(id); } catch (RuntimeException x) { /* al weg */ }
            throw e;
        }
    }
}
