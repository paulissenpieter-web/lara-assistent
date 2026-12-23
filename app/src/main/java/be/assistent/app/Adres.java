package be.assistent.app;

import java.net.URI;
import java.util.Locale;

/** Adressen van de assistent. Alleen eigen (prive) adressen, want de verbinding is http. */
final class Adres {
    private Adres() {}

    /** Maakt van wat iemand typt een net adres, bv. "100.64.0.5" wordt "http://100.64.0.5:8080". Null als het niet mag. */
    static String maakNet(String invoer) {
        String t = invoer == null ? "" : invoer.trim();
        if (t.isEmpty()) return null;
        if (!t.contains("://")) t = "http://" + t;
        try {
            URI u = new URI(t);
            String soort = u.getScheme().toLowerCase(Locale.ROOT), host = u.getHost();
            if (host == null || u.getUserInfo() != null) return null;
            host = host.toLowerCase(Locale.ROOT);
            boolean https = soort.equals("https");
            if (!https && !soort.equals("http")) return null;
            if (!isEigen(host)) return null;
            int poort = u.getPort();
            if (poort == -1 && !https) poort = 8080;
            return soort + "://" + host + (poort == -1 ? "" : ":" + poort);
        } catch (Exception e) {
            return null;
        }
    }

    /** Thuisnetwerk, het toestel zelf, of Tailscale (100.64.0.0/10 en *.ts.net). */
    static boolean isEigen(String host) {
        if (host == null) return false;
        if (host.equals("localhost") || host.endsWith(".ts.net")) return true;
        String[] d = host.split("\\.", -1);
        if (d.length != 4) return false;
        int[] n = new int[4];
        for (int i = 0; i < 4; i++) {
            if (!d[i].matches("\\d{1,3}")) return false;
            n[i] = Integer.parseInt(d[i]);
            if (n[i] > 255) return false;
        }
        return n[0] == 127 || n[0] == 10 || (n[0] == 192 && n[1] == 168)
                || (n[0] == 172 && n[1] >= 16 && n[1] <= 31) || (n[0] == 100 && n[1] >= 64 && n[1] <= 127);
    }

    /** Hoort deze link bij het adres van de assistent? Vergelijkt het hele begin (soort, host en poort). */
    static boolean hoortBij(String link, String basis) {
        if (link == null || basis == null) return false;
        try {
            URI a = new URI(link), b = new URI(basis);
            return a.getScheme() != null && a.getScheme().equalsIgnoreCase(b.getScheme())
                    && a.getHost() != null && a.getHost().equalsIgnoreCase(b.getHost()) && a.getPort() == b.getPort();
        } catch (Exception e) {
            return false;
        }
    }
}
