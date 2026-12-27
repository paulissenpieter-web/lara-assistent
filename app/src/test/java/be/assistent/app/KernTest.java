package be.assistent.app;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.*;

public class KernTest {
    @Test public void adressen() {
        assertEquals("http://192.168.0.252:8080", Adres.maakNet(" 192.168.0.252 "));
        assertEquals("http://100.101.2.3:8080", Adres.maakNet("http://100.101.2.3:8080/iets"));
        assertEquals("https://thuis.staart.ts.net", Adres.maakNet("https://thuis.staart.ts.net/"));
        for (String fout : new String[]{"", "example.com", "8.8.8.8", "100.128.0.1", "172.32.0.1", "ftp://10.0.0.1", "http://x@10.0.0.1", "10.0.0.1.evil.com", "10.0.0.999"})
            assertNull(fout, Adres.maakNet(fout));
        assertTrue(Adres.hoortBij("http://10.0.0.1:8080/api/backup", "http://10.0.0.1:8080"));
        for (String fout : new String[]{"http://10.0.0.1:80801/", "http://10.0.0.1:8080@evil.com/", "http://10.0.0.1/", "https://10.0.0.1:8080/", "javascript:1", null})
            assertFalse(String.valueOf(fout), Adres.hoortBij(fout, "http://10.0.0.1:8080"));
    }

    @Test public void voorlezen() {
        assertEquals("Les van 8 uur 30 tot 9 uur", Tekst.spreekbaar("**Les** van 08:30 - 09:00").replace("van  ", "van "));
        assertEquals(Arrays.asList("Let op: dit.", "Melk", "Klaar!"), Tekst.zinnen("⚠ dit.\n- Melk\n✓\nKlaar! 🎉"));
        StringBuilder lang = new StringBuilder();
        for (int i = 0; i < 300; i++) lang.append("woord ");
        for (String z : Tekst.zinnen(lang.toString())) assertTrue(z.length() <= 400);
        assertEquals(1000, Tekst.zinnen("a".repeat(1000)).stream().mapToInt(String::length).sum());
    }

    @Test public void afscheid() {
        for (String ja : new String[]{"Ophangen.", "Stop maar met luisteren", "Oké, tot straks!", "Dag Lara.", "Hang maar op", "Dat was het, bedankt."}) assertTrue(ja, Tekst.isAfscheid(ja));
        for (String nee : new String[]{"Stop de oven om vijf uur", "Welke dag is het?", "Dag van de klant noteren", "Zet melk op de lijst"}) assertFalse(nee, Tekst.isAfscheid(nee));
    }

    @Test public void stopEnNee() {
        for (String ja : new String[]{"Stop.", "Stop maar", "Oké, stop!", "Wacht even", "Stop, stop"}) { assertTrue(ja, Tekst.isStop(ja)); assertFalse(ja, Tekst.isAfscheid(ja)); }
        for (String nee : new String[]{"Stop de timer", "Nee, karnemelk", "Stop, nee, om tien uur", "Nee"}) assertFalse(nee, Tekst.isStop(nee));
        assertTrue(Tekst.zegtZelf("Nee, melk staat niet op je lijst.", "nee"));
        assertTrue(Tekst.zegtZelf("De stoppen zijn kapot", "stop"));
        assertFalse(Tekst.zegtZelf("Je hebt een vergadering", "nee"));
        assertEquals("nee", Trigger.kortWoord("{\"result\":[{\"conf\":1,\"word\":\"nee\"},{\"conf\":1,\"word\":\"[unk]\"}]}"));
        assertEquals("", Trigger.kortWoord("{\"result\":[{\"conf\":0.6,\"word\":\"stop\"}]}"));
        assertEquals(java.util.List.of("stop", "nee", "stoppen", "stopcontact", "gestopt", "de", "hoofdstad", "van", "australië", "[unk]"), Trigger.metAntwoord("De hoofdstad van Australië: 14.00, de"));
    }

    @Test public void triggerwoord() {
        assertEquals("hallo lara", Tekst.trigger(" Hallo, Lara! "));
        assertEquals("zet melk op de lijst", Tekst.zonderTrigger("Hallo Lara, zet melk op de lijst", "hallo lara"));
        assertEquals("", Tekst.zonderTrigger("Hallo Lara.", "hallo lara"));
        assertEquals("Hallo Laura belde", Tekst.zonderTrigger("Hallo Laura belde", "hallo lara"));
    }

    @Test public void triggerInEenAdem() {
        assertEquals("nieuw gesprek.", Tekst.naTrigger("Hallo Lara, nieuw gesprek.", "hallo lara"));
        assertEquals("nieuw gesprek", Tekst.naTrigger("Hallo Laura, nieuw gesprek", "hallo lara"));
        assertEquals("nieuwe afspraak", Tekst.naTrigger("Halo Lara. nieuwe afspraak", "hallo lara"));
        assertEquals("nieuw gesprek", Tekst.naTrigger("nieuw gesprek", "hallo lara"));
        String json = "{\"result\":[{\"conf\":1,\"start\":2.0,\"end\":2.3,\"word\":\"hallo\"},{\"conf\":0.9,\"start\":2.3,\"end\":2.7,\"word\":\"lara\"},{\"conf\":1,\"start\":2.8,\"end\":3.5,\"word\":\"[unk]\"}]}";
        assertArrayEquals(new double[]{2000, 2700}, Trigger.plek(json, new String[]{"hallo", "lara"}), .01);
        assertNull(Trigger.plek(json, new String[]{"dag", "lara"}));
        List<short[]> stukken = new ArrayList<>();
        for (int i = 0; i < 60; i++) { short[] s = new short[512]; if (i < 20 || i >= 30 && i < 45) Arrays.fill(s, (short) 3000); stukken.add(s); }
        Stem stem = new Stem();
        assertEquals(480, stem.stemIn(stukken, 40 * 32), 1);
        assertEquals(0, stem.stemIn(stukken, 15 * 32), 1);
    }

    @Test public void tweeTriggerwoorden() {
        String a = "hallo lara", b = "hallo barbara";
        assertFalse(Tekst.lijktOp(a, b));
        assertTrue(Tekst.lijktOp("hallo lara", "hallo klara"));
        // Barbara gehoord, maar opgeschreven staat er Lara: dan blijft het privé.
        for (String ja : new String[]{"Hallo Lara, wat staat er morgen?", "Hallo Laura wat staat er morgen", "Halo Lara. Nieuwe afspraak"}) assertTrue(ja, Tekst.tochPrive(ja, a, b));
        for (String nee : new String[]{"Hallo Barbara, vertel een mop", "Hallo Barbera vertel een mop", "vertel een mop", "Hallo", ""}) assertFalse(nee, Tekst.tochPrive(nee, a, b));
        assertEquals("vertel een mop", Tekst.naTrigger("Hallo Barbera, vertel een mop", b));
        assertEquals("wat staat er morgen", Tekst.naTrigger("Hallo Laura wat staat er morgen", a));
        assertTrue(Tekst.isStop("Stop Lara"));
        assertTrue(Tekst.isAfscheid("Tot straks Lara!", "Lara", "Barbara"));
        assertFalse(Tekst.isAfscheid("Tot straks Lara en zet melk op de lijst", "Lara", "Barbara"));
        List<String> w = Trigger.woordenlijst(a, b);
        assertTrue(w.containsAll(List.of(a, b, "hallo", "hallo papa", "[unk]")));
        assertEquals(w.size(), new HashSet<>(w).size());
        assertEquals(1, Collections.frequency(Trigger.woordenlijst("hallo lara", b), "hallo lara"));
    }

    @Test public void afspraakTijd() {
        java.time.ZoneId brussel = java.time.ZoneId.of("Europe/Brussels");
        assertEquals(java.time.Instant.parse("2026-12-29T13:00:00Z").toEpochMilli(), Tekst.moment("2026-12-29 14:00", false, brussel));
        assertEquals(java.time.Instant.parse("2026-07-01T12:00:00Z").toEpochMilli(), Tekst.moment("2026-07-01 14:00", false, brussel));
        assertEquals(java.time.Instant.parse("2026-12-29T00:00:00Z").toEpochMilli(), Tekst.moment("2026-12-29 00:00", true, brussel));
        long dinsdag = Tekst.moment("2027-01-19 19:00", false, brussel);
        assertEquals("P5400S", Tekst.duurVan(dinsdag, dinsdag + 90 * 60_000L, false));
        assertEquals("P1D", Tekst.duurVan(0, 86_400_000L, true));
        assertEquals("FREQ=WEEKLY;WKST=MO;BYDAY=TU;UNTIL=20270119T175959Z", Tekst.regelTot("FREQ=WEEKLY;WKST=MO;BYDAY=TU;UNTIL=20270630T215959Z", dinsdag, false));
        assertEquals("FREQ=WEEKLY;BYDAY=TU;UNTIL=20270119T175959Z", Tekst.regelTot("FREQ=WEEKLY;COUNT=5;BYDAY=TU", dinsdag, false));
        assertEquals("20270119T180000Z", Tekst.metUitzondering("", dinsdag));
        assertEquals("20270112T180000Z,20270119T180000Z", Tekst.metUitzondering("20270112T180000Z", dinsdag));
        assertEquals("20270119T180000Z", Tekst.metUitzondering("20270119T180000Z", dinsdag));
        assertEquals("FREQ=MONTHLY;BYMONTHDAY=-1;UNTIL=20270130", Tekst.regelTot("FREQ=MONTHLY;BYMONTHDAY=-1", Tekst.moment("2027-01-31 00:00", true, brussel), true));
        assertTrue(new Server.Antwoord("Ik zet ze in je agenda Werk.", false, true).overAgenda());
        assertFalse(new Server.Antwoord("Ik zet ze in je agenda Werk.", false, false).overAgenda());
    }

    @Test public void andereAfspraakHerkennen() {
        assertTrue(Tekst.zelfdeNaam(" Koffie  met Tom ", "Koffie met Tom"));
        assertTrue(Tekst.zelfdeNaam(null, "Zonder titel"));
        assertTrue(Tekst.zelfdeNaam("x".repeat(250), "x".repeat(200)));
        assertFalse(Tekst.zelfdeNaam("Koffie met Tomas", "Koffie met Tom"));
        assertTrue(Tekst.zelfdeUid("abc@google.com", "abc", ""));
        assertTrue(Tekst.zelfdeUid("abc@google.com", "abc_20270113T180000Z", ""));
        assertTrue(Tekst.zelfdeUid("040000", "", "040000"));
        assertFalse(Tekst.zelfdeUid("", "", ""));
        assertFalse(Tekst.zelfdeUid("abd@google.com", "abc", ""));
    }

    @Test public void stemEnStilte() {
        Stem s = new Stem();
        for (int i = 0; i < 50; i++) assertFalse(s.hoor(.003, 32));
        for (int i = 0; i < 30; i++) assertTrue(s.hoor(.08, 32));
        assertTrue(s.stemMs() > 900);
        for (int i = 0; i < 60; i++) s.hoor(.003, 32);
        assertTrue(s.stilMs() > 1800);
    }

    @Test public void rijgeluidIsGeenStem() {
        Stem s = new Stem();
        Random r = new Random(1);
        for (int i = 0; i < 600; i++) s.hoor(.03 + r.nextDouble() * .006, 32);  // wennen aan het lawaai
        s.opnieuw();
        for (int i = 0; i < 300; i++) s.hoor(.03 + r.nextDouble() * .006, 32);
        assertEquals(0, s.stemMs(), 0);
        for (int i = 0; i < 20; i++) s.hoor(.12, 32);
        assertTrue(s.stemMs() > 500);
    }

    @Test public void wav() {
        byte[] w = Wav.maak(Arrays.asList(new short[]{1, -1}, new short[]{256}));
        assertEquals(50, w.length);
        assertEquals("RIFF", new String(w, 0, 4));
        assertEquals(6, w[40]); assertEquals(1, w[44]); assertEquals(-1, w[46]); assertEquals(1, w[49]);
    }

    @Test public void uitgave() throws Exception {
        String sha = "a".repeat(64), bron = "https://github.com/x/y/releases/latest/download/app.json";
        String goed = "{\"code\":2,\"naam\":\"1.1\",\"apk\":\"assistent.apk\",\"sha256\":\"" + sha + "\",\"grootte\":10}";
        assertEquals("https://github.com/x/y/releases/latest/download/assistent.apk", Uitgave.lees(goed, bron).link);
        for (String fout : new String[]{goed.replace("assistent.apk", "http://x.be/a.apk"), goed.replace(sha, "abc"), goed.replace(":10}", ":0}"), "{}", "<html>"})
            try { Uitgave.lees(fout, bron); fail(fout); } catch (java.io.IOException verwacht) { }
    }

    @Test public void vertrek() throws Exception {
        long nu = 1_798_000_000_000L;
        VertrekAntwoord a = new VertrekAntwoord(new org.json.JSONObject("{\"aan\":true,\"locatie_nodig\":true,\"volgende\":5,\"melding\":null,"
                + "\"gepland\":{\"om\":\"2026-12-28T14:10:00+01:00\",\"id\":\"ab\",\"titel\":\"T\",\"tekst\":\"x\",\"spreek\":\"y\"}}"), nu);
        assertTrue(a.aan && a.locatieNodig);
        assertEquals(600_000, a.wacht);
        assertNull(a.melding);
        assertEquals(java.time.Instant.parse("2026-12-28T13:10:00Z").toEpochMilli(), a.gepland.om);
        VertrekAntwoord.Melding m = VertrekAntwoord.Melding.lees(a.gepland.bewaar());
        assertEquals("ab T x y " + a.gepland.om, String.join(" ", m.id, m.titel, m.tekst, m.spreek, "" + m.om));
        assertFalse(m.verlopen(m.om + 60_000)); assertTrue(m.verlopen(m.om + 21 * 60_000));
        assertNull(VertrekAntwoord.Melding.lees(""));
        for (String fout : new String[]{"{\"gepland\":{\"om\":\"straks\",\"id\":\"a\",\"titel\":\"b\"}}", "{\"melding\":{}}"})
            try { new VertrekAntwoord(new org.json.JSONObject(fout), nu); fail(fout); } catch (java.io.IOException verwacht) { }
    }

    @Test public void punten() throws Exception {
        String s = "[]";
        for (int i = 0; i < 10; i++) s = Punten.voegToe(s, 51.0 + i * 0.00001, 4.0, 20, 1000L * (i + 1), "t" + i);
        assertEquals(2, Punten.lees(s).length());  // eerste en laatste van een plaats
        assertEquals("t9", Punten.lees(s).getJSONObject(1).getString("tijd"));
        s = Punten.voegToe(s, 51.1, 4.0, 20, 20_000, "weg");
        s = Punten.voegToe(s, 51.1, 4.0, 20, 20_000, "dubbel");
        assertEquals("[t0, t9, dubbel]", tijden(s));
        s = Punten.voegToe(s, 51.2, 4.0, 20, 20_000 + Punten.GELDIG, "later");
        assertEquals("[later]", tijden(s));
        for (int i = 0; i < 400; i++) s = Punten.voegToe(s, 40 + i * 0.01, 4.0, 20, 400_000_000L + i, "x");
        assertEquals(Punten.MAX, Punten.lees(s).length());
        assertEquals(0, Punten.lees("rommel").length());
        assertTrue(new VertrekAntwoord(new org.json.JSONObject("{\"plaatsen\":true,\"nieuws\":true}"), 0).plaatsen);
    }
    private static String tijden(String s) throws Exception {
        java.util.List<String> uit = new java.util.ArrayList<>();
        for (int i = 0; i < Punten.lees(s).length(); i++) uit.add(Punten.lees(s).getJSONObject(i).getString("tijd"));
        return uit.toString();
    }

    @Test public void stroom() {
        Stroom s = new Stroom();
        assertFalse(s.heeftZin());
        s.groeit("Dat kan. Eerst"); assertTrue(s.heeftZin()); assertEquals("Dat kan. ", s.nieuw()); assertEquals("", s.nieuw());
        s.groeit("Dat kan. Eerst warm je 1.5 liter water op"); assertEquals("", s.nieuw());
        s.groeit("Dat kan. Eerst warm je 1.5 liter water op! Dan"); assertEquals("Eerst warm je 1.5 liter water op! ", s.nieuw());
        assertEquals(" Dan de thee.", s.rest("Dat kan. Eerst warm je 1.5 liter water op! Dan de thee."));
        assertNull(s.rest("Iets anders."));
        assertEquals("Hallo.", new Stroom().rest("Hallo."));
    }

    /** Speelt een opname af: true = stem, false = stilte, per 32 ms. */
    private static List<short[]> speel(boolean[] geluid, Opname.Vroeg v, int[] bij) throws Exception {
        return Opname.neem(() -> {
            if (bij[0] >= geluid.length) return null;
            short[] s = new short[512];
            Arrays.fill(s, (short) (geluid[bij[0]++] ? 4000 : 30));
            return s;
        }, new Stem(), null, 6000, 1800, () -> true, () -> false, null, v);
    }

    @Test public void vroegVerstaan() throws Exception {
        List<String> log = new ArrayList<>();
        boolean[] zinAf = {true};
        Opname.Vroeg v = new Opname.Vroeg() {
            public double na() { return 700; }
            public void stuur(List<short[]> tot) { log.add("stuur"); }
            public void verder() { log.add("verder"); }
            public boolean af() { return zinAf[0]; }
        };
        boolean[] g = new boolean[400];
        for (int i = 20; i < 60; i++) g[i] = true;
        int[] n = {0};
        assertNotNull(speel(g, v, n)); assertEquals(Arrays.asList("stuur"), log); assertTrue("" + n[0], n[0] < 85);  // meteen klaar
        zinAf[0] = false; log.clear(); n[0] = 0;
        speel(g, v, n); assertEquals(Arrays.asList("stuur"), log); assertTrue("" + n[0], n[0] > 112);  // wacht de volle stilte af
        for (int i = 90; i < 120; i++) g[i] = true;  // praat verder na een seconde
        log.clear(); n[0] = 0;
        speel(g, v, n); assertEquals(Arrays.asList("stuur", "verder", "stuur"), log); assertTrue(n[0] > 170);
        log.clear(); n[0] = 0;
        speel(g, null, n); assertTrue(n[0] > 170);
    }

    private static List<Contacten.Mens> mensen(String... namen) {
        List<Contacten.Mens> uit = new java.util.ArrayList<>();
        for (int i = 0; i < namen.length; i++) uit.add(new Contacten.Mens(namen[i], "047000000" + i));
        return uit;
    }

    @Test public void contactAlleenBijEenZekereNaam() {
        List<Contacten.Mens> m = mensen("Jan Janssens", "Piet Peeters", "An Peeters", "Jan", "Hélène De Smet");
        assertEquals("0470000000", Contacten.zoek(m, "Janssens").nummer);
        assertEquals("0470000000", Contacten.zoek(m, "jan jansens").nummer);
        assertEquals("0470000003", Contacten.zoek(m, "Jan").nummer);
        assertEquals("0470000004", Contacten.zoek(m, "mevrouw De Smet").nummer);
        assertEquals("0470000004", Contacten.zoek(m, "Helene").nummer);
        assertEquals("", Contacten.zoek(m, "Peeters").nummer);
        assertTrue(Contacten.zoek(m, "Peeters").tekst.contains("Piet Peeters of An Peeters"));
        // Een half juiste naam wordt nooit gebeld, alleen voorgesteld.
        assertEquals("", Contacten.zoek(m, "Jan Vermeulen").nummer);
        assertTrue(Contacten.zoek(m, "Badkamer Janssens").tekst.contains("Bedoel je Jan Janssens"));
        assertEquals("Ik vind Maes niet in je contacten.", Contacten.zoek(m, "Maes").tekst);
        assertTrue(Contacten.isNummer("+32470123456"));
        assertFalse(Contacten.isNummer("*21*0470#"));
    }

    @Test public void duurInWoorden() {
        assertEquals("1 minuut en 30 seconden", Tekst.duur(90));
        assertEquals("2 uur", Tekst.duur(7200));
    }

    private static Postvak.Bericht wa(String groep, String van, String tekst, long tijd) { return new Postvak.Bericht(Postvak.WHATSAPP, groep, van, tekst, tijd); }

    @Test public void berichtenEenKeerEnOpVolgorde() {
        Postvak v = new Postvak();
        long nu = 100_000_000_000L;
        Postvak.Uur uur = t -> "10:0" + (nu - t) / 60_000;
        assertEquals("Ik vind geen berichten van de laatste dag.", v.lees("", "", nu, uur).tekst);
        v.bij(wa("", "Jan Janssens", "Kom je om 3 uur 😀", nu - 5 * 60_000));
        v.bij(wa("", "Jan Janssens", "Kom je om 3 uur 😀", nu - 5 * 60_000));  // de melding kwam opnieuw
        v.bij(wa("", "Jan Janssens", "Of om 4?", nu - 4 * 60_000));
        v.bij(new Postvak.Bericht(Postvak.SMS, "", "Garage", "Je auto is klaar https://x.be/a", nu - 3 * 60_000));
        v.bij(wa("Familie", "An", "👍", nu - 2 * 60_000));
        v.bij(wa("", "Oud", "te oud", nu - Postvak.HOUD - 1));
        Postvak.Uitslag u = v.lees("", "", nu, uur);
        assertEquals("Je hebt 4 nieuwe berichten.\nWhatsApp van Jan Janssens, om 10:05: Kom je om 3 uur.\nOf om 4?\nSms van Garage, om 10:03: Je auto is klaar een link.\nWhatsApp van An in de groep Familie, om 10:02: alleen een smiley.", u.tekst);
        assertEquals(4, u.aantal);
        assertTrue(v.lees("", "", nu, uur).tekst.startsWith("Er zijn geen nieuwe berichten. Dit was het laatste.\nWhatsApp van An"));
        assertTrue(v.lees("", "Jan", nu, uur).tekst.contains("Of om 4?"));
        assertTrue(v.lees("", "de familie", nu, uur).tekst.contains("van An"));
        assertEquals("Ik vind geen berichten van Piet van de laatste dag.", v.lees("", "Piet", nu, uur).tekst);
        assertFalse(v.lees(Postvak.SMS, "", nu, uur).tekst.contains("An"));
    }

    @Test public void berichtenVerwijderdGezienEnVeel() {
        Postvak v = new Postvak();
        long nu = 100_000_000_000L;
        v.bij(wa("", "Jan", "geheim", nu - 9));
        v.bij(wa("", "Jan", "Dit bericht is verwijderd", nu - 9));
        assertFalse(v.lees("", "", nu, t -> "").tekst.contains("geheim"));
        v.bij(wa("", "Jan", "nieuw", nu - 8));
        v.bij(wa("Club", "Jan", "in de groep", nu - 7));
        v.gezien(Postvak.WHATSAPP, "", "Jan");
        String t = v.lees("", "", nu, x -> "").tekst;
        assertTrue(t.startsWith("Je hebt één nieuw bericht."));
        assertTrue(t.contains("in de groep Club"));
        for (int i = 0; i < 10; i++) v.bij(wa("", "Piet", "nummer " + i, nu - 6 + i));
        t = v.lees("", "", nu + 9, x -> "").tekst;
        assertTrue(t, t.contains("nummer 0") && t.contains("nummer 7") && !t.contains("nummer 8") && t.contains("Er zijn er nog 2"));
        t = v.lees("", "", nu + 9, x -> "").tekst;
        assertTrue(t, t.startsWith("Je hebt 2 nieuwe berichten.") && t.contains("nummer 9"));
        v.leeg();
        assertEquals(0, v.lees("", "", nu, x -> "").aantal);
    }

    @Test public void meldingenVanDeServer() throws Exception {
        org.json.JSONArray l = AppMeldingen.lees(new org.json.JSONArray("[{\"id\":\"taak-1\",\"titel\":\"Herinnering\",\"tekst\":\"Garage\",\"om\":\"2026-12-25T09:00:00+01:00\"},"
                + "{\"id\":\"\",\"titel\":\"x\",\"om\":\"2026-12-25T09:00:00+01:00\"},{\"id\":\"b\",\"titel\":\"x\",\"om\":\"straks\"},7]"));
        assertEquals(1, l.length());
        assertEquals(1798185600000L, l.getJSONObject(0).getLong("ms"));
        assertEquals(0, AppMeldingen.lees(null).length());
        long om = 1798185600000L;
        assertFalse(AppMeldingen.rijp(om, om - 5000));
        assertTrue(AppMeldingen.rijp(om, om - 1000));
        assertTrue(AppMeldingen.rijp(om, om + 3600_000));
        assertFalse(AppMeldingen.rijp(om, om + AppMeldingen.GELDIG));
    }

    @Test public void delenEnDocumentNamen() {
        assertEquals(".pdf", Documenten.extensieVoorMime("application/pdf"));
        assertEquals(".pdf", Documenten.extensieVoorMime("application/pdf; charset=utf-8"));
        assertEquals(".jpg", Documenten.extensieVoorMime("image/jpeg"));
        assertEquals(".docx", Documenten.extensieVoorMime("application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
        assertEquals("", Documenten.extensieVoorMime("application/zip"));

        assertEquals("factuur.pdf", Documenten.schoonDeelNaam("map/factuur.pdf", "application/pdf"));
        assertEquals("factuur.pdf", Documenten.schoonDeelNaam("factuur", "application/pdf"));
        assertEquals("gedeeld.jpg", Documenten.schoonDeelNaam("", "image/jpeg"));
        assertEquals("offerte_Jan.docx", Documenten.schoonDeelNaam("offerte:Jan.docx", ""));

        assertTrue(Documenten.isOndersteund("offerte.pdf", ""));
        assertTrue(Documenten.isOndersteund("bijlage", "image/png"));
        assertFalse(Documenten.isOndersteund("archief.zip", "application/zip"));

        for (String vlag : new String[]{"document", "document_bewaar", "deel", "mappen", "auto"}) {
            assertTrue(vlag, Opdracht.KAN.contains(vlag));
        }
    }

    @Test public void hologramCatalogusEnRotatie() {
        // Verwijderde stijlen en onbekende waarden vallen veilig terug op Tekenfilm
        assertEquals("tekenfilm", HoloCatalogus.schoonModel("aquarel"));
        assertEquals("tekenfilm", HoloCatalogus.schoonModel("strip"));
        assertEquals("tekenfilm", HoloCatalogus.schoonModel(""));
        assertEquals("tekenfilm", HoloCatalogus.schoonModel(null));
        assertFalse(HoloCatalogus.isFotoModel("tekenfilm"));
        assertFalse(HoloCatalogus.isFotoModel("kat"));
        assertEquals("", HoloCatalogus.kiesBeeld("tekenfilm", HoloCatalogus.WERK, List.of(), "", "", 0));
        assertEquals("", HoloCatalogus.kiesBeeld("kat", HoloCatalogus.THUIS, List.of(), "", "", 0));

        // Alle vijf nieuwe modellen zijn bekend als fotomodel
        for (String id : new String[]{"lara", "elena", "nina", "zara", "zora"}) {
            assertTrue(id, HoloCatalogus.isBekend(id));
            assertTrue(id, HoloCatalogus.isFotoModel(id));
        }

        // Zara: outfit + kapsel combinaties én terugval op outfit zonder kapselvariant
        assertEquals("zarahoogstaart", HoloCatalogus.kiesBeeld("zara", HoloCatalogus.WERK, List.of("jumpsuit"), "hoogstaart", "zwart", 0));
        assertEquals("zaracoltruihoogstaart", HoloCatalogus.kiesBeeld("zara", HoloCatalogus.THUIS, List.of("coltrui"), "hoogstaart", "zwart", 0));
        assertEquals("zaraonesiezijstaart", HoloCatalogus.kiesBeeld("zara", HoloCatalogus.NACHT, List.of("onesie"), "zijstaart", "zwart", 0));
        assertEquals("zarablazer", HoloCatalogus.kiesBeeld("zara", HoloCatalogus.WERK, List.of("blazer"), "hoogstaart", "zwart", 0));

        // Zora: jumpsuit + kapsel combinatie
        assertEquals("zorahalfop", HoloCatalogus.kiesBeeld("zora", HoloCatalogus.WERK, List.of("jumpsuit"), "halfop", "zwart", 0));

        // Lara/Elena/Nina: afwijkende haarkleur of kapsel op basisoutfit
        assertEquals("klkoper", HoloCatalogus.kiesBeeld("lara", HoloCatalogus.WERK, List.of("blazer"), "lang", "koper", 0));
        assertEquals("plarabun", HoloCatalogus.kiesBeeld("lara", HoloCatalogus.WERK, List.of("blazer"), "bun", "kastanje", 0));
        assertEquals("pelenakoper", HoloCatalogus.kiesBeeld("elena", HoloCatalogus.WERK, List.of("blazer"), "lang", "koper", 0));
        assertEquals("pninazwart", HoloCatalogus.kiesBeeld("nina", HoloCatalogus.WERK, List.of("blazer"), "lang", "zwart", 0));

        // Dagelijkse rotatie over meerdere gekoppelde outfits
        List<String> werk = List.of("blazer", "jumpsuit", "coltrui");
        assertEquals("zarablazer", HoloCatalogus.kiesBeeld("zara", HoloCatalogus.WERK, werk, "los", "zwart", 0));
        assertEquals("zaravierbasis", HoloCatalogus.kiesBeeld("zara", HoloCatalogus.WERK, werk, "los", "zwart", 1));
        assertEquals("zaracoltrui", HoloCatalogus.kiesBeeld("zara", HoloCatalogus.WERK, werk, "los", "zwart", 2));
        assertEquals("zarablazer", HoloCatalogus.kiesBeeld("zara", HoloCatalogus.WERK, werk, "los", "zwart", 3));

        // Lege of ongeldige outfitlijst valt terug op standaardoutfits van de situatie
        assertEquals("zaraonesie", HoloCatalogus.kiesBeeld("zara", HoloCatalogus.NACHT, List.of("onbekend"), "los", "zwart", 0));

        // Situatie-herkenning: server-waarde krijgt voorrang, anders tijd van de dag
        java.time.LocalDateTime maandagWerk = java.time.LocalDateTime.of(2026, 12, 28, 10, 0);
        java.time.LocalDateTime maandagAvond = java.time.LocalDateTime.of(2026, 12, 28, 19, 30);
        java.time.LocalDateTime nacht = java.time.LocalDateTime.of(2026, 12, 28, 23, 15);
        java.time.LocalDateTime zondag = java.time.LocalDateTime.of(2026, 12, 27, 11, 0);
        assertEquals(HoloCatalogus.WERK, HoloCatalogus.effectieveSituatie("auto", maandagWerk));
        assertEquals(HoloCatalogus.THUIS, HoloCatalogus.effectieveSituatie("", maandagAvond));
        assertEquals(HoloCatalogus.NACHT, HoloCatalogus.effectieveSituatie("auto", nacht));
        assertEquals(HoloCatalogus.THUIS, HoloCatalogus.effectieveSituatie("", zondag));
        assertEquals(HoloCatalogus.NACHT, HoloCatalogus.effectieveSituatie("nacht", maandagWerk));
    }
}
