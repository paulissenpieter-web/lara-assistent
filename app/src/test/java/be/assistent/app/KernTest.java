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
        for (String ja : new String[]{"Ophangen.", "Stop maar", "Oké, tot straks!", "Dag Lara.", "Hang maar op", "Dat was het, bedankt."}) assertTrue(ja, Tekst.isAfscheid(ja));
        for (String nee : new String[]{"Stop de oven om vijf uur", "Welke dag is het?", "Dag van de klant noteren", "Zet melk op de lijst"}) assertFalse(nee, Tekst.isAfscheid(nee));
    }

    @Test public void triggerwoord() {
        assertEquals("hallo lara", Tekst.trigger(" Hallo, Lara! "));
        assertEquals("zet melk op de lijst", Tekst.zonderTrigger("Hallo Lara, zet melk op de lijst", "hallo lara"));
        assertEquals("", Tekst.zonderTrigger("Hallo Lara.", "hallo lara"));
        assertEquals("Hallo Laura belde", Tekst.zonderTrigger("Hallo Laura belde", "hallo lara"));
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

    @Test public void onderbreken() {
        Onderbreker o = new Onderbreker(.004);
        Random r = new Random(2);
        for (int i = 0; i < 400; i++) assertFalse("eigen echo", o.hoor(.01 + r.nextDouble() * .02, 32));
        int nodig = 0;
        while (!o.hoor(.12, 32)) assertTrue(++nodig < 20);
        o = new Onderbreker(.004);
        for (int i = 0; i < 30; i++) o.hoor(.01, 32);
        for (int i = 0; i < 4; i++) assertFalse("een kuch", o.hoor(.2, 32));
        for (int i = 0; i < 30; i++) assertFalse(o.hoor(.01, 32));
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
}
