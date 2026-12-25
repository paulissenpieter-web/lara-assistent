package be.assistent.app;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.IBinder;
import android.os.PowerManager;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Houdt de microfoon open, ook met het scherm uit, en wacht op het triggerwoord: thuis of in de auto.
 */
public class GesprekDienst extends Service {
    static final String LUISTER = "be.assistent.LUISTER", AUTO = "be.assistent.AUTO",
            STOP = "be.assistent.STOP", PRAAT = "be.assistent.PRAAT";
    private static final double BLIJF = 30_000;  // zolang ze in beeld is, luistert ze zo lang naar stilte
    private static final double KORT = 6000;     // niet in beeld, bijvoorbeeld in de auto
    private static final int VOORAF_NEE = 160;  // 5 seconden: "nee, karnemelk" wordt pas herkend als je zin af is
    private static final int DOOF_NA = 15;  // seconden zonder geluid van Android
    private static final int GROET_NA = 1500;  // milliseconden stilte na de piep
    private static final int VOORAF = 40;  // stukjes van 32 ms, samen 1,3 seconde

    private static final String LUISTERT = "Ik luister", SCHRIJFT = "Ik schrijf op wat je zei…", DENKT = "Ik denk na…";

    private static volatile GesprekDienst huidig;
    /** De pagina gebruikt zelf even de microfoon. */
    static volatile boolean pauze;
    static volatile String toestand = "", gezegd = "", antwoord = "";
    /** Met wie je nu praat: Keuzes.AURORA of Keuzes.BARBARA. */
    static volatile String wie = Keuzes.AURORA;
    /** Waar het gesprek staat: "" (geen gesprek), "luister", "denk" of "spreek". */
    private static volatile String fase = "";
    /** De microfoonknop op Home vroeg een gesprek met deze naam. */
    private static volatile String praatVraag;
    private static volatile boolean zwijg;  // de pagina leest niet voor

    private volatile boolean afgebroken;    // weggeklikt, of "stop" terwijl ze luisterde
    private volatile boolean tik;           // knop uitgeduwd terwijl ze praat of nadenkt
    private volatile boolean alleenKnop;    // na dit gesprek niet op het triggerwoord blijven wachten
    private long sinds;                     // System.nanoTime van de laatste echte zin of het laatste antwoord
    private long onderbrokenOp;
    private String vraagTekst = "", deel = "";

    private volatile boolean luister, auto, weg;
    private volatile boolean doof, herstart;
    private Thread werker;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private Keuzes keuzes;
    private Server server;
    private Spreker spreker;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private PowerManager.WakeLock wakker;

    static boolean luistert() { GesprekDienst d = huidig; return d != null && d.luister; }
    /** De dienst draait, maar Android geeft haar geen geluid. */
    static boolean isDoof() { GesprekDienst d = huidig; return d != null && d.doof; }
    static boolean isBezig() { return !gezegd.isEmpty(); }

    /** De pagina, zolang ze op het scherm staat. Ze toont hetzelfde gesprek, waar het ook begon. */
    interface Meekijker extends Spreker.Volger {
        /** 'klaar' betekent dat het antwoord bewaard is: de pagina kan het ophalen. */
        void gesprek(String fase, String wie, String vraag, String deel, boolean klaar, String fout);
        void niveau(double luid);
    }
    static volatile Meekijker meekijker;

    /** De microfoonknop op Home: hetzelfde gesprek als na het triggerwoord. Alleen vanuit een zichtbaar scherm. */
    static void praat(Context c, String met, boolean hardop) {
        if (!fase.isEmpty()) return;
        zwijg = !hardop;
        praatVraag = Keuzes.kent(met) ? met : Keuzes.AURORA;
        start(c, PRAAT);
    }

    /** De knop uitduwen is hetzelfde als "stop": praat ze, dan zwijgt ze en luistert ze. Luistert ze, dan is het gesprek voorbij. */
    static void knopUit() {
        GesprekDienst d = huidig;
        praatVraag = null;
        if (d == null) return;
        if (fase.equals("denk") || fase.equals("spreek")) d.tik = true; else d.afgebroken = true;
    }

    /** Haar wegklikken: het gesprek is voorbij, ze wacht weer op het triggerwoord. */
    static void klikWeg() { GesprekDienst d = huidig; praatVraag = null; if (d != null) d.afgebroken = true; }

    /** De pagina kwam net in beeld. */
    static void meldNu() { GesprekDienst d = huidig; if (d != null) d.meld(false, ""); }

    private void meld(boolean klaar, String fout) {
        Meekijker m = meekijker;
        if (m != null) m.gesprek(fase, wie, vraagTekst, deel, klaar, fout);
        if (klaar) vraagTekst = deel = "";
    }

    private long niveauOp;
    private void niveau(double n) {
        Meekijker m = meekijker;
        long nu = System.nanoTime();
        if (m == null || nu - niveauOp < 60_000_000L) return;
        niveauOp = nu;
        m.niveau(n);
    }

    /** Alleen aanroepen vanuit een zichtbaar scherm: anders krijgt de dienst van Android geen microfoon. */
    static void start(Context c, String wat) { c.startForegroundService(new Intent(c, GesprekDienst.class).setAction(wat)); }
    static void stopLuisteren() { GesprekDienst d = huidig; if (d != null) d.luister = d.auto = false; }
    static void autoWeg() { GesprekDienst d = huidig; if (d != null && d.auto) { d.auto = false; if (!d.keuzes.thuis()) d.luister = false; } }

    /** Leest een waarschuwing voor tijdens de rit, maar nooit door een gesprek of telefoontje heen. */
    static void zegInAuto(String tekst) {
        GesprekDienst d = huidig;
        if (d == null || !d.auto || !d.luister || isBezig() || tekst.isEmpty() || d.audio.getMode() != AudioManager.MODE_NORMAL) return;
        d.pool.execute(() -> {
            AudioFocusRequest f = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).build();
            if (d.audio.requestAudioFocus(f) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return;
            if (isBezig() || d.spreker.zeg(tekst, false, () -> d.audio.abandonAudioFocusRequest(f)) != null) d.audio.abandonAudioFocusRequest(f);
        });
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        keuzes = new Keuzes(this);
        server = new Server(this);
        spreker = new Spreker(this);
        // Staat de pagina open, dan beweegt het gezicht op Home ook mee met "Hallo Aurora".
        spreker.volger = new Spreker.Volger() {
            @Override public void zin(String t) { Spreker.Volger v = meekijker; if (v != null) v.zin(t); Hologram.VOLGER.zin(t); }
            @Override public void woord(int plaats) { Spreker.Volger v = meekijker; if (v != null) v.woord(plaats); Hologram.VOLGER.woord(plaats); }
            @Override public void stil() { Spreker.Volger v = meekijker; if (v != null) v.stil(); Hologram.VOLGER.stil(); }
        };
        audio = getSystemService(AudioManager.class);
        wakker = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "assistent:gesprek");
    }

    @Override public int onStartCommand(Intent i, int vlaggen, int id) {
        String wat = i == null || i.getAction() == null ? "" : i.getAction();
        if (wat.equals(STOP)) { luister = auto = false; if (werker == null) stopSelf(); return START_NOT_STICKY; }
        try {
            startForeground(App.NR_GESPREK, melding("Starten…"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } catch (RuntimeException e) {  // geen toestemming, of gestart vanuit de achtergrond
            Meldingen.vraagStart(this, "Tik om " + keuzes.naam() + " te laten luisteren");
            if (werker == null) stopSelf();
            return START_NOT_STICKY;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { stopSelf(); return START_NOT_STICKY; }
        getSystemService(NotificationManager.class).cancel(App.NR_VRAAG);
        if (doof) herstart = true;  // nu met een scherm of een tik erbij: open de microfoon opnieuw
        if (wat.equals(PRAAT) && !luister) luister = alleenKnop = true;
        if (wat.equals(LUISTER)) { luister = true; alleenKnop = false; }
        if (wat.equals(AUTO)) { luister = auto = true; alleenKnop = false; }
        if (werker == null) {
            huidig = this;
            werker = new Thread(this::werk, "gesprek");
            werker.start();
        }
        return START_NOT_STICKY;
    }

    private void werk() {
        wakker.acquire();
        try {
            while (!weg && luister) {
                try {
                    luisterLus();
                } catch (IOException e) {
                    zet(e.getMessage());
                    if (praatVraag != null) { praatVraag = null; meld(false, e.getMessage()); if (alleenKnop) luister = false; }
                    // Bijvoorbeeld een telefoongesprek dat de microfoon gebruikt: straks stil opnieuw proberen.
                    for (int i = 0; i < 15 && luister && !weg; i++) Thread.sleep(1000);
                }
            }
        } catch (InterruptedException e) {
            // de dienst stopt
        } finally {
            toestand = gezegd = antwoord = "";
            alleenKnop = false;
            fase = "";
            meld(true, "");
            wakker.release();
            getMainExecutor().execute(() -> {
                werker = null;
                // Kwam er net nog een opdracht binnen, begin dan opnieuw.
                if (!weg && luister) { werker = new Thread(this::werk, "gesprek"); werker.start(); }
                else { huidig = null; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); }
            });
        }
    }

    // --- Wachten op het triggerwoord ---

    private void luisterLus() throws IOException, InterruptedException {
        String aurora = keuzes.trigger(Keuzes.AURORA), barbara = keuzes.trigger(Keuzes.BARBARA), wacht = "Ik wacht op " + keuzes.triggers();
        doof = herstart = false;
        zet("De triggerwoorden worden geladen…");
        Microfoon mic = null;
        try (Trigger trigger = new Trigger(this, aurora, barbara)) {
            mic = new Microfoon(this, false);
            Stem poort = new Stem(.0015, 1.8), stem = new Stem();
            ArrayDeque<short[]> vooraf = new ArrayDeque<>();
            List<short[]> uiting = new ArrayList<>();
            double stil = 0;
            boolean actief = false;
            int teller = 0, gedempt = 0;
            zet(wacht);
            while (luister && !weg && !herstart) {
                short[] s = mic.volgende();
                if (s == null) throw new IOException("De microfoon viel weg.");
                if (++teller % 31 == 0) {  // elke seconde
                    gedempt = !pauze && audio.getMode() == AudioManager.MODE_NORMAL && mic.gedempt() ? gedempt + 1 : 0;
                    if (gedempt == 0 && doof) { doof = false; getSystemService(NotificationManager.class).cancel(App.NR_VRAAG); zet(wacht); }
                    if (gedempt == DOOF_NA) {
                        doof = true;
                        zet("Ik hoor niets. Open de app even.");
                        Meldingen.vraagStart(this, "Android geeft me geen geluid. Tik om weer naar " + keuzes.triggers() + " te luisteren");
                    }
                }
                String met = praatVraag;
                if (met != null) {
                    praatVraag = null;
                    pauze = false;
                    wie = met;
                    actief = false;
                    trigger.opnieuw();
                    naTrigger(mic, stem, trigger, null);
                    uiting.clear(); vooraf.clear();
                    mic.leeg();
                    if (alleenKnop) { luister = false; break; }
                    zet(wacht);
                    continue;
                }
                if (alleenKnop) { luister = false; break; }  // de knop was alweer uit
                if (pauze) { actief = false; uiting.clear(); vooraf.clear(); trigger.opnieuw(); continue; }
                double luid = Stem.niveau(s, s.length);
                stem.hoor(luid, Microfoon.MS);
                boolean iets = poort.hoor(luid, Microfoon.MS), raak;
                if (!actief) {
                    // In stilte rekent de herkenner niet: dat spaart de batterij.
                    vooraf.add(s);
                    if (vooraf.size() > 16) vooraf.poll();
                    if (!iets) continue;
                    actief = true; stil = 0; raak = false;
                    uiting.clear(); uiting.addAll(vooraf); vooraf.clear();
                    for (short[] v : uiting) raak |= trigger.hoor(v);
                } else {
                    uiting.add(s);
                    if (uiting.size() > 470) uiting.remove(0);  // 15 seconden
                    raak = trigger.hoor(s);
                    stil = iets ? 0 : stil + Microfoon.MS;
                    if (!raak && stil > 900) { raak = trigger.rondAf(); actief = false; }
                }
                if (!raak) continue;
                actief = false;
                trigger.opnieuw();
                wie = gehoord(trigger);
                zwijg = false;
                naTrigger(mic, stem, trigger, new ArrayList<>(uiting));
                uiting.clear();
                mic.leeg();
                zet(wacht);
            }
        } finally {
            if (mic != null) mic.sluit();
        }
    }

    private static String gehoord(Trigger t) { return t.welk() == 0 ? Keuzes.AURORA : Keuzes.BARBARA; }

    /** Zonder 'uiting' begon het gesprek met de knop: dan is er geen begroeting nodig. */
    private void naTrigger(Microfoon mic, Stem stem, Trigger trigger, List<short[]> uiting) throws InterruptedException {
        afgebroken = tik = onderbroken = false;
        vraagTekst = deel = antwoord = "";
        sinds = System.nanoTime();
        boolean knop = uiting == null;
        vraagFocus();
        if (!auto) Hologram.begin(this);  // tijdens de rit leidt ze af en staat ze voor de navigatie
        try {
            server.maakSpraakKlaar();
            List<short[]> opname = null;
            // "Hallo Lara, nieuw gesprek" in een adem: het triggerwoord wordt al herkend terwijl je verder praat.
            boolean inEenAdem = false;
            double na = trigger.sindsEinde();
            for (int i = 0; !knop && i < 10 && !(inEenAdem = stem.stemIn(uiting, na - 100) >= 96); i++) {  // nog 0,3 seconde meeluisteren
                short[] s = mic.volgende();
                if (s == null) break;
                uiting.add(s);
                na += Microfoon.MS;
            }
            if (inEenAdem) {
                // Neem verder op, vanaf het triggerwoord. Wat ervoor gezegd werd, hoort er niet bij.
                int vanaf = uiting.size() - (int) Math.ceil((na + trigger.duur() + 200) / Microfoon.MS);
                List<short[]> begin = new ArrayList<>(uiting.subList(Math.max(0, vanaf), uiting.size()));
                zet(LUISTERT);
                opname = Opname.neem(mic, stem, begin, 6000, Opname.STILTE, () -> !gestopt(), () -> false, this::niveau, vroeg());
                if (opname == null) return;
            }
            boolean groet = opname == null && !knop, stilaan = false;  // alleen "hallo Aurora": laat horen dat ze er is
            while (!gestopt()) {
                if (groet) {
                    groet = false;
                    piep(ToneGenerator.TONE_PROP_ACK);
                    mic.leeg();
                    zet(LUISTERT);
                    // Praat je na de piep meteen verder, dan zwijgt ze.
                    opname = Opname.neem(mic, stem, null, GROET_NA, Opname.STILTE, () -> !gestopt(), () -> false, this::niveau, vroeg());
                    if (opname == null) groet(mic);
                    if (gestopt()) return;
                }
                if (opname == null) {
                    // Was het maar lawaai, dan luistert ze stil verder en loopt de tijd gewoon door.
                    if (!stilaan) { piep(ToneGenerator.TONE_PROP_ACK); mic.leeg(); }
                    zet(LUISTERT);
                    double wacht = wachttijd();
                    opname = wacht < 500 ? null : Opname.neem(mic, stem, null, wacht, wachtOpVerslag() ? Opname.STILTE_VERSLAG : Opname.STILTE, () -> !gestopt(), () -> false, this::niveau, vroeg());
                    if (opname == null) { if (!afgebroken) piep(ToneGenerator.TONE_PROP_NACK); return; }
                }
                einde = false;
                List<short[]> nee = beurt(mic, stem, opname, trigger, inEenAdem);
                inEenAdem = false;
                stilaan = nietsGehoord;
                if (!nietsGehoord) sinds = System.nanoTime();
                if (einde) return;
                if (alleenNaam) { alleenNaam = false; groet(mic); }
                opname = null;
                if (nee != null) {  // "nee, karnemelk" terwijl ze praatte: dat is je volgende zin
                    zet(LUISTERT);
                    opname = Opname.neem(mic, stem, nee, 6000, 900, () -> !gestopt(), () -> false, this::niveau, vroeg());
                }
            }
        } finally {
            fase = vraagTekst = deel = "";
            meld(true, "");
            Hologram.einde();
            gezegd = "";
            spreker.stop();
            laatFocus();
        }
    }

    /** Hoelang het nu nog stil mag blijven. */
    private double wachttijd() {
        double over = Hologram.teZien() ? BLIJF - (System.nanoTime() - sinds) / 1e6 : KORT;
        return wachtOpVerslag() ? Math.max(15_000, over) : over;
    }

    /** Zegt dat ze luistert, en wacht tot dat uitgesproken is. Zonder stem blijft het bij de piep. */
    private void groet(Microfoon mic) throws InterruptedException {
        spreker.wordt(wie);
        zet("Ja, ik luister");
        if (gestopt() || spreker.zeg("Ja, ik luister.", false, null) != null) return;
        for (double ms = 0; spreker.spreekt() && !gestopt() && ms < 6000; ms += Microfoon.MS) if (mic.volgende() == null) break;
        spreker.stop();
        mic.leeg();
    }

    // --- Een beurt: verstaan, vragen, antwoorden ---

    private boolean einde, alleenNaam, nietsGehoord;

    /** Werd de knop uitgeduwd terwijl ze praatte of nadacht? */
    private boolean neemTik() { boolean t = tik; tik = false; return t; }

    /** Zeg je "nee" terwijl ze praat, dan geeft dit het begin van je verbetering terug. */
    private List<short[]> beurt(Microfoon mic, Stem stem, List<short[]> opname, Trigger trigger, boolean metTrigger) throws InterruptedException {
        long woord = System.nanoTime() - (long) (stem.stilMs() * 1e6);  // toen klonk het laatste woord
        nietsGehoord = false;
        tik = false;
        try {
            vraagTekst = deel = "";
            zet(SCHRIJFT);
            gezegd = "…";
            VroegVerstaan v = vroeg;
            vroeg = null;
            Future<Server.Verstaan> verstaan = v != null && v.lopend != null ? v.lopend : pool.submit(() -> server.versta(Wav.maak(opname), null));
            wacht(mic, null, verstaan);
            if (gestopt() || neemTik()) return null;
            String gehoord = verstaan.get().tekst.trim(), tekst = wiePraat(gehoord, metTrigger);
            alleenNaam = tekst.isEmpty() && !gehoord.isEmpty();
            viaCloud = verstaan.get().cloud;
            if (tekst.isEmpty()) { gezegd = ""; nietsGehoord = !alleenNaam; return null; }
            gezegd = tekst;
            // Dezelfde "stop" als waarmee je haar net onderbrak. Een nieuwe "stop" terwijl ze luistert, sluit het gesprek.
            if (Tekst.isStop(tekst) && onderbroken && woord - onderbrokenOp < 1_500_000_000L) {  // zwijgen en luisteren, het gesprek blijft open
                onderbroken = false;
                gezegd = "";
                return null;
            }
            if (Tekst.isStop(tekst) || Tekst.isAfscheid(tekst, keuzes.naam(Keuzes.AURORA), keuzes.naam(Keuzes.BARBARA))) {
                einde = true;
                return null;
            }
            vraagTekst = tekst;
            zet(DENKT);
            String nummer = UUID.randomUUID().toString(), met = wie;
            Future<Server.Antwoord> vraag = pool.submit(() -> metOpdracht(metAgenda(server.zeg(tekst, nummer, met))));
            Stroom stroom = new Stroom();
            pool.execute(() -> server.volg(nummer, stroom, () -> !vraag.isDone()));
            List<short[]> nieuw = wacht(mic, null, vraag, zwijg ? null : stroom);
            if (nieuw != null || gestopt() || neemTik()) { if (!vraag.isDone()) server.stop(nummer); return nieuw; }
            if (!vraag.isDone()) {
                gezegd = tekst;
                nieuw = leesStroom(mic, stem, stroom, vraag, trigger);
                if (!vraag.isDone()) server.stop(nummer);  // onderbroken
                meet(nummer, woord);
                return nieuw;
            }
            Server.Antwoord a = vraag.get();
            if (a.gestopt) return null;
            volgOp(a);
            antwoord = a.tekst;
            gezegd = tekst;
            onderbroken = false;
            meld(true, "");
            nieuw = leesVoor(mic, stem, a.tekst, trigger);
            meet(nummer, woord);
            if (a.opdracht != null && nieuw == null && !onderbroken && !weg && !afgebroken) {
                // Navigatie en telefoon hebben het geluid nodig: dit gesprek stopt hier.
                a.opdracht.start();
                einde = true;
            }
            return nieuw;
        } catch (ExecutionException e) {
            spreker.wordt(wie);
            String fout = e.getCause() instanceof Server.Fout ? e.getCause().getMessage() : "De verbinding met de assistent viel weg.";
            antwoord = fout;
            meld(true, fout);
            return leesVoor(mic, stem, fout, trigger);
        }
    }

    /** Haalt het triggerwoord weg en onthoudt met wie je praat. */
    private String wiePraat(String tekst, boolean metTrigger) {
        String aurora = keuzes.trigger(Keuzes.AURORA), barbara = keuzes.trigger(Keuzes.BARBARA);
        if (metTrigger) {
            if (wie.equals(Keuzes.BARBARA) && Tekst.tochAurora(tekst, aurora, barbara)) wie = Keuzes.AURORA;
            return Tekst.naTrigger(tekst, keuzes.trigger(wie));
        }
        for (String w : new String[]{Keuzes.AURORA, Keuzes.BARBARA}) {
            String rest = Tekst.zonderTrigger(tekst, keuzes.trigger(w));
            if (rest.equals(tekst)) continue;
            wie = w;
            return rest;
        }
        return tekst;
    }

    /** Het antwoord klinkt met de stem van wie het geeft. Daarna praat je verder met wie de assistent zegt. */
    private void volgOp(Server.Antwoord a) {
        spreker.wordt(a.wie.isEmpty() ? wie : a.wie);
        if (Keuzes.kent(a.modus)) wie = a.modus;
    }

    /** Gaat het over een afspraak, dan zetten we ze eerst in de agenda. Zo zeg je pas dat het gelukt is als dat zo is. */
    private Server.Antwoord metAgenda(Server.Antwoord a) {
        if (!a.overAgenda()) return a;
        try {
            String uitslag = Agenda.werk(this, server);
            return uitslag.isEmpty() ? a : zelfde(new Server.Antwoord(uitslag, false, false), a);
        } catch (IOException e) { return a; }  // de taak probeert het binnen een kwartier opnieuw
    }

    private static Server.Antwoord zelfde(Server.Antwoord nieuw, Server.Antwoord a) { nieuw.wie = a.wie; nieuw.modus = a.modus; return nieuw; }

    /** Voert uit wat de assistent aan deze telefoon vroeg. Een timer start meteen, een ander scherm pas na het voorlezen. */
    private Server.Antwoord metOpdracht(Server.Antwoord a) {
        if (a.opdrachten == null || a.gestopt) return a;
        Opdracht o = new Opdracht(this, server);
        String t = o.doeAlles(a.opdrachten);
        Server.Antwoord uit = zelfde(new Server.Antwoord((t.isEmpty() ? a.tekst : t) + o.hint(), false, false), a);
        if (o.wacht()) uit.opdracht = o;
        return uit;
    }

    private boolean onderbroken;
    private VroegVerstaan vroeg;
    private boolean viaCloud = true;

    /** Bij elke beurt: de server zet zich klaar terwijl jij nog spreekt. */
    private Opname.Vroeg vroeg() {
        server.maakSpraakKlaar();
        return vroeg = wachtOpVerslag() ? null : new VroegVerstaan();
    }

    /** Stuurt een zin al door bij een korte stilte. Hoogstens één keer per opname, want Groq staat er 100 per dag toe. */
    private final class VroegVerstaan implements Opname.Vroeg {
        private boolean gebruikt;
        private Server.Verzoek verzoek;
        Future<Server.Verstaan> lopend;

        @Override public double na() { return viaCloud ? 900 : 700; }
        @Override public void stuur(List<short[]> tot) {
            if (gebruikt) return;
            gebruikt = true;
            Server.Verzoek v = verzoek = new Server.Verzoek();
            lopend = pool.submit(() -> server.versta(Wav.maak(tot), v));
        }
        @Override public void verder() {
            if (lopend == null) return;
            lopend = null;
            Server.Verzoek v = verzoek;
            pool.execute(v::breekAf);  // geen netwerk op de lijn die de microfoon leest
        }
        @Override public boolean af() {
            if (lopend == null || !lopend.isDone()) return false;
            try { return lopend.get().klaar; } catch (ExecutionException | InterruptedException e) { return false; }
        }
    }

    private void meet(String nummer, long woord) {
        long begon = spreker.begon();
        if (begon > woord) pool.execute(() -> server.meet(nummer, (begon - woord) / 1e9));
    }

    /** De server vroeg net om een verslag in te spreken: dan mag je langer nadenken. */
    private static boolean wachtOpVerslag() { return antwoord.startsWith("Vertel maar"); }

    private boolean gestopt() { return weg || !luister || afgebroken; }

    /** Wacht op de server. Met 'stem' erbij stopt het wachten als er opnieuw gesproken wordt. */
    private List<short[]> wacht(Microfoon mic, Stem stem, Future<?> op) throws InterruptedException { return wacht(mic, stem, op, null); }

    /** Met 'stroom' erbij stopt het wachten ook zodra er een eerste zin is. */
    private List<short[]> wacht(Microfoon mic, Stem stem, Future<?> op, Stroom stroom) throws InterruptedException {
        ArrayDeque<short[]> vooraf = new ArrayDeque<>();
        double tijd = 0;
        if (stem != null) stem.opnieuw();
        while (!op.isDone() && !gestopt() && !tik && (stroom == null || !stroom.heeftZin())) {
            short[] s = mic.volgende();
            if (s == null) { Thread.sleep(100); continue; }
            tijd += Microfoon.MS;
            if (tijd > 4000) { tijd = 0; piep(ToneGenerator.TONE_PROP_BEEP); }  // zo hoor je dat hij nog bezig is
            vooraf.add(s);
            if (vooraf.size() > VOORAF) vooraf.poll();
            if (stem == null) continue;
            stem.hoor(Stem.niveau(s, s.length), Microfoon.MS);
            if (stem.reeksMs() > 600) return new ArrayList<>(vooraf);
        }
        return null;
    }

    private List<short[]> leesVoor(Microfoon mic, Stem stem, String tekst, Trigger trigger) throws InterruptedException {
        if (zwijg) return null;
        zetSpreekt();
        String fout = spreker.zeg(tekst, false, null);
        if (fout != null) { antwoord = tekst + "\n\n" + fout; piep(ToneGenerator.TONE_PROP_NACK); return null; }
        try { return luisterMee(mic, stem, trigger, null); }
        catch (ExecutionException e) { throw new IllegalStateException(e); }  // kan niet zonder stroom
    }

    private void zetSpreekt() {
        zet("Ik spreek. Zeg " + keuzes.triggers() + ", stop of nee om te onderbreken.");
    }

    /** Leest voor terwijl het antwoord nog gemaakt wordt. */
    private List<short[]> leesStroom(Microfoon mic, Stem stem, Stroom stroom, Future<Server.Antwoord> vraag, Trigger trigger) throws InterruptedException, ExecutionException {
        spreker.wordt(Keuzes.AURORA);  // alleen antwoorden van het model op de telefoon komen zin per zin
        if (spreker.open(false) != null) {  // geen stem: wacht op het hele antwoord en meld het zoals altijd
            wacht(mic, null, vraag);
            if (gestopt()) return null;
            volgOp(vraag.get());
            antwoord = vraag.get().tekst;
            return leesVoor(mic, stem, antwoord, trigger);
        }
        zetSpreekt();
        boolean[] af = {false};
        return luisterMee(mic, stem, trigger, () -> {
            if (af[0]) return;
            if (!vraag.isDone()) {
                String z = stroom.nieuw();
                if (!z.isEmpty()) { antwoord = deel = stroom.deel(); meld(false, ""); spreker.voeg(Tekst.zinnen(z)); }
                return;
            }
            af[0] = true;
            Server.Antwoord a = vraag.get();
            if (a.gestopt) { spreker.stop(); return; }
            volgOp(a);
            antwoord = a.tekst;
            meld(true, "");
            String rest = stroom.rest(a.tekst);
            if (rest == null) { spreker.open(false); rest = a.tekst; }  // het werd toch een ander antwoord
            spreker.voeg(Tekst.zinnen(rest));
            spreker.sluitAf();
        });
    }

    private interface Aanvullen { void doe() throws ExecutionException, InterruptedException; }

    /** Luistert mee terwijl er gesproken wordt. Geeft het begin van je zin terug als je onderbreekt. */
    private List<short[]> luisterMee(Microfoon mic, Stem stem, Trigger trigger, Aanvullen vul) throws InterruptedException, ExecutionException {
        mic.leeg();
        ArrayDeque<short[]> vooraf = new ArrayDeque<>();
        trigger.beginSpreken();
        while (spreker.spreekt() && !gestopt()) {
            if (neemTik()) { spreker.stop(); onderbroken = true; onderbrokenOp = System.nanoTime(); return null; }
            if (vul != null) vul.doe();
            short[] s = mic.volgende();
            if (s == null) { Thread.sleep(50); continue; }
            vooraf.add(s);
            if (vooraf.size() > VOORAF_NEE) vooraf.poll();
            boolean raak = trigger.hoorTijdensSpreken(s);
            String kort = trigger.kort();
            if (raak && (kort.isEmpty() || !Tekst.zegtZelf(antwoord, kort) && trigger.echtGezegd(antwoord))) {
                spreker.stop();
                if (kort.isEmpty()) wie = gehoord(trigger);
                onderbroken = true;
                onderbrokenOp = System.nanoTime();
                if (!kort.equals("nee")) return null;
                // Vanaf "nee": wat ervoor klonk, was haar eigen stem.
                List<short[]> alles = new ArrayList<>(vooraf);
                int stukken = (int) Math.ceil((trigger.sindsKort() + 300) / Microfoon.MS);
                return new ArrayList<>(alles.subList(Math.max(0, alles.size() - stukken), alles.size()));
            }
        }
        spreker.stop();
        mic.leeg();
        return null;
    }

    // --- Geluid en melding ---

    private void piep(int toon) {
        pool.execute(() -> {
            ToneGenerator g = null;
            try {
                g = new ToneGenerator(AudioManager.STREAM_MUSIC, 45);
                g.startTone(toon, 150);
                Thread.sleep(250);
            } catch (RuntimeException | InterruptedException e) { /* dan zonder piep */
            } finally { if (g != null) g.release(); }
        });
    }

    private void vraagFocus() {
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setOnAudioFocusChangeListener(v -> {
                    // Een echt telefoongesprek gaat voor.
                    if (v == AudioManager.AUDIOFOCUS_LOSS || v == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) { spreker.stop(); }
                }).build();
        audio.requestAudioFocus(focus);
    }

    private void laatFocus() { if (focus != null) audio.abandonAudioFocusRequest(focus); focus = null; }

    private void zet(String t) {
        toestand = t;
        if (t.equals(LUISTERT)) { vraagTekst = deel = ""; fase = "luister"; Hologram.fase(fase); meld(false, ""); }
        else if (t.equals(SCHRIJFT) || t.equals(DENKT)) { fase = "denk"; Hologram.fase(fase); meld(false, ""); }
        else if (t.startsWith("Ik spreek")) { fase = "spreek"; meld(false, ""); }
        getSystemService(NotificationManager.class).notify(App.NR_GESPREK, melding(t));
    }

    private Notification melding(String tekst) {
        Intent stop = new Intent(this, GesprekDienst.class).setAction(STOP);
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, HoofdActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, App.LUISTER).setSmallIcon(R.drawable.melding)
                .setContentTitle(keuzes.naam()).setContentText(tekst)
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).setContentIntent(open)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .addAction(new Notification.Action.Builder(null, "Stop met luisteren",
                        PendingIntent.getService(this, 4, stop, PendingIntent.FLAG_IMMUTABLE)).build())
                .build();
    }

    @Override public void onDestroy() {
        weg = true;
        luister = auto = false;
        if (huidig == this) huidig = null;
        if (werker != null) werker.interrupt();
        pool.shutdown();
        spreker.sluit();
        super.onDestroy();
    }
}
