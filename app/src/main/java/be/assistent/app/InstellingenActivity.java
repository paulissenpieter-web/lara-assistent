package be.assistent.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.tts.Voice;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

/** Instellingen van dit toestel. Dient ook als eerste scherm en als veilige stand na herhaalde fouten. */
public class InstellingenActivity extends Activity {
    private static final int MIC_THUIS = 1, AUTO = 2, ALGEMEEN = 3, LOCATIE = 4, ALTIJD = 5, AGENDA = 6, CONTACTEN = 7, MELDINGEN = 8, DOC_MAP = 9;
    private Keuzes k;
    private Spreker spreker;
    private EditText adres1, adres2, trigger, trigger2;
    private TextView updateStand, vertrekStand, agendaStand, docStand, holoStand;
    private Button auto, altijd, docVerwijder, docWis, holoModel, holoKapsel, holoKleur, holoWerk, holoThuis, holoNacht;
    private Switch thuis, vertrek, agenda, contacten, berichten, beeld, donker;
    private int naarBeeld;  // welke schakelaar op de toestemming wacht: 1 of 2

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        k = new Keuzes(this);
        LinearLayout l = Scherm.kolom(this);
        ScrollView rol = new ScrollView(this);
        rol.addView(l);
        Scherm.binnenRanden(rol);
        setContentView(rol);

        boolean eerste = k.adressen().isEmpty();
        Scherm.tekst(l, eerste ? "Welkom" : "Instellingen van de app", 26);
        if (App.veiligeStand(this)) {
            Scherm.tekst(l, "De app stopte enkele keren na elkaar. Kijk hieronder of er een update is, of probeer gewoon opnieuw. Je gegevens staan veilig op de assistent zelf.", 16);
            Scherm.knop(l, "Opnieuw proberen", () -> { k.zetValpartijen(0); startActivity(new Intent(this, HoofdActivity.class)); finish(); });
            Scherm.knop(l, "Toon de fout", () -> new AlertDialog.Builder(this).setMessage(k.laatsteFout()).setPositiveButton("Sluiten", null).show());
        }

        Scherm.kop(l, "Adres van je assistent");
        Scherm.tekst(l, "Het adres dat je nu in de browser gebruikt. Met het Tailscale-adres (begint met 100.) werkt de app thuis en onderweg. Op de OnePlus 10 Pro zelf is het 127.0.0.1.", 14);
        adres1 = invoer(l, "bv. 100.101.102.103", k.adres(1), true);
        Scherm.tekst(l, "Tweede adres (niet verplicht), als het eerste niet antwoordt", 14);
        adres2 = invoer(l, "bv. 192.168.0.252", k.adres(2), true);
        Scherm.knop(l, eerste ? "Verbinden" : "Adres bewaren", this::bewaarAdres);
        if (eerste) return;

        String prive = k.naam(Keuzes.AURORA), barbara = k.naam(Keuzes.BARBARA);
        Scherm.kop(l, "Stem");
        Scherm.tekst(l, "Kies twee verschillende stemmen, dan hoor je meteen wie er antwoordt.", 14);
        Scherm.knop(l, "Stem van " + prive + " (privé)", () -> kiesStem(Keuzes.AURORA));
        Scherm.knop(l, "Stem van " + barbara + " (online)", () -> kiesStem(Keuzes.BARBARA));

        Scherm.kop(l, "Triggerwoorden");
        Scherm.tekst(l, "Neem telkens twee of meer gewone Nederlandse woorden, zoals \"hallo lara\". Een te kort woord geeft valse starts.", 14);
        Scherm.tekst(l, prive + ", privé op je telefoon", 14);
        trigger = invoer(l, "hallo lara", k.trigger(Keuzes.AURORA), false);
        Scherm.tekst(l, barbara + ", gewoon gesprek online", 14);
        trigger2 = invoer(l, "hallo barbara", k.trigger(Keuzes.BARBARA), false);
        Scherm.knop(l, "Triggerwoorden bewaren", () -> {
            String t = Tekst.trigger(trigger.getText().toString()), t2 = Tekst.trigger(trigger2.getText().toString());
            if (Math.min(t.replace(" ", "").length(), t2.replace(" ", "").length()) < 6) { toon("Kies iets langers, dat geeft minder valse starts."); return; }
            if (Tekst.lijktOp(t, t2)) { toon("Die twee lijken te veel op elkaar. Kies woorden die duidelijk anders klinken."); return; }
            k.zetTrigger(Keuzes.AURORA, t); trigger.setText(t);
            k.zetTrigger(Keuzes.BARBARA, t2); trigger2.setText(t2);
            GesprekDienst.stopLuisteren();
            toon("Bewaard. Zet het luisteren opnieuw aan.");
        });
        thuis = schakel(l, "Altijd luisteren op dit toestel (thuis)", k.thuis(), aan -> { if (aan) vraagMic(MIC_THUIS); else { k.zetThuis(false); GesprekDienst.stopLuisteren(); } });
        Scherm.tekst(l, "Bedoeld voor de OnePlus 10 Pro aan de lader. Alles blijft op het toestel tot je een triggerwoord zegt.", 14);
        Scherm.knop(l, "Vanzelf hervatten na herstart of update", () ->
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        Scherm.tekst(l, "Zet daar \"Weergeven over andere apps\" aan. Anders krijg je een melding waar je op moet tikken.", 14);

        Scherm.kop(l, prive + " in beeld");
        beeld = schakel(l, "Toon haar boven andere apps", k.hologram() && Hologram.mag(this), aan -> { k.zetHologram(aan); if (aan) vraagBeeld(1); });
        donker = schakel(l, "Laat het scherm oplichten als het uit is", k.hologramDonker() && Hologram.mag(this), aan -> { k.zetHologramDonker(aan); if (aan) vraagBeeld(2); });
        holoModel = Scherm.knop(l, "", this::kiesHoloModel);
        holoKapsel = Scherm.knop(l, "", this::kiesHoloKapsel);
        holoKleur = Scherm.knop(l, "", this::kiesHoloKleur);
        holoWerk = Scherm.knop(l, "", () -> kiesHoloOutfits(HoloCatalogus.WERK));
        holoThuis = Scherm.knop(l, "", () -> kiesHoloOutfits(HoloCatalogus.THUIS));
        holoNacht = Scherm.knop(l, "", () -> kiesHoloOutfits(HoloCatalogus.NACHT));
        holoStand = Scherm.tekst(l, "", 14);
        toonHologram();
        Scherm.tekst(l, "Je ziet haar als je een triggerwoord zegt en deze app niet openstaat. Tik op haar om haar te verbergen; het gesprek gaat dan gewoon verder. Haar antwoord hoor je, maar het staat nooit op het scherm. In de auto blijft ze uit beeld. Android vraagt hiervoor \"Weergeven over andere apps\". Daardoor kan ze ook de navigatie openen zonder dat je op een melding tikt.", 14);
        Scherm.knop(l, "Lukt het aanzetten niet?", () -> beperkt("Toon haar boven andere apps"));

        Scherm.kop(l, "Auto");
        auto = Scherm.knop(l, "", this::kiesAuto);
        toonAuto();
        Scherm.tekst(l, "Zodra je telefoon met je auto verbindt, schakelt je assistent automatisch naar Situatie Auto en krijg je een melding. Eén tik en ik luister tot je uitstapt.", 14);
        Scherm.knop(l, "Nu luisteren naar de triggerwoorden", () -> { if (magMic()) GesprekDienst.start(this, GesprekDienst.LUISTER); else vraagMic(ALGEMEEN); });

        Scherm.kop(l, "Meldingen");
        schakel(l, "Meldingen op dit toestel", k.meldingen(), aan -> {
            AppMeldingen.zetAan(this, aan);
            if (aan && !Meldingen.mag(this)) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, MELDINGEN);
        });
        Scherm.tekst(l, "Herinneringen aan taken en timers die je op je pc zette. Ze komen rechtstreeks van je assistent, zonder andere dienst. De app kijkt om het kwartier en telkens als je haar opent. Wat al klaarstaat, komt ook zonder verbinding op tijd.", 14);

        Scherm.kop(l, "Op tijd vertrekken en plaatsen");
        vertrek = schakel(l, "Gebruik mijn locatie op dit toestel", k.vertrek(), aan -> { if (!aan) { Vertrek.zetAan(this, false); toonVertrek(); } else if (!k.vertrek()) vraagLocatie(); });
        Scherm.tekst(l, "Voor de telefoon die je bij je hebt. De app meet om de tien tot dertig minuten waar je bent. Je assistent waarschuwt je zo op tijd voor een afspraak, en onthoudt wanneer je op een bekende plaats aankomt en vertrekt, geen route. Uitzetten kan ook apart in je assistent zelf: bij Agenda en vertrekken, of bij \"Wat ik over je weet\".", 14);
        vertrekStand = Scherm.tekst(l, k.vertrekStand(), 14);
        altijd = Scherm.knop(l, "Locatie altijd toestaan", this::vraagLocatie);

        Scherm.kop(l, "Afspraken");
        agenda = schakel(l, "Afspraken in mijn agenda zetten", Agenda.aan(this), aan -> {
            if (!aan) zetAgenda(false);
            else if (Agenda.mag(this)) zetAgenda(true);
            else requestPermissions(new String[]{Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR}, AGENDA);
        });
        Scherm.tekst(l, "Voor de telefoon met je Google- of Outlook-agenda. Zeg \"nieuwe afspraak\" tegen je assistent; na je ja zet de app ze in de agenda die je kiest. De app geeft je assistent alleen de namen van je agenda's door, en wijzigt niets wat ze niet zelf maakte.", 14);
        agendaStand = Scherm.tekst(l, "", 14);

        Scherm.kop(l, "Bellen naar klanten");
        contacten = schakel(l, "Nummers opzoeken om te bellen", Contacten.aan(this), aan -> {
            if (!aan) k.zetContacten(false);
            else if (Contacten.mag(this)) k.zetContacten(true);
            else requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, CONTACTEN);
        });
        Scherm.tekst(l, "Zeg \"bel deze klant\" of \"bel\" met een naam. De app zoekt het nummer in je contacten en zet het klaar; jij tikt op bellen. Je contactenlijst blijft op deze telefoon. Alleen de naam die ik vind, komt in je gesprek te staan.", 14);

        Scherm.kop(l, "Berichten");
        berichten = schakel(l, "Berichten voorlezen", Berichten.aan(this), aan -> {
            if (!aan) Berichten.zetAan(this, false);
            else if (Berichten.mag(this)) Berichten.zetAan(this, true);
            else vraagBerichten();
        });
        Scherm.tekst(l, "Zeg \"lees mijn berichten voor\" of \"lees de berichten van\" met een naam. Ik lees dan de nieuwe WhatsApp-berichten en sms'en van de laatste dag. Android geeft de app daarvoor toegang tot al je meldingen; ze gebruikt alleen WhatsApp en sms. Je berichten blijven op deze telefoon en worden niet bewaard.", 14);
        Scherm.knop(l, "Lukt het aanzetten niet?", () -> beperkt("Berichten voorlezen"));

        Scherm.kop(l, "Documenten");
        Scherm.tekst(l, "Kies één of meer mappen op dit toestel (bv. Documenten, Downloads, Werk of een Syncthing-map). Ze kan dan PDF, Word, Excel, PowerPoint, ODT, tekstbestanden en foto's zoeken, openen, volledig uitlezen en deadlines herkennen. Je kunt ook vanuit WhatsApp, mail of andere apps bestanden en tekst rechtstreeks sturen via \"Delen naar Lara\".", 14);
        docStand = Scherm.tekst(l, "", 14);
        Scherm.knop(l, "Map toevoegen", () -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, DOC_MAP);
        });
        Scherm.knop(l, "Documentlijst bijwerken", () -> meldDocumenten(true));
        docVerwijder = Scherm.knop(l, "Map verwijderen", this::kiesMapVerwijderen);
        docWis = Scherm.knop(l, "Alle gekozen mappen wissen", () -> {
            Documenten.wisMappen(this);
            toonDocumenten();
            meldDocumenten(true);
        });
        toonDocumenten();

        Scherm.kop(l, "Updates");
        Scherm.tekst(l, "Versie " + BuildConfig.VERSION_NAME, 16);
        updateStand = Scherm.tekst(l, k.updateStand(), 14);
        schakel(l, "Vanzelf bijwerken op wifi", k.zelfBijwerken(), aan -> { k.zetZelfBijwerken(aan); UpdateTaak.plan(this); });
        Scherm.knop(l, "Kijk nu en installeer", () -> {
            if (!getPackageManager().canRequestPackageInstalls()) {
                toon("Sta eerst toe dat deze app updates installeert.");
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                return;
            }
            updateStand.setText("Even kijken…");
            new Thread(() -> { String s = Bijwerker.kijk(getApplicationContext(), true); runOnUiThread(() -> updateStand.setText(s)); }).start();
        });
        Scherm.knop(l, "Terug naar je assistent", this::finish);
    }

    /** Android houdt sommige toestemmingen tegen voor apps die niet uit de Play Store komen. */
    private void beperkt(String schakelaar) {
        new AlertDialog.Builder(this)
                .setMessage("Is de schakelaar in Android grijs, of staat er \"Beperkte instelling\"? Open dan de app-info, tik rechtsboven op de drie puntjes en kies \"Beperkte instellingen toestaan\". Zet daarna \"" + schakelaar + "\" opnieuw aan.")
                .setPositiveButton("Open app-info", (d, w) -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))))
                .setNegativeButton("Sluiten", null).show();
    }

    private void vraagBeeld(int nr) {
        if (Hologram.mag(this)) return;
        naarBeeld = nr;
        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
    }

    private EditText invoer(LinearLayout l, String hint, String waarde, boolean adres) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(waarde);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | (adres ? InputType.TYPE_TEXT_VARIATION_URI : InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
        l.addView(e);
        return e;
    }

    private interface Aan { void zet(boolean aan); }
    private Switch schakel(LinearLayout l, String t, boolean aan, Aan doe) {
        Switch s = new Switch(this);
        s.setText(t);
        s.setTextSize(16);
        s.setChecked(aan);
        s.setMinHeight(Scherm.dp(s, 48));
        s.setOnCheckedChangeListener((v, w) -> doe.zet(w));
        l.addView(s);
        return s;
    }

    private void bewaarAdres() {
        String t1 = adres1.getText().toString(), t2 = adres2.getText().toString();
        String a1 = Adres.maakNet(t1), a2 = Adres.maakNet(t2);
        if (a1 == null || (a2 == null && !t2.trim().isEmpty())) {
            toon("Dat is geen adres van je eigen netwerk of Tailscale. Voorbeeld: 192.168.0.252");
            return;
        }
        k.zetAdres(1, a1);
        k.zetAdres(2, a2);
        startActivity(new Intent(this, HoofdActivity.class));
        finish();
    }

    // --- Stem ---

    private void kiesStem(String wie) {
        if (spreker == null) spreker = new Spreker(this);
        new Thread(() -> {
            List<Voice> er = spreker.stemmen();
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (er.isEmpty()) {
                    toon("Er staat nog geen Nederlandse stem op dit toestel. Kies er een in het volgende scherm.");
                    try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); } catch (RuntimeException e) { /* bestaat niet overal */ }
                    return;
                }
                String[] namen = new String[er.size()];
                int nu = 0;
                for (int i = 0; i < namen.length; i++) {
                    boolean be = er.get(i).getLocale().getCountry().startsWith("BE");
                    namen[i] = "Stem " + (i + 1) + (be ? " (Vlaams)" : " (Nederlands)");
                    if (er.get(i).getName().equals(k.stem(wie))) nu = i;
                }
                new AlertDialog.Builder(this).setTitle("Tik om te beluisteren").setSingleChoiceItems(namen, nu, (d, i) -> {
                    k.zetStem(wie, er.get(i).getName());
                    spreker.wordt(wie);
                    new Thread(() -> spreker.zeg("Hallo, ik ben " + k.naam(wie) + ". Morgen heb je om 9 uur een afspraak.", false, null)).start();
                }).setPositiveButton("Klaar", null).show();
            });
        }).start();
    }

    // --- Hologram ---

    private void toonHologram() {
        if (holoModel == null) return;
        HoloCatalogus.Model m = HoloCatalogus.model(k.gezicht());
        holoModel.setText("Model: " + m.naam());
        if (!m.foto()) {
            holoKapsel.setVisibility(android.view.View.GONE);
            holoKleur.setVisibility(android.view.View.GONE);
            holoWerk.setVisibility(android.view.View.GONE);
            holoThuis.setVisibility(android.view.View.GONE);
            holoNacht.setVisibility(android.view.View.GONE);
            holoStand.setText("Klassieke tekenstijl. Kies Lara, Elena, Nina, Zara of Zora voor fotorealistische outfits per situatie.");
            return;
        }
        HoloCatalogus.Keuze kapsel = m.zoekKapsel(k.kapsel(m.id()));
        HoloCatalogus.Keuze kleur = m.zoekKleur(k.haarkleur(m.id()));
        holoKapsel.setVisibility(m.kapsels().size() > 1 ? android.view.View.VISIBLE : android.view.View.GONE);
        if (kapsel != null) holoKapsel.setText("Kapsel: " + kapsel.naam());
        holoKleur.setVisibility(m.kleuren().size() > 1 ? android.view.View.VISIBLE : android.view.View.GONE);
        if (kleur != null) holoKleur.setText("Haarkleur: " + kleur.naam());
        holoWerk.setVisibility(android.view.View.VISIBLE);
        holoThuis.setVisibility(android.view.View.VISIBLE);
        holoNacht.setVisibility(android.view.View.VISIBLE);
        holoWerk.setText(outfitKnopTekst(m, HoloCatalogus.WERK));
        holoThuis.setText(outfitKnopTekst(m, HoloCatalogus.THUIS));
        holoNacht.setText(outfitKnopTekst(m, HoloCatalogus.NACHT));

        String sit = k.actieveSituatie();
        String vandaagId = HoloCatalogus.kiesOutfitVoorDag(m, k.situatieOutfits(m.id(), sit), sit, java.time.LocalDate.now().toEpochDay());
        HoloCatalogus.Keuze vandaag = m.zoekOutfit(vandaagId);
        holoStand.setText("Nu actief (" + HoloCatalogus.situatieNaam(sit).toLowerCase(java.util.Locale.ROOT) + "): "
                + (vandaag == null ? m.naam() : vandaag.naam())
                + ". Koppel je meerdere outfits aan een situatie, dan wisselt ze elke dag automatisch.");
    }

    private String outfitKnopTekst(HoloCatalogus.Model m, String situatie) {
        List<String> ids = k.situatieOutfits(m.id(), situatie);
        StringBuilder sb = new StringBuilder("Outfits ").append(HoloCatalogus.situatieNaam(situatie)).append(": ");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(", ");
            HoloCatalogus.Keuze o = m.zoekOutfit(ids.get(i));
            sb.append(o == null ? ids.get(i) : o.naam());
        }
        if (ids.size() > 1) sb.append(" (wisselt dagelijks)");
        return sb.toString();
    }

    private void kiesHoloModel() {
        List<HoloCatalogus.Model> alle = HoloCatalogus.alleModellen();
        String[] namen = new String[alle.size()];
        int nu = 0;
        String huidig = k.gezicht();
        for (int i = 0; i < alle.size(); i++) {
            namen[i] = alle.get(i).naam();
            if (alle.get(i).id().equals(huidig)) nu = i;
        }
        new AlertDialog.Builder(this).setTitle("Kies model of stijl").setSingleChoiceItems(namen, nu, (d, i) -> {
            k.zetGezicht(alle.get(i).id());
            toonHologram();
            d.dismiss();
        }).setNegativeButton("Sluiten", null).show();
    }

    private void kiesHoloKapsel() {
        HoloCatalogus.Model m = HoloCatalogus.model(k.gezicht());
        if (m.kapsels().size() < 2) return;
        String[] namen = new String[m.kapsels().size()];
        int nu = 0;
        String huidig = k.kapsel(m.id());
        for (int i = 0; i < m.kapsels().size(); i++) {
            namen[i] = m.kapsels().get(i).naam();
            if (m.kapsels().get(i).id().equals(huidig)) nu = i;
        }
        new AlertDialog.Builder(this).setTitle("Kies kapsel voor " + m.naam()).setSingleChoiceItems(namen, nu, (d, i) -> {
            k.zetKapsel(m.id(), m.kapsels().get(i).id());
            toonHologram();
            d.dismiss();
        }).setNegativeButton("Sluiten", null).show();
    }

    private void kiesHoloKleur() {
        HoloCatalogus.Model m = HoloCatalogus.model(k.gezicht());
        if (m.kleuren().size() < 2) return;
        String[] namen = new String[m.kleuren().size()];
        int nu = 0;
        String huidig = k.haarkleur(m.id());
        for (int i = 0; i < m.kleuren().size(); i++) {
            namen[i] = m.kleuren().get(i).naam();
            if (m.kleuren().get(i).id().equals(huidig)) nu = i;
        }
        new AlertDialog.Builder(this).setTitle("Kies haarkleur voor " + m.naam()).setSingleChoiceItems(namen, nu, (d, i) -> {
            k.zetHaarkleur(m.id(), m.kleuren().get(i).id());
            toonHologram();
            d.dismiss();
        }).setNegativeButton("Sluiten", null).show();
    }

    private void kiesHoloOutfits(String situatie) {
        HoloCatalogus.Model m = HoloCatalogus.model(k.gezicht());
        if (!m.foto() || m.outfits().isEmpty()) return;
        List<String> huidig = k.situatieOutfits(m.id(), situatie);
        String[] namen = new String[m.outfits().size()];
        boolean[] aan = new boolean[m.outfits().size()];
        for (int i = 0; i < m.outfits().size(); i++) {
            namen[i] = m.outfits().get(i).naam();
            aan[i] = huidig.contains(m.outfits().get(i).id());
        }
        new AlertDialog.Builder(this)
                .setTitle("Outfits voor " + HoloCatalogus.situatieNaam(situatie))
                .setMultiChoiceItems(namen, aan, (d, i, v) -> aan[i] = v)
                .setPositiveButton("Bewaren", (d, w) -> {
                    List<String> gekozen = new ArrayList<>();
                    for (int i = 0; i < m.outfits().size(); i++) {
                        if (aan[i]) gekozen.add(m.outfits().get(i).id());
                    }
                    if (gekozen.isEmpty()) {
                        toon("Kies minstens één outfit.");
                        return;
                    }
                    k.zetSituatieOutfits(m.id(), situatie, gekozen);
                    toonHologram();
                })
                .setNegativeButton("Annuleren", null)
                .show();
    }

    // --- Auto ---

    private void toonAuto() { auto.setText(k.auto().isEmpty() ? "Kies je auto" : "Auto: " + k.autoNaam()); }

    @SuppressLint("MissingPermission")
    private void kiesAuto() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED || !magMic()) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS}, AUTO);
            return;
        }
        BluetoothManager m = getSystemService(BluetoothManager.class);
        List<BluetoothDevice> er = new ArrayList<>();
        if (m != null && m.getAdapter() != null && m.getAdapter().isEnabled()) er.addAll(m.getAdapter().getBondedDevices());
        if (er.isEmpty()) { toon("Ik vind geen gekoppelde toestellen. Zet bluetooth aan en koppel eerst je auto."); return; }
        String[] namen = new String[er.size() + 1];
        for (int i = 0; i < er.size(); i++) namen[i] = er.get(i).getName() == null ? er.get(i).getAddress() : er.get(i).getName();
        namen[er.size()] = "Geen auto";
        new AlertDialog.Builder(this).setTitle("Welk toestel is je auto?").setItems(namen, (d, i) -> {
            if (i == er.size()) k.zetAuto("", ""); else k.zetAuto(er.get(i).getAddress(), namen[i]);
            toonAuto();
        }).show();
    }

    // --- Op tijd vertrekken ---

    private void toonVertrek() {
        if (vertrekStand == null) return;
        vertrekStand.setText(k.vertrekStand());
        altijd.setVisibility(k.vertrek() && !Vertrek.magAltijd(this) ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    /** Android vraagt dit in twee stappen: eerst de locatie, daarna apart "Altijd toestaan". */
    private void vraagLocatie() {
        if (!Vertrek.magLocatie(this)) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS}, LOCATIE);
        } else if (!Vertrek.magAltijd(this)) {
            new AlertDialog.Builder(this).setMessage("Kies in het volgende scherm \"Altijd toestaan\". Anders kan ik je locatie niet meten als de app dicht is.")
                    .setPositiveButton("Verder", (d, w) -> requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, ALTIJD))
                    .setOnCancelListener(d -> naAltijd()).show();
        } else {
            Vertrek.zetAan(this, true);
            toonVertrek();
            if (!getSystemService(NotificationManager.class).areNotificationsEnabled()) toon("Zet ook de meldingen van deze app aan, anders zie je de waarschuwing niet.");
        }
    }

    /** Zonder "Altijd toestaan" kijkt de app enkel als je haar opent. Dat zeggen we, en de schakelaar blijft aan. */
    private void naAltijd() {
        if (!k.vertrek()) Vertrek.zetAan(this, true); else VertrekTaak.start(this);
        toonVertrek();
        if (!Vertrek.magAltijd(this)) toon("Ik kijk nu enkel als de app openstaat. Voor waarschuwingen vanzelf is \"Altijd toestaan\" nodig.");
    }

    // --- Afspraken ---

    private void zetAgenda(boolean aan) {
        k.zetAgenda(aan);
        AgendaTaak.plan(this);
        agendaStand.setText(aan ? "Even kijken welke agenda's er zijn…" : "");
        new Thread(() -> {
            String s;
            try {
                k.zetAgendasGemeld("?");  // altijd opnieuw melden
                Agenda.meld(getApplicationContext(), new Server(getApplicationContext()));
                int n = aan ? Agenda.lijst(getApplicationContext()).length() : 0;
                s = !aan ? "" : n == 0 ? "Ik vind geen agenda waarin ik mag schrijven. Zet je Google- of Outlook-account eerst op deze telefoon, met de agenda erbij."
                        : n + (n == 1 ? " agenda" : " agenda's") + " gevonden. Geef ze bij Instellingen van je assistent een naam die je vlot uitspreekt.";
            } catch (java.io.IOException e) {
                s = "Niet gelukt: " + ("Niet gevonden".equals(e.getMessage()) ? "werk eerst je assistent zelf bij." : e.getMessage());
            } catch (org.json.JSONException e) { s = "Niet gelukt."; }
            String t = s;
            runOnUiThread(() -> agendaStand.setText(t));
        }).start();
    }

    // --- Berichten ---

    /** Je kiest dit zelf in een scherm van Android. Kom je terug, dan zien we in onResume of het aanstaat. */
    private void vraagBerichten() {
        new Keuzes(this).zetBerichten(true);
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, Berichten.wie(this).flattenToString()));
        } catch (RuntimeException e) { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
    }

    // --- Documenten ---

    private void toonDocumenten() {
        if (docStand == null) return;
        org.json.JSONArray lijst = Documenten.mappen(this);
        if (lijst.length() == 0) {
            docStand.setText("Nog geen mappen gekozen.");
            if (docVerwijder != null) docVerwijder.setVisibility(android.view.View.GONE);
            if (docWis != null) docWis.setVisibility(android.view.View.GONE);
            return;
        }
        StringBuilder sb = new StringBuilder("Gekozen mappen (").append(lijst.length()).append("): ");
        for (int i = 0; i < lijst.length(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(Documenten.mapNaam(this, lijst.optString(i)));
        }
        docStand.setText(sb.toString());
        if (docVerwijder != null) docVerwijder.setVisibility(android.view.View.VISIBLE);
        if (docWis != null) docWis.setVisibility(android.view.View.VISIBLE);
    }

    private void kiesMapVerwijderen() {
        org.json.JSONArray lijst = Documenten.mappen(this);
        if (lijst.length() == 0) return;
        String[] namen = new String[lijst.length()];
        for (int i = 0; i < lijst.length(); i++) namen[i] = Documenten.mapNaam(this, lijst.optString(i));
        new AlertDialog.Builder(this).setTitle("Welke map verwijderen?").setItems(namen, (d, i) -> {
            if (Documenten.verwijderMap(this, lijst.optString(i))) {
                toonDocumenten();
                meldDocumenten(true);
            }
        }).setNegativeButton("Annuleren", null).show();
    }

    private void meldDocumenten(boolean altijd) {
        if (docStand != null) docStand.setText("Even de documentlijst bijwerken…");
        new Thread(() -> {
            String s;
            try {
                int n = Documenten.meld(getApplicationContext(), new Server(getApplicationContext()), altijd);
                s = n == 0 ? "Geen ondersteunde documenten gevonden in je gekozen mappen." : n + (n == 1 ? " document" : " documenten") + " bekend bij je assistent.";
            } catch (java.io.IOException e) {
                s = "Bijwerken lukte niet: " + (e.getMessage() == null ? "geen verbinding." : e.getMessage());
            }
            String tekst = s;
            runOnUiThread(() -> { if (!isDestroyed() && docStand != null) docStand.setText(tekst); });
        }).start();
    }

    @Override protected void onActivityResult(int nr, int uitslag, Intent i) {
        super.onActivityResult(nr, uitslag, i);
        if (nr == DOC_MAP && uitslag == RESULT_OK && i != null && i.getData() != null) {
            Documenten.voegMapToe(this, i.getData());
            toonDocumenten();
            meldDocumenten(true);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        toonHologram();
        toonVertrek();
        toonDocumenten();
        if (naarBeeld > 0) {
            int nr = naarBeeld;
            naarBeeld = 0;
            if (!Hologram.mag(this)) { (nr == 1 ? beeld : donker).setChecked(false); toon("Zonder die toestemming kan ik niet boven andere apps verschijnen."); }
        }
        if (berichten == null || !k.berichten()) return;
        if (Berichten.mag(this)) { berichten.setChecked(true); Berichten.zetAan(this, true); }
        else berichten.setChecked(false);
    }

    // --- Toestemmingen ---

    private boolean magMic() { return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED; }
    private void vraagMic(int nr) {
        if (magMic()) { naMic(nr); return; }
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS}, nr);
    }
    private void naMic(int nr) {
        if (nr == MIC_THUIS) k.zetThuis(true);
        GesprekDienst.start(this, GesprekDienst.LUISTER);
    }

    @Override public void onRequestPermissionsResult(int nr, String[] w, int[] u) {
        super.onRequestPermissionsResult(nr, w, u);
        if (nr == LOCATIE || nr == ALTIJD) {
            if (nr == ALTIJD) naAltijd();
            else if (Vertrek.magLocatie(this)) vraagLocatie();
            else { vertrek.setChecked(false); toon("Zonder je exacte locatie lukt dit niet."); }
        } else if (nr == MELDINGEN) {
            if (!Meldingen.mag(this)) toon("Sta de meldingen van deze app toe in Android, anders zie je niets.");
        } else if (nr == AGENDA) {
            if (Agenda.mag(this)) zetAgenda(true);
            else { agenda.setChecked(false); toon("Zonder die toestemming kan ik niets in je agenda zetten."); }
        } else if (nr == CONTACTEN) {
            if (Contacten.mag(this)) k.zetContacten(true);
            else { contacten.setChecked(false); toon("Zonder die toestemming kan ik geen nummers opzoeken."); }
        } else if (nr == AUTO) {
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED && magMic()) kiesAuto();
            else toon("Zonder die toestemmingen werkt de auto-modus niet.");
        } else if (magMic()) naMic(nr);
        else { if (nr == MIC_THUIS) thuis.setChecked(false); toon("Zonder microfoon kan ik niet luisteren."); }
    }

    private void toon(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    @Override protected void onDestroy() { if (spreker != null) spreker.sluit(); super.onDestroy(); }
}
