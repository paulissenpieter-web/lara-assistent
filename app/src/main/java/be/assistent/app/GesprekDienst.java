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
 * Houdt de microfoon open, ook met het scherm uit. Twee standen:
 * bellen (een doorlopend gesprek) en luisteren (wachten op het triggerwoord, thuis of in de auto).
 */
public class GesprekDienst extends Service {
    static final String BEL = "be.assistent.BEL", LUISTER = "be.assistent.LUISTER", AUTO = "be.assistent.AUTO",
            OPHANGEN = "be.assistent.OPHANGEN", STOP = "be.assistent.STOP";
    private static final int VOORAF = 40;  // stukjes van 32 ms, samen 1,3 seconde

    private static volatile GesprekDienst huidig;
    /** De pagina gebruikt zelf even de microfoon. */
    static volatile boolean pauze;
    static volatile String toestand = "", gezegd = "", antwoord = "";
    /** Met wie je nu praat: Keuzes.AURORA of Keuzes.BARBARA. */
    static volatile String wie = Keuzes.AURORA;

    private volatile boolean bel, luister, auto, weg;
    private volatile String belMet = Keuzes.AURORA;
    private Thread werker;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private Keuzes keuzes;
    private Server server;
    private Spreker spreker;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private PowerManager.WakeLock wakker;

    static boolean isAanHetBellen() { GesprekDienst d = huidig; return d != null && d.bel; }
    static boolean luistert() { GesprekDienst d = huidig; return d != null && d.luister; }
    static boolean isBezig() { return isAanHetBellen() || !gezegd.isEmpty(); }

    /** Alleen aanroepen vanuit een zichtbaar scherm: anders krijgt de dienst van Android geen microfoon. */
    static void start(Context c, String wat) { start(c, wat, null); }
    static void start(Context c, String wat, String met) { c.startForegroundService(new Intent(c, GesprekDienst.class).setAction(wat).putExtra("wie", met)); }
    static void hangOp() { GesprekDienst d = huidig; if (d != null) d.bel = false; }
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
        audio = getSystemService(AudioManager.class);
        wakker = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "assistent:gesprek");
    }

    @Override public int onStartCommand(Intent i, int vlaggen, int id) {
        String wat = i == null || i.getAction() == null ? "" : i.getAction();
        if (wat.equals(OPHANGEN)) { bel = false; if (werker == null) stopSelf(); return START_NOT_STICKY; }
        if (wat.equals(STOP)) { bel = luister = auto = false; if (werker == null) stopSelf(); return START_NOT_STICKY; }
        try {
            startForeground(App.NR_GESPREK, melding("Starten…", wat.equals(BEL)), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } catch (RuntimeException e) {  // geen toestemming, of gestart vanuit de achtergrond
            Meldingen.vraagStart(this, "Tik om " + keuzes.naam() + " te laten luisteren");
            if (werker == null) stopSelf();
            return START_NOT_STICKY;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { stopSelf(); return START_NOT_STICKY; }
        getSystemService(NotificationManager.class).cancel(App.NR_VRAAG);
        if (wat.equals(BEL) && !bel) {
            String met = i.getStringExtra("wie");
            belMet = Keuzes.kent(met) ? met : keuzes.belWie();
            bel = true;
        }
        if (wat.equals(LUISTER)) luister = true;
        if (wat.equals(AUTO)) luister = auto = true;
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
            while (!weg && (bel || luister)) {
                try {
                    if (bel) belLus(); else luisterLus();
                } catch (IOException e) {
                    zet(e.getMessage());
                    // Bijvoorbeeld een telefoongesprek dat de microfoon gebruikt: straks stil opnieuw proberen.
                    for (int i = 0; i < 15 && luister && !bel && !weg; i++) Thread.sleep(1000);
                }
            }
        } catch (InterruptedException e) {
            // de dienst stopt
        } finally {
            toestand = gezegd = antwoord = "";
            wakker.release();
            getMainExecutor().execute(() -> {
                werker = null;
                // Kwam er net nog een opdracht binnen, begin dan opnieuw.
                if (!weg && (bel || luister)) { werker = new Thread(this::werk, "gesprek"); werker.start(); }
                else { huidig = null; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); }
            });
        }
    }

    // --- Bellen ---

    private void belLus() throws InterruptedException {
        wie = belMet;
        vraagFocus(true);
        audio.setMode(AudioManager.MODE_IN_COMMUNICATION);
        kiesToestel();
        Microfoon mic = null;
        try {
            mic = new Microfoon(this, true);
            Stem stem = new Stem();
            zet("Verbinden…");
            if (server.zoek() == null) throw new IOException("Ik krijg geen verbinding met de assistent thuis.");
            server.maakSpraakKlaar();
            List<short[]> begin = null;
            String fout = spreek("Dag, met " + keuzes.naam(wie) + ". Zeg het maar.", true);
            if (fout != null) { antwoord = fout; zet(fout); Thread.sleep(3000); }
            wachtOpStem(mic);
            long laatst = System.currentTimeMillis();
            while (bel && !weg) {
                zet("Ik luister");
                List<short[]> opname = Opname.neem(mic, stem, begin, 30_000, wachtOpVerslag() ? Opname.STILTE_VERSLAG : 1100, () -> bel && !weg, () -> false, null, vroeg());
                begin = null;
                if (!bel || weg) break;
                if (opname == null) {
                    if (System.currentTimeMillis() - laatst > 180_000) { spreek("Ik hang op. Tot straks.", true); wachtOpStem(mic); break; }
                    continue;
                }
                begin = beurt(mic, stem, opname, null, false);
                laatst = System.currentTimeMillis();
            }
        } catch (IOException e) {
            zet(e.getMessage());
            antwoord = e.getMessage();
            if (spreek(e.getMessage(), true) != null) Thread.sleep(4000);
            else wachtOpStem(mic);
        } finally {
            bel = false;
            gezegd = "";
            spreker.stop();
            if (mic != null) mic.sluit();
            audio.clearCommunicationDevice();
            audio.setMode(AudioManager.MODE_NORMAL);
            laatFocus();
        }
    }

    // --- Wachten op het triggerwoord ---

    private void luisterLus() throws IOException, InterruptedException {
        String aurora = keuzes.trigger(Keuzes.AURORA), barbara = keuzes.trigger(Keuzes.BARBARA), wacht = "Ik wacht op " + keuzes.triggers();
        zet("De triggerwoorden worden geladen…");
        Microfoon mic = null;
        try (Trigger trigger = new Trigger(this, aurora, barbara)) {
            mic = new Microfoon(this, false);
            Stem poort = new Stem(.0015, 1.8), stem = new Stem();
            ArrayDeque<short[]> vooraf = new ArrayDeque<>();
            List<short[]> uiting = new ArrayList<>();
            double stil = 0;
            boolean actief = false;
            zet(wacht);
            while (luister && !bel && !weg) {
                short[] s = mic.volgende();
                if (s == null) throw new IOException("De microfoon viel weg.");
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

    private void naTrigger(Microfoon mic, Stem stem, Trigger trigger, List<short[]> uiting) throws InterruptedException {
        vraagFocus(false);
        try {
            server.maakSpraakKlaar();
            List<short[]> opname = null;
            // "Hallo Lara, nieuw gesprek" in een adem: het triggerwoord wordt al herkend terwijl je verder praat.
            boolean inEenAdem = false;
            double na = trigger.sindsEinde();
            for (int i = 0; i < 10 && !(inEenAdem = stem.stemIn(uiting, na - 100) >= 96); i++) {  // nog 0,3 seconde meeluisteren
                short[] s = mic.volgende();
                if (s == null) break;
                uiting.add(s);
                na += Microfoon.MS;
            }
            if (inEenAdem) {
                // Neem verder op, vanaf het triggerwoord. Wat ervoor gezegd werd, hoort er niet bij.
                int vanaf = uiting.size() - (int) Math.ceil((na + trigger.duur() + 200) / Microfoon.MS);
                List<short[]> begin = new ArrayList<>(uiting.subList(Math.max(0, vanaf), uiting.size()));
                zet("Ik luister");
                opname = Opname.neem(mic, stem, begin, 6000, Opname.STILTE, () -> luister && !bel && !weg, () -> false, null, vroeg());
                if (opname == null) return;
            }
            while (luister && !bel && !weg) {
                if (opname == null) {
                    piep(ToneGenerator.TONE_PROP_ACK);
                    mic.leeg();
                    zet("Ik luister");
                    opname = Opname.neem(mic, stem, null, wachtOpVerslag() ? 15_000 : 6000, wachtOpVerslag() ? Opname.STILTE_VERSLAG : Opname.STILTE, () -> luister && !bel && !weg, () -> false, null, vroeg());
                    if (opname == null) { piep(ToneGenerator.TONE_PROP_NACK); return; }
                }
                einde = false;
                beurt(mic, stem, opname, trigger, inEenAdem);
                inEenAdem = false;
                if (einde) return;
                opname = null;
            }
        } finally {
            gezegd = "";
            spreker.stop();
            laatFocus();
        }
    }

    // --- Een beurt: verstaan, vragen, antwoorden ---

    private boolean einde;

    /** Bij bellen (trigger null) kun je er gewoon door praten; dan geeft dit het begin van je nieuwe zin terug. */
    private List<short[]> beurt(Microfoon mic, Stem stem, List<short[]> opname, Trigger trigger, boolean metTrigger) throws InterruptedException {
        boolean vlot = vlot();
        long woord = System.nanoTime() - (long) (stem.stilMs() * 1e6);  // toen klonk het laatste woord
        try {
            zet("Ik schrijf op wat je zei…");
            gezegd = "…";
            VroegVerstaan v = vroeg;
            vroeg = null;
            Future<Server.Verstaan> verstaan = v != null && v.lopend != null ? v.lopend : pool.submit(() -> server.versta(Wav.maak(opname), vlot, null));
            wacht(mic, null, verstaan);
            if (gestopt(trigger)) return null;
            String tekst = wiePraat(verstaan.get().tekst.trim(), metTrigger, trigger == null);
            viaCloud = verstaan.get().cloud;
            if (tekst.isEmpty()) { gezegd = ""; return null; }
            gezegd = tekst;
            if (Tekst.isAfscheid(tekst, keuzes.naam(Keuzes.AURORA), keuzes.naam(Keuzes.BARBARA))) {
                einde = true;
                if (trigger == null) { spreek("Tot straks!", true); wachtOpStem(mic); bel = false; }
                return null;
            }
            zet("Ik denk na…");
            String nummer = UUID.randomUUID().toString(), met = wie;
            Future<Server.Antwoord> vraag = pool.submit(() -> metOpdracht(metAgenda(server.zeg(tekst, nummer, met, vlot && met.equals(Keuzes.BARBARA)))));
            Stroom stroom = new Stroom();
            pool.execute(() -> server.volg(nummer, stroom, () -> !vraag.isDone()));
            List<short[]> nieuw = wacht(mic, trigger == null ? stem : null, vraag, stroom);
            if (nieuw != null || gestopt(trigger)) { server.stop(nummer); return nieuw; }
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
            nieuw = leesVoor(mic, stem, a.tekst, trigger);
            meet(nummer, woord);
            if (a.opdracht != null && nieuw == null && !onderbroken && !weg) {
                // Navigatie en telefoon hebben het geluid nodig: dit gesprek stopt hier.
                a.opdracht.start();
                einde = true;
                bel = false;
            }
            return nieuw;
        } catch (ExecutionException e) {
            spreker.wordt(wie);
            String fout = e.getCause() instanceof Server.Fout ? e.getCause().getMessage() : "De verbinding met de assistent viel weg.";
            antwoord = fout;
            return leesVoor(mic, stem, fout, trigger);
        }
    }

    /** Haalt het triggerwoord weg en onthoudt met wie je praat. */
    private String wiePraat(String tekst, boolean metTrigger, boolean aanHetBellen) {
        String aurora = keuzes.trigger(Keuzes.AURORA), barbara = keuzes.trigger(Keuzes.BARBARA);
        if (metTrigger) {
            if (wie.equals(Keuzes.BARBARA) && Tekst.tochAurora(tekst, aurora, barbara)) wie = Keuzes.AURORA;
            return Tekst.naTrigger(tekst, keuzes.trigger(wie));
        }
        for (String w : new String[]{Keuzes.AURORA, Keuzes.BARBARA}) {
            String rest = Tekst.zonderTrigger(tekst, keuzes.trigger(w));
            if (rest.equals(tekst)) continue;
            wie = w;
            // Zeg je tijdens het bellen alleen "hallo Aurora", dan stelt ze zich even voor.
            return rest.isEmpty() && aanHetBellen ? "Hallo " + keuzes.naam(w) : rest;
        }
        return tekst;
    }

    /** Het antwoord klinkt met de stem van wie het geeft. Daarna praat je verder met wie de assistent zegt. */
    private void volgOp(Server.Antwoord a) {
        spreker.wordt(a.wie.isEmpty() ? wie : a.wie);
        if (Keuzes.kent(a.modus)) wie = a.modus;
    }

    /** Je stem mag altijd online omgezet worden als je zo koos, maar alleen bij Barbara. */
    private boolean vlot() { return keuzes.vlot() && wie.equals(Keuzes.BARBARA); }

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
        return vroeg = wachtOpVerslag() ? null : new VroegVerstaan(vlot());
    }

    /** Stuurt een zin al door bij een korte stilte. Hoogstens één keer per opname, want Groq staat er 100 per dag toe. */
    private final class VroegVerstaan implements Opname.Vroeg {
        private final boolean vlot;
        private boolean gebruikt;
        private Server.Verzoek verzoek;
        Future<Server.Verstaan> lopend;
        VroegVerstaan(boolean vlot) { this.vlot = vlot; }

        @Override public double na() { return viaCloud ? 900 : 700; }
        @Override public void stuur(List<short[]> tot) {
            if (gebruikt) return;
            gebruikt = true;
            Server.Verzoek v = verzoek = new Server.Verzoek();
            lopend = pool.submit(() -> server.versta(Wav.maak(tot), vlot, v));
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

    private boolean gestopt(Trigger trigger) { return weg || (trigger == null ? !bel : !luister || bel); }

    /** Wacht op de server. Met 'stem' erbij stopt het wachten als er opnieuw gesproken wordt. */
    private List<short[]> wacht(Microfoon mic, Stem stem, Future<?> op) throws InterruptedException { return wacht(mic, stem, op, null); }

    /** Met 'stroom' erbij stopt het wachten ook zodra er een eerste zin is. */
    private List<short[]> wacht(Microfoon mic, Stem stem, Future<?> op, Stroom stroom) throws InterruptedException {
        ArrayDeque<short[]> vooraf = new ArrayDeque<>();
        double tijd = 0;
        if (stem != null) stem.opnieuw();
        while (!op.isDone() && !weg && (bel || luister) && (stroom == null || !stroom.heeftZin())) {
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
        zetSpreekt(trigger);
        String fout = spreker.zeg(tekst, trigger == null, null);
        if (fout != null) { antwoord = tekst + "\n\n" + fout; piep(ToneGenerator.TONE_PROP_NACK); return null; }
        try { return luisterMee(mic, stem, trigger, null); }
        catch (ExecutionException e) { throw new IllegalStateException(e); }  // kan niet zonder stroom
    }

    private void zetSpreekt(Trigger trigger) {
        zet(trigger == null ? "Ik spreek. Praat gerust door mij heen." : "Ik spreek. Zeg " + keuzes.triggers() + " om te onderbreken.");
    }

    /** Leest voor terwijl het antwoord nog gemaakt wordt. */
    private List<short[]> leesStroom(Microfoon mic, Stem stem, Stroom stroom, Future<Server.Antwoord> vraag, Trigger trigger) throws InterruptedException, ExecutionException {
        spreker.wordt(Keuzes.AURORA);  // alleen antwoorden van het model op de telefoon komen zin per zin
        if (spreker.open(trigger == null) != null) {  // geen stem: wacht op het hele antwoord en meld het zoals altijd
            wacht(mic, null, vraag);
            if (gestopt(trigger)) return null;
            volgOp(vraag.get());
            antwoord = vraag.get().tekst;
            return leesVoor(mic, stem, antwoord, trigger);
        }
        zetSpreekt(trigger);
        boolean[] af = {false};
        return luisterMee(mic, stem, trigger, () -> {
            if (af[0]) return;
            if (!vraag.isDone()) {
                String z = stroom.nieuw();
                if (!z.isEmpty()) { antwoord = stroom.deel(); spreker.voeg(Tekst.zinnen(z)); }
                return;
            }
            af[0] = true;
            Server.Antwoord a = vraag.get();
            if (a.gestopt) { spreker.stop(); return; }
            volgOp(a);
            antwoord = a.tekst;
            String rest = stroom.rest(a.tekst);
            if (rest == null) { spreker.open(trigger == null); rest = a.tekst; }  // het werd toch een ander antwoord
            spreker.voeg(Tekst.zinnen(rest));
            spreker.sluitAf();
        });
    }

    private interface Aanvullen { void doe() throws ExecutionException, InterruptedException; }

    /** Luistert mee terwijl er gesproken wordt. Geeft het begin van je zin terug als je onderbreekt. */
    private List<short[]> luisterMee(Microfoon mic, Stem stem, Trigger trigger, Aanvullen vul) throws InterruptedException, ExecutionException {
        mic.leeg();
        Onderbreker o = new Onderbreker(stem.ruis());
        ArrayDeque<short[]> vooraf = new ArrayDeque<>();
        if (trigger != null) trigger.opnieuw();
        while (spreker.spreekt() && !gestopt(trigger)) {
            if (vul != null) vul.doe();
            short[] s = mic.volgende();
            if (s == null) { Thread.sleep(50); continue; }
            vooraf.add(s);
            if (vooraf.size() > VOORAF) vooraf.poll();
            if (trigger != null ? trigger.hoor(s) : o.hoor(Stem.niveau(s, s.length), Microfoon.MS)) {
                spreker.stop();
                if (trigger != null) wie = gehoord(trigger);
                onderbroken = true;
                return trigger != null ? null : new ArrayList<>(vooraf);
            }
        }
        spreker.stop();
        mic.leeg();
        return null;
    }

    private String spreek(String tekst, boolean alsGesprek) { spreker.wordt(wie); return spreker.zeg(tekst, alsGesprek, null); }

    private void wachtOpStem(Microfoon mic) throws InterruptedException {
        long tot = System.currentTimeMillis() + 15_000;
        while (spreker.spreekt() && !weg && System.currentTimeMillis() < tot) Thread.sleep(40);
        if (mic != null) mic.leeg();
    }

    // --- Geluid en melding ---

    private void piep(int toon) {
        pool.execute(() -> {
            ToneGenerator g = null;
            try {
                g = new ToneGenerator(bel ? AudioManager.STREAM_VOICE_CALL : AudioManager.STREAM_MUSIC, 45);
                g.startTone(toon, 150);
                Thread.sleep(250);
            } catch (RuntimeException | InterruptedException e) { /* dan zonder piep */
            } finally { if (g != null) g.release(); }
        });
    }

    private void vraagFocus(boolean gesprek) {
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(gesprek ? AudioAttributes.USAGE_VOICE_COMMUNICATION : AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setOnAudioFocusChangeListener(v -> {
                    // Een echt telefoongesprek gaat voor.
                    if (v == AudioManager.AUDIOFOCUS_LOSS || v == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) { spreker.stop(); if (gesprek) bel = false; }
                }).build();
        audio.requestAudioFocus(focus);
    }

    private void laatFocus() { if (focus != null) audio.abandonAudioFocusRequest(focus); focus = null; }

    /** Bellen gaat via de auto of een headset als die er is, anders via de luidspreker. */
    private void kiesToestel() throws InterruptedException {
        AudioDeviceInfo keuze = null;
        int beste = -1;
        int[] volgorde = {AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_SCO};
        for (AudioDeviceInfo d : audio.getAvailableCommunicationDevices())
            for (int i = 0; i < volgorde.length; i++) if (d.getType() == volgorde[i] && i > beste) { beste = i; keuze = d; }
        if (keuze == null || !audio.setCommunicationDevice(keuze)) return;
        for (int i = 0; i < 40; i++) {
            AudioDeviceInfo nu = audio.getCommunicationDevice();
            if (nu != null && nu.getId() == keuze.getId()) return;
            Thread.sleep(100);
        }
    }

    private void zet(String t) {
        toestand = t;
        getSystemService(NotificationManager.class).notify(App.NR_GESPREK, melding(t, bel));
    }

    private Notification melding(String tekst, boolean bellen) {
        Intent stop = new Intent(this, GesprekDienst.class).setAction(bellen ? OPHANGEN : STOP);
        PendingIntent open = PendingIntent.getActivity(this, bellen ? 1 : 0, new Intent(this, bellen ? BelActivity.class : HoofdActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, App.LUISTER).setSmallIcon(R.drawable.melding)
                .setContentTitle(bellen ? "In gesprek met " + keuzes.naam(wie) : keuzes.naam()).setContentText(tekst)
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).setContentIntent(open)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .addAction(new Notification.Action.Builder(null, bellen ? "Ophangen" : "Stop met luisteren",
                        PendingIntent.getService(this, bellen ? 3 : 4, stop, PendingIntent.FLAG_IMMUTABLE)).build())
                .build();
    }

    @Override public void onDestroy() {
        weg = true;
        bel = luister = auto = false;
        if (huidig == this) huidig = null;
        if (werker != null) werker.interrupt();
        pool.shutdown();
        spreker.sluit();
        super.onDestroy();
    }
}
