package be.assistent.app;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gegevensgestuurde catalogus van alle hologrammodellen, kapsels, haarkleuren en outfits.
 * Nieuwe modellen, kledingstukken of combinaties toevoegen vraagt enkel een regel hieronder
 * plus het bijbehorende .webp-bestand in assets/hologram/modellen/.
 */
final class HoloCatalogus {
    static final String WERK = "werk", THUIS = "thuis", NACHT = "nacht";
    static final List<String> SITUATIES = List.of(WERK, THUIS, NACHT);
    static final String STANDAARD_MODEL = "tekenfilm";

    record Keuze(String id, String naam, String beeld) {}

    record Model(
            String id,
            String naam,
            String basisBeeld,
            boolean foto,
            List<Keuze> outfits,
            List<Keuze> kapsels,
            List<Keuze> kleuren,
            Map<String, String> combinaties,
            List<String> standaardWerk,
            List<String> standaardThuis,
            List<String> standaardNacht
    ) {
        List<String> standaardVoor(String situatie) {
            if (WERK.equals(situatie)) return standaardWerk;
            if (NACHT.equals(situatie)) return standaardNacht;
            return standaardThuis;
        }

        Keuze zoekOutfit(String id) { return zoek(outfits, id); }
        Keuze zoekKapsel(String id) { return zoek(kapsels, id); }
        Keuze zoekKleur(String id) { return zoek(kleuren, id); }

        String standaardKapsel() { return kapsels.isEmpty() ? "" : kapsels.get(0).id(); }
        String standaardKleur() { return kleuren.isEmpty() ? "" : kleuren.get(0).id(); }

        private static Keuze zoek(List<Keuze> lijst, String id) {
            if (id != null) {
                for (Keuze k : lijst) if (k.id().equals(id)) return k;
            }
            return lijst.isEmpty() ? null : lijst.get(0);
        }
    }

    private static final Map<String, Model> MODELLEN = bouwModellen();
    private static final List<Model> ALLE = List.copyOf(MODELLEN.values());

    private HoloCatalogus() {}

    private static Map<String, Model> bouwModellen() {
        Map<String, Model> m = new LinkedHashMap<>();

        voegToe(m, new Model(
                "lara", "Lara", "flarablazer", true,
                List.of(
                        new Keuze("blazer", "Blazer", "flarablazer"),
                        new Keuze("blouse", "Blouse", "flarablouse"),
                        new Keuze("coltrui", "Coltrui", "flaracoltrui"),
                        new Keuze("spijker", "Spijkerjas", "jeans"),
                        new Keuze("tshirt", "T-shirt", "laratshirt"),
                        new Keuze("onesie", "Onesie", "laraonesie")
                ),
                List.of(
                        new Keuze("lang", "Los haar", "flarablazer"),
                        new Keuze("bun", "Dot / bun", "plarabun")
                ),
                List.of(
                        new Keuze("kastanje", "Kastanjebruin", "flarablazer"),
                        new Keuze("zwart", "Zwart", "klzwart"),
                        new Keuze("koper", "Koper", "klkoper")
                ),
                Map.of(),
                List.of("blazer", "blouse"),
                List.of("coltrui", "spijker", "tshirt"),
                List.of("onesie")
        ));

        voegToe(m, new Model(
                "elena", "Elena", "felenablazer", true,
                List.of(
                        new Keuze("blazer", "Blazer", "felenablazer"),
                        new Keuze("coltrui", "Coltrui", "pelenacoltrui"),
                        new Keuze("spijker", "Spijkerjas", "pelenaspijker"),
                        new Keuze("tshirt", "T-shirt", "elenatshirt"),
                        new Keuze("onesie", "Onesie", "elenaonesie")
                ),
                List.of(
                        new Keuze("lang", "Los haar", "felenablazer"),
                        new Keuze("staart", "Paardenstaart", "elenastaart"),
                        new Keuze("bun", "Dot / bun", "pelenabun")
                ),
                List.of(
                        new Keuze("blond", "Blond", "felenablazer"),
                        new Keuze("koper", "Koper", "pelenakoper")
                ),
                Map.of(),
                List.of("blazer"),
                List.of("coltrui", "spijker", "tshirt"),
                List.of("onesie")
        ));

        voegToe(m, new Model(
                "nina", "Nina", "fninablazer", true,
                List.of(
                        new Keuze("blazer", "Blazer", "fninablazer"),
                        new Keuze("coltrui", "Coltrui", "pninacoltrui"),
                        new Keuze("spijker", "Spijkerjas", "pninaspijker"),
                        new Keuze("tshirt", "T-shirt", "ninatshirt"),
                        new Keuze("onesie", "Onesie", "ninaonesie")
                ),
                List.of(
                        new Keuze("lang", "Los haar", "fninablazer"),
                        new Keuze("staart", "Paardenstaart", "ninastaart"),
                        new Keuze("bun", "Dot / bun", "pninabun")
                ),
                List.of(
                        new Keuze("goudblond", "Goudblond", "fninablazer"),
                        new Keuze("zwart", "Zwart", "pninazwart")
                ),
                Map.of(),
                List.of("blazer"),
                List.of("coltrui", "spijker", "tshirt"),
                List.of("onesie")
        ));

        voegToe(m, new Model(
                "zara", "Zara", "zaravierbasis", true,
                List.of(
                        new Keuze("jumpsuit", "Jumpsuit", "zaravierbasis"),
                        new Keuze("blazer", "Blazer", "zarablazer"),
                        new Keuze("coltrui", "Coltrui", "zaracoltrui"),
                        new Keuze("spijker", "Spijkerjas", "zaraspijker"),
                        new Keuze("tshirt", "T-shirt", "zaratshirt"),
                        new Keuze("onesie", "Onesie", "zaraonesie")
                ),
                List.of(
                        new Keuze("los", "Los haar", "zaravierbasis"),
                        new Keuze("halfop", "Half opgestoken", "zarahalfop"),
                        new Keuze("hoogstaart", "Hoge paardenstaart", "zarahoogstaart"),
                        new Keuze("zijstaart", "Zijstaart", "zarazijstaart")
                ),
                List.of(
                        new Keuze("zwart", "Zwart", "zaravierbasis")
                ),
                Map.ofEntries(
                        Map.entry("jumpsuit:halfop", "zarahalfop"),
                        Map.entry("jumpsuit:hoogstaart", "zarahoogstaart"),
                        Map.entry("jumpsuit:zijstaart", "zarazijstaart"),
                        Map.entry("coltrui:halfop", "zaracoltruihalfop"),
                        Map.entry("coltrui:hoogstaart", "zaracoltruihoogstaart"),
                        Map.entry("coltrui:zijstaart", "zaracoltruizijstaart"),
                        Map.entry("onesie:halfop", "zaraonesiehalfop"),
                        Map.entry("onesie:hoogstaart", "zaraonesiehoogstaart"),
                        Map.entry("onesie:zijstaart", "zaraonesiezijstaart")
                ),
                List.of("blazer", "jumpsuit"),
                List.of("coltrui", "spijker", "tshirt"),
                List.of("onesie")
        ));

        voegToe(m, new Model(
                "zora", "Zora", "zaraslank", true,
                List.of(
                        new Keuze("jumpsuit", "Jumpsuit", "zaraslank"),
                        new Keuze("blazer", "Blazer", "pzarablazer"),
                        new Keuze("coltrui", "Coltrui", "pzaracoltrui"),
                        new Keuze("spijker", "Spijkerjas", "pzaraspijker"),
                        new Keuze("tshirt", "T-shirt", "pzaratshirt"),
                        new Keuze("onesie", "Onesie", "pzaraonesie")
                ),
                List.of(
                        new Keuze("los", "Los haar", "zaraslank"),
                        new Keuze("halfop", "Half opgestoken", "zorahalfop"),
                        new Keuze("hoogstaart", "Hoge paardenstaart", "zorahoogstaart"),
                        new Keuze("zijstaart", "Zijstaart", "zorazijstaart")
                ),
                List.of(
                        new Keuze("zwart", "Zwart", "zaraslank")
                ),
                Map.of(
                        "jumpsuit:halfop", "zorahalfop",
                        "jumpsuit:hoogstaart", "zorahoogstaart",
                        "jumpsuit:zijstaart", "zorazijstaart"
                ),
                List.of("blazer", "jumpsuit"),
                List.of("coltrui", "spijker", "tshirt"),
                List.of("onesie")
        ));

        voegToe(m, new Model(
                "tekenfilm", "Tekenfilm", "", false,
                List.of(), List.of(), List.of(), Map.of(),
                List.of(), List.of(), List.of()
        ));
        voegToe(m, new Model(
                "kat", "Kat", "", false,
                List.of(), List.of(), List.of(), Map.of(),
                List.of(), List.of(), List.of()
        ));

        return Map.copyOf(m);
    }

    private static void voegToe(Map<String, Model> m, Model model) { m.put(model.id(), model); }

    static List<Model> alleModellen() { return ALLE; }

    static boolean isBekend(String id) { return id != null && MODELLEN.containsKey(id); }

    static boolean isFotoModel(String id) {
        Model m = id == null ? null : MODELLEN.get(id);
        return m != null && m.foto();
    }

    /** Oude of onbekende stijlen (zoals aquarel of strip) vallen terug op Tekenfilm. */
    static String schoonModel(String id) { return isBekend(id) ? id : STANDAARD_MODEL; }

    static Model model(String id) { return MODELLEN.get(schoonModel(id)); }

    static String situatieNaam(String situatie) {
        if (WERK.equals(situatie)) return "Werk";
        if (NACHT.equals(situatie)) return "Nacht";
        return "Thuis";
    }

    /** Lokale terugval voor de huidige situatie wanneer de server nog niets doorgaf of op auto staat. */
    static String standaardSituatie(LocalDateTime nu) {
        int uur = nu.getHour();
        if (uur >= 22 || uur < 7) return NACHT;
        DayOfWeek dag = nu.getDayOfWeek();
        LocalTime tijd = nu.toLocalTime();
        boolean werkdag = dag != DayOfWeek.SATURDAY && dag != DayOfWeek.SUNDAY;
        if (werkdag && !tijd.isBefore(LocalTime.of(8, 30)) && tijd.isBefore(LocalTime.of(17, 30))) return WERK;
        return THUIS;
    }

    static String effectieveSituatie(String serverSituatie, LocalDateTime nu) {
        if (WERK.equals(serverSituatie) || THUIS.equals(serverSituatie) || NACHT.equals(serverSituatie)) {
            return serverSituatie;
        }
        return standaardSituatie(nu);
    }

    /** Filtert een lijst met outfit-id's tegen het model en valt terug op de standaardoutfits van de situatie. */
    static List<String> geldigeOutfits(Model m, List<String> gekozen, String situatie) {
        List<String> uit = new ArrayList<>();
        if (m == null || !m.foto()) return uit;
        if (gekozen != null) {
            for (String id : gekozen) {
                if (id == null || id.isEmpty() || uit.contains(id)) continue;
                for (Keuze o : m.outfits()) {
                    if (o.id().equals(id)) { uit.add(id); break; }
                }
            }
        }
        if (uit.isEmpty()) {
            for (String id : m.standaardVoor(situatie)) {
                if (!uit.contains(id)) uit.add(id);
            }
        }
        if (uit.isEmpty() && !m.outfits().isEmpty()) uit.add(m.outfits().get(0).id());
        return uit;
    }

    /** Kiest de outfit voor deze kalenderdag; bij meerdere gekoppelde outfits roteert ze dagelijks. */
    static String kiesOutfitVoorDag(Model m, List<String> gekozen, String situatie, long dagNummer) {
        List<String> lijst = geldigeOutfits(m, gekozen, situatie);
        if (lijst.isEmpty()) return "";
        int idx = Math.floorMod(dagNummer, lijst.size());
        return lijst.get(idx);
    }

    /**
     * Bepaalt het exacte portretbestand (zonder .webp) voor het gekozen model, situatie, kapsel en haarkleur.
     * Geeft "" terug voor klassieke getekende stijlen (tekenfilm, kat).
     */
    static String kiesBeeld(String modelId, String situatie, List<String> gekozenOutfits, String kapselId, String kleurId, long dagNummer) {
        Model m = model(modelId);
        if (!m.foto()) return "";
        String outfitId = kiesOutfitVoorDag(m, gekozenOutfits, situatie, dagNummer);
        Keuze outfit = m.zoekOutfit(outfitId);
        Keuze kapsel = m.zoekKapsel(kapselId);
        Keuze kleur = m.zoekKleur(kleurId);

        String oId = outfit != null ? outfit.id() : "";
        String kaId = kapsel != null ? kapsel.id() : "";
        String klId = kleur != null ? kleur.id() : "";

        // 1. Exacte combinatie (voor huidige en toekomstige outfit + kapsel + haarkleur combinaties)
        String combi = m.combinaties().get(oId + ":" + kaId + ":" + klId);
        if (combi != null && !combi.isEmpty()) return combi;
        combi = m.combinaties().get(oId + ":" + kaId);
        if (combi != null && !combi.isEmpty()) return combi;
        combi = m.combinaties().get(oId + ":" + klId);
        if (combi != null && !combi.isEmpty()) return combi;

        // 2. Op de basisoutfit mogen gekozen afwijkend kapsel of haarkleur het basisportret vervangen
        String basisOutfit = m.outfits().isEmpty() ? "" : m.outfits().get(0).id();
        if (oId.equals(basisOutfit)) {
            if (kapsel != null && !kaId.equals(m.standaardKapsel()) && !kapsel.beeld().isEmpty()) return kapsel.beeld();
            if (kleur != null && !klId.equals(m.standaardKleur()) && !kleur.beeld().isEmpty()) return kleur.beeld();
        }

        // 3. Anders het portret van de gekozen outfit voor vandaag
        return outfit != null && !outfit.beeld().isEmpty() ? outfit.beeld() : m.basisBeeld();
    }
}
