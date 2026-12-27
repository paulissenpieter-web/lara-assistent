package be.assistent.app;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.UriPermission;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.provider.OpenableColumns;
import android.util.Base64;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Geeft de assistent alleen toegang tot de mappen die jij zelf kiest via Androids mappenkiezer.
 * Alleen een lichte lijst gaat naar de server; de inhoud wordt pas opgevraagd als je ernaar vraagt.
 */
final class Documenten {
    static final long MAX_BYTES = 50_000_000L;
    private static final int MAX_DIEPTE = 6, MAX_BESTANDEN = 1000;
    private static final Set<String> EXTENSIES = Set.of(
            ".txt", ".md", ".csv", ".docx", ".xlsx", ".pptx", ".pdf", ".odt",
            ".jpg", ".jpeg", ".png", ".webp"
    );
    private static final String[] VELDEN = {
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
    };

    private Documenten() {}

    private static final class Gevonden {
        final String sleutel, naam, map, mime;
        final long grootte, gewijzigd;
        final Uri uri;
        Gevonden(String sleutel, String naam, String map, String mime, long grootte, long gewijzigd, Uri uri) {
            this.sleutel = sleutel;
            this.naam = naam;
            this.map = map;
            this.mime = mime;
            this.grootte = grootte;
            this.gewijzigd = gewijzigd;
            this.uri = uri;
        }
    }

    static JSONArray mappen(Context c) {
        try { return new JSONArray(new Keuzes(c).documentMappen()); }
        catch (JSONException e) { return new JSONArray(); }
    }

    static final class OpslagResultaat {
        final boolean gelukt;
        final String tekst;
        OpslagResultaat(boolean gelukt, String tekst) {
            this.gelukt = gelukt;
            this.tekst = tekst;
        }
    }

    static void voegMapToe(Context c, Uri treeUri) {
        int vlaggen = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        try {
            c.getContentResolver().takePersistableUriPermission(treeUri, vlaggen);
        } catch (SecurityException e) {
            try { c.getContentResolver().takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
            catch (SecurityException f) { /* blijft mogelijk alleen tijdelijk geldig */ }
        }
        Keuzes k = new Keuzes(c);
        JSONArray lijst = mappen(c);
        String tekst = treeUri.toString();
        for (int i = 0; i < lijst.length(); i++) {
            if (tekst.equals(lijst.optString(i))) return;
        }
        lijst.put(tekst);
        k.zetDocumentMappen(lijst.toString());
        k.zetDocumentenGemeld("");
    }

    static void wisMappen(Context c) {
        ContentResolver r = c.getContentResolver();
        JSONArray lijst = mappen(c);
        int vlaggen = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        for (int i = 0; i < lijst.length(); i++) {
            try { r.releasePersistableUriPermission(Uri.parse(lijst.optString(i)), vlaggen); }
            catch (RuntimeException e) { /* al ingetrokken */ }
        }
        Keuzes k = new Keuzes(c);
        k.zetDocumentMappen("[]");
        k.zetDocumentenGemeld("");
    }

    static boolean verwijderMap(Context c, String treeUriTekst) {
        if (treeUriTekst == null || treeUriTekst.isEmpty()) return false;
        ContentResolver r = c.getContentResolver();
        int vlaggen = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        try { r.releasePersistableUriPermission(Uri.parse(treeUriTekst), vlaggen); }
        catch (RuntimeException e) { /* al ingetrokken */ }
        JSONArray lijst = mappen(c), nieuw = new JSONArray();
        boolean weg = false;
        for (int i = 0; i < lijst.length(); i++) {
            String raw = lijst.optString(i);
            if (treeUriTekst.equals(raw)) weg = true;
            else if (!raw.isEmpty()) nieuw.put(raw);
        }
        if (weg) {
            Keuzes k = new Keuzes(c);
            k.zetDocumentMappen(nieuw.toString());
            k.zetDocumentenGemeld("");
        }
        return weg;
    }

    static String mapNaam(Context c, String treeUriTekst) {
        try {
            Uri tree = Uri.parse(treeUriTekst);
            Uri doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
            try (Cursor cur = c.getContentResolver().query(doc, new String[]{Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                if (cur != null && cur.moveToFirst() && cur.getString(0) != null) return cur.getString(0);
            }
        } catch (RuntimeException e) { /* val terug op uri-stuk */ }
        String pad = Uri.parse(treeUriTekst).getLastPathSegment();
        return pad == null || pad.isEmpty() ? "Map" : pad;
    }

    /** Stuurt de bestandsnamen van de gekozen mappen naar de server als er iets gewijzigd is. */
    static int meld(Context c, Server server, boolean altijd) throws IOException {
        Keuzes k = new Keuzes(c);
        JSONArray uit = new JSONArray();
        for (Gevonden g : scan(c, null)) {
            try {
                uit.put(new JSONObject()
                        .put("sleutel", g.sleutel)
                        .put("naam", g.naam)
                        .put("map", g.map)
                        .put("mime", g.mime)
                        .put("grootte", g.grootte)
                        .put("gewijzigd", g.gewijzigd));
            } catch (JSONException e) { throw new IOException(e); }
        }
        String afdruk = sha256(uit.toString());
        if (!altijd && afdruk.equals(k.documentenGemeld())) return uit.length();
        try {
            JSONObject r = server.json("/api/documenten-lijst", new JSONObject().put("documenten", uit), 30_000);
            if (!r.optString("fout").isEmpty()) throw new IOException(r.optString("fout"));
            k.zetDocumentenGemeld(afdruk);
            return uit.length();
        } catch (JSONException e) { throw new IOException(e); }
    }

    /** Maakt een Intent om het document direct op dit toestel te openen. */
    static Intent open(Context c, String sleutel) {
        Gevonden g = zoek(c, sleutel);
        if (g == null) return null;
        String mime = g.mime.isEmpty() ? mimeVoor(g.naam) : g.mime;
        return new Intent(Intent.ACTION_VIEW)
                .setDataAndType(g.uri, mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** Stuurt het gevraagde bestand rechtstreeks naar de server. Geeft "" bij succes, anders een foutmelding. */
    static String upload(Context c, Server server, String sleutel) {
        return upload(c, server, sleutel, null);
    }

    static String upload(Context c, Server server, String sleutel, Server.Voortgang voortgang) {
        Gevonden g = zoek(c, sleutel);
        if (g == null) return "Ik vind dit bestand niet meer in je gekozen mappen.";
        if (g.grootte > MAX_BYTES) return "Dit bestand is groter dan 50 MB.";
        try {
            if (voortgang != null) voortgang.op(0, "Ik stuur " + g.naam + " door naar je server…");
            JSONObject meta = new JSONObject()
                    .put("sleutel", g.sleutel)
                    .put("naam", g.naam)
                    .put("map", g.map)
                    .put("gewijzigd", g.gewijzigd)
                    .put("mime", g.mime.isEmpty() ? mimeVoor(g.naam) : g.mime);
            String metaB64 = Base64.encodeToString(meta.toString().getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
            try (InputStream in = c.getContentResolver().openInputStream(g.uri)) {
                if (in == null) return "Ik kon dit bestand niet openen op je telefoon.";
                Server.Voortgang meld = voortgang == null ? null : (pct, tekst) -> voortgang.op(pct, "Ik stuur " + g.naam + " door…");
                JSONObject r = server.uploadBestand("/api/documenten-upload", in, g.grootte, metaB64, 300_000, meld);
                return r.optString("fout");
            }
        } catch (IOException | JSONException | SecurityException e) {
            return e.getMessage() == null || e.getMessage().isEmpty() ? "Het doorsturen lukte niet." : e.getMessage();
        }
    }

    /** Stuurt een bestand vanuit Androids deelmenu (WhatsApp, mail, galerij, bestanden) door naar de chat. */
    static OpslagResultaat stuurGedeeld(Context c, Server server, Uri uri, String vraag, Server.Voortgang voortgang) {
        if (uri == null) return new OpslagResultaat(false, "Geen bestand ontvangen.");
        ContentResolver r = c.getContentResolver();
        String ruwNaam = "", mime = "";
        long grootte = -1L;
        try {
            String m = r.getType(uri);
            if (m != null) mime = m.trim();
        } catch (RuntimeException e) { /* onbekend type */ }
        try (Cursor cur = r.query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                if (!cur.isNull(0)) ruwNaam = cur.getString(0);
                if (!cur.isNull(1)) grootte = cur.getLong(1);
            }
        } catch (RuntimeException e) { /* provider levert geen kolommen */ }
        if (ruwNaam == null || ruwNaam.trim().isEmpty()) {
            String seg = uri.getLastPathSegment();
            ruwNaam = seg == null ? "" : seg;
        }
        String naam = schoonDeelNaam(ruwNaam, mime);
        String echtMime = (mime.isEmpty() || "*/*".equals(mime) || "application/octet-stream".equals(mime)) ? mimeVoor(naam) : mime;
        if (!isOndersteund(naam, echtMime)) {
            return new OpslagResultaat(false, "Dit bestandstype (" + naam + ") kan ik niet uitlezen.");
        }
        if (grootte > MAX_BYTES) {
            return new OpslagResultaat(false, naam + " is groter dan 50 MB.");
        }
        try {
            if (voortgang != null) voortgang.op(0, "Ik stuur " + naam + " door naar Lara…");
            JSONObject meta = new JSONObject()
                    .put("naam", naam)
                    .put("mime", echtMime)
                    .put("gesprek", 1)
                    .put("bron", "delen")
                    .put("vraag", vraag == null ? "" : vraag.trim());
            String metaB64 = Base64.encodeToString(meta.toString().getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
            try (InputStream in = r.openInputStream(uri)) {
                if (in == null) return new OpslagResultaat(false, "Ik kon " + naam + " niet openen op je telefoon.");
                Server.Voortgang meld = voortgang == null ? null : (pct, tekst) -> voortgang.op(pct, "Ik stuur " + naam + " door…");
                JSONObject antw = server.uploadBestand("/api/chat-upload", in, grootte, metaB64, 300_000, meld);
                String fout = antw.optString("fout");
                if (!fout.isEmpty()) return new OpslagResultaat(false, fout);
                return new OpslagResultaat(true, naam + " doorgestuurd naar Lara.");
            }
        } catch (IOException | JSONException | SecurityException e) {
            String msg = e.getMessage();
            return new OpslagResultaat(false, msg == null || msg.isEmpty() ? "Het doorsturen van " + naam + " lukte niet." : msg);
        }
    }

    /** Haalt een geüpload bestand op van de server en bewaart het in de eerste schrijfbare gekozen map. */
    static OpslagResultaat slaOp(Context c, Server server, String sleutel, String naam, String mime, Server.Voortgang voortgang) {
        JSONArray lijst = mappen(c);
        if (lijst.length() == 0) {
            return new OpslagResultaat(false, "Nog geen map gekozen om het bestand in op te slaan. Kies een map in Instellingen → Documenten.");
        }
        ContentResolver r = c.getContentResolver();
        Uri doelTree = null;
        String doelTreeStr = "";
        java.util.List<UriPermission> rechten = r.getPersistedUriPermissions();
        for (int i = 0; i < lijst.length() && doelTree == null; i++) {
            String raw = lijst.optString(i);
            if (raw.isEmpty()) continue;
            Uri kandidaat = Uri.parse(raw);
            for (UriPermission p : rechten) {
                if (kandidaat.equals(p.getUri()) && p.isWritePermission()) {
                    doelTree = kandidaat;
                    doelTreeStr = raw;
                    break;
                }
            }
        }
        if (doelTree == null) {
            return new OpslagResultaat(false, "Kies je map eenmalig opnieuw in Instellingen → Documenten zodat ik er ook bestanden in mag opslaan.");
        }
        String veiligeNaam = (naam == null || naam.trim().isEmpty()) ? "bijlage" : naam.replaceAll("[\\\\/]+", "_").trim();
        String echtMime = (mime == null || mime.isEmpty()) ? mimeVoor(veiligeNaam) : mime;
        Uri nieuwDoc = null;
        try {
            if (voortgang != null) voortgang.op(0, "Ik bewaar " + veiligeNaam + " in je map…");
            String wortelId = DocumentsContract.getTreeDocumentId(doelTree);
            String definitieveNaam = uniekNaam(r, doelTree, wortelId, veiligeNaam);
            Uri mapDoc = DocumentsContract.buildDocumentUriUsingTree(doelTree, wortelId);
            nieuwDoc = DocumentsContract.createDocument(r, mapDoc, echtMime, definitieveNaam);
            if (nieuwDoc == null) {
                return new OpslagResultaat(false, "Ik kon geen nieuw bestand aanmaken in je gekozen map.");
            }
            String pad = "/api/documenten-bestand?sleutel=" + URLEncoder.encode(sleutel, StandardCharsets.UTF_8.name());
            try (OutputStream out = r.openOutputStream(nieuwDoc, "w")) {
                if (out == null) throw new IOException("Ik kon niet schrijven naar het nieuwe bestand.");
                Server.Voortgang meld = voortgang == null ? null : (pct, tekst) -> voortgang.op(pct, "Ik bewaar " + definitieveNaam + " in je map…");
                server.haalBestand(pad, out, 180_000, meld);
            }
            try { meld(c, server, true); } catch (IOException e) { /* bijwerken lukt de volgende keer */ }
            return new OpslagResultaat(true, "Bewaard in map " + mapNaam(c, doelTreeStr) + " als " + definitieveNaam + ".");
        } catch (IOException | RuntimeException e) {
            if (nieuwDoc != null) {
                try { DocumentsContract.deleteDocument(r, nieuwDoc); } catch (IOException | RuntimeException f) { /* al weg */ }
            }
            if (e instanceof SecurityException) {
                return new OpslagResultaat(false, "Kies je map eenmalig opnieuw in Instellingen → Documenten zodat ik er bestanden in mag opslaan.");
            }
            String msg = e.getMessage();
            return new OpslagResultaat(false, msg == null || msg.isEmpty() ? "Opslaan in je gekozen map lukte niet." : msg);
        }
    }

    private static String uniekNaam(ContentResolver r, Uri tree, String parentId, String naam) {
        Set<String> bestaand = new HashSet<>();
        Uri kinderen = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId);
        try (Cursor cur = r.query(kinderen, new String[]{Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            while (cur != null && cur.moveToNext()) {
                if (!cur.isNull(0)) bestaand.add(cur.getString(0).toLowerCase(Locale.ROOT));
            }
        } catch (RuntimeException e) { /* val terug op oorspronkelijke naam */ }
        if (!bestaand.contains(naam.toLowerCase(Locale.ROOT))) return naam;
        int punt = naam.lastIndexOf('.');
        String basis = punt > 0 ? naam.substring(0, punt) : naam;
        String ext = punt > 0 ? naam.substring(punt) : "";
        for (int n = 2; n < 200; n++) {
            String kandidaat = basis + " (" + n + ")" + ext;
            if (!bestaand.contains(kandidaat.toLowerCase(Locale.ROOT))) return kandidaat;
        }
        return naam;
    }

    private static Gevonden zoek(Context c, String sleutel) {
        if (sleutel == null || sleutel.isEmpty()) return null;
        java.util.List<Gevonden> hits = scan(c, sleutel);
        return hits.isEmpty() ? null : hits.get(0);
    }

    private static java.util.List<Gevonden> scan(Context c, String alleenSleutel) {
        java.util.List<Gevonden> uit = new java.util.ArrayList<>();
        JSONArray lijst = mappen(c);
        ContentResolver r = c.getContentResolver();
        for (int i = 0; i < lijst.length() && uit.size() < MAX_BESTANDEN; i++) {
            String raw = lijst.optString(i);
            if (raw.isEmpty()) continue;
            try {
                Uri tree = Uri.parse(raw);
                String wortelId = DocumentsContract.getTreeDocumentId(tree);
                String basisNaam = mapNaam(c, raw);
                Set<String> bezocht = new HashSet<>();
                loopMap(r, tree, raw, wortelId, basisNaam, 0, bezocht, uit, alleenSleutel);
                if (alleenSleutel != null && !uit.isEmpty()) return uit;
            } catch (RuntimeException e) { /* toestemming ingetrokken of map verwijderd */ }
        }
        return uit;
    }

    private static void loopMap(ContentResolver r, Uri tree, String treeStr, String parentId, String pad, int diepte,
                                Set<String> bezocht, java.util.List<Gevonden> uit, String alleenSleutel) {
        if (diepte > MAX_DIEPTE || uit.size() >= MAX_BESTANDEN || !bezocht.add(parentId)) return;
        Uri kinderen = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId);
        try (Cursor cur = r.query(kinderen, VELDEN, null, null, null)) {
            if (cur == null) return;
            while (cur.moveToNext() && uit.size() < MAX_BESTANDEN) {
                String docId = cur.isNull(0) ? "" : cur.getString(0);
                String naam = cur.isNull(1) ? "" : cur.getString(1);
                String mime = cur.isNull(2) ? "" : cur.getString(2);
                long grootte = cur.isNull(3) ? 0L : cur.getLong(3);
                long gewijzigd = cur.isNull(4) ? 0L : cur.getLong(4);
                if (docId.isEmpty() || naam.isEmpty() || naam.startsWith(".")) continue;
                if (Document.MIME_TYPE_DIR.equals(mime)) {
                    loopMap(r, tree, treeStr, docId, pad + "/" + naam, diepte + 1, bezocht, uit, alleenSleutel);
                } else {
                    String ext = extensie(naam);
                    if (!EXTENSIES.contains(ext)) continue;
                    String sleutel = sha256(treeStr + "|" + docId).substring(0, 16);
                    if (alleenSleutel != null && !alleenSleutel.equals(sleutel)) continue;
                    Uri uri = DocumentsContract.buildDocumentUriUsingTree(tree, docId);
                    uit.add(new Gevonden(sleutel, naam, pad, mime, grootte, gewijzigd, uri));
                    if (alleenSleutel != null) return;
                }
            }
        } catch (RuntimeException e) { /* map tijdelijk niet leesbaar */ }
    }

    static String extensieVoorMime(String mime) {
        if (mime == null) return "";
        String m = mime.toLowerCase(Locale.ROOT).trim();
        int semi = m.indexOf(';');
        if (semi >= 0) m = m.substring(0, semi).trim();
        switch (m) {
            case "application/pdf": return ".pdf";
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document": return ".docx";
            case "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet": return ".xlsx";
            case "application/vnd.openxmlformats-officedocument.presentationml.presentation": return ".pptx";
            case "application/vnd.oasis.opendocument.text": return ".odt";
            case "text/csv": return ".csv";
            case "text/markdown": return ".md";
            case "text/plain": return ".txt";
            case "image/jpeg":
            case "image/jpg": return ".jpg";
            case "image/png": return ".png";
            case "image/webp": return ".webp";
            default: return "";
        }
    }

    static String schoonDeelNaam(String naam, String mime) {
        String s = naam == null ? "" : naam.trim();
        int slash = Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\'));
        if (slash >= 0) s = s.substring(slash + 1);
        s = s.replaceAll("[\\r\\n\\t:*?\"<>|]+", "_").trim();
        if (s.isEmpty() || ".".equals(s) || "..".equals(s)) s = "gedeeld";
        String ext = extensie(s);
        if (ext.isEmpty()) {
            String uitMime = extensieVoorMime(mime);
            if (!uitMime.isEmpty()) s += uitMime;
        }
        return s.length() > 140 ? s.substring(0, 140) : s;
    }

    static boolean isOndersteund(String naam, String mime) {
        if (naam != null && EXTENSIES.contains(extensie(naam))) return true;
        return !extensieVoorMime(mime).isEmpty();
    }

    private static String extensie(String naam) {
        int p = naam.lastIndexOf('.');
        return p < 0 ? "" : naam.substring(p).toLowerCase(Locale.ROOT);
    }

    private static String mimeVoor(String naam) {
        switch (extensie(naam)) {
            case ".pdf": return "application/pdf";
            case ".docx": return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case ".xlsx": return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case ".pptx": return "application/vnd.openxmlformats-officedocument.presentationml.presentation";
            case ".odt": return "application/vnd.oasis.opendocument.text";
            case ".csv": return "text/csv";
            case ".jpg":
            case ".jpeg": return "image/jpeg";
            case ".png": return "image/png";
            case ".webp": return "image/webp";
            case ".md":
            case ".txt": return "text/plain";
            default: return "*/*";
        }
    }

    private static String sha256(String tekst) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(tekst.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(h.length * 2);
            for (byte b : h) sb.append(String.format(Locale.ROOT, "%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return String.valueOf(tekst.hashCode());
        }
    }
}
