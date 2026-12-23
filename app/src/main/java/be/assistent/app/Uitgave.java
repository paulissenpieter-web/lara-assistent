package be.assistent.app;

import org.json.JSONObject;
import java.io.IOException;
import java.net.URI;

/** De beschrijving van een nieuwe versie (app.json op GitHub). */
final class Uitgave {
    static final long MAX_GROOTTE = 300L << 20;
    final int code; final String naam, link, sha256, nieuws; final long grootte;

    private Uitgave(int code, String naam, String link, String sha256, long grootte, String nieuws) {
        this.code = code; this.naam = naam; this.link = link; this.sha256 = sha256; this.grootte = grootte; this.nieuws = nieuws;
    }

    static Uitgave lees(String json, String bron) throws IOException {
        try {
            JSONObject o = new JSONObject(json);
            URI basis = new URI(bron), link = basis.resolve(o.getString("apk"));
            String sha = o.getString("sha256");
            long grootte = o.getLong("grootte");
            if (!"https".equals(link.getScheme()) || !sha.matches("[0-9a-f]{64}") || grootte < 1 || grootte > MAX_GROOTTE || o.getInt("code") < 1)
                throw new IOException("De beschrijving van de update klopt niet.");
            return new Uitgave(o.getInt("code"), o.getString("naam"), link.toString(), sha, grootte, o.optString("nieuws"));
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("De beschrijving van de update is onleesbaar.");
        }
    }
}
