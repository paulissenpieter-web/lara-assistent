# Assistent-app

Android-app voor de assistent, plus de starter voor de server in Termux.

- `app/`: de app (Java). `gereedschap/haal_model.sh` haalt eerst het luistermodel op.
- `server/starter.py`: start, bewaakt en werkt `assistent.py` bij. Test: `python3 server/test/test_starter.py assistent.py update.pem`
- `gereedschap/maak_uitgave.py`: maakt de bestanden voor een GitHub-uitgave.

Nieuwe versie: verhoog `code` en `naam` in `versie.properties`, zet de nieuwe `assistent.py` (met hogere `UITGAVE`) in `server/`. Bouw en onderteken de app buiten GitHub en zet de bestanden uit de map `uitgave` als één commit op de tak `uitgave`. Daar lezen de toestellen ze.
Terug naar een oudere app: bouw de oude code met een hoger nummer, want Android weigert lagere nummers.
De sleutels staan nooit in dit project.

Onderdelen van anderen: Vosk en het model small-nl 0.22 (Apache 2.0), JNA (Apache 2.0 of LGPL 2.1).

Stand 1.8 (code 9): uitgegeven met server 31. Nieuw: het gezicht op Home beweegt mee bij "Hallo Lara" (seintjes zin, woord en stil; vraagt server 30).
Ook nieuw in 1.8: "stop" en "nee" onderbreken terwijl de assistent praat (Trigger.hoorTijdensSpreken). "Stop" sluit het gesprek dan niet meer af. Vraagt server 31.
Nieuw in 2.2 (code 13): haar figuur verschijnt boven andere apps en bij een uitgeschakeld scherm als je haar roept (Hologram, HologramActivity, HoloBeeld, assets/hologram; vraagt "Weergeven over andere apps", geen nieuwe server).
Weg in 1.8: bellen met de assistent zelf (belscherm, snelknop, instellingen). Een klant bellen met de stem blijft (Contacten, opdracht "bel").
Nieuw in 1.9 (code 10): alleen "hallo Aurora" geeft "Ja, ik luister." Geeft Android geen geluid (gedempte microfoon), dan meldt de app dat en herstelt ze bij een tik of als je haar opent.
Nieuw in 2.0 (code 11): herinneringen en andere meldingen via de app zelf (AppMeldingen, server 32, /api/app-meldingen), en duidelijke uitleg bij de locatie. "Bij gebruik van de app" volstaat nu om te meten terwijl de app openstaat.
Nieuw in 2.1 (code 12): afspraken die zich herhalen (Agenda: herhaal, sla_over en kap; vraagt server 34). De app zegt met kan=herhaal dat ze dit aankan.
Nieuw in 2.4 (code 15): "hallo" en de microfoonknop op Home zijn één gesprek (GesprekDienst.praat, Meekijker; vraagt server 43). Ze luistert 30 s verder zonder hallo, wegklikken of "stop" beëindigt het gesprek, ze verschijnt ook boven de andere schermen van de app, en Strip en Kat hebben armen en poten.
Nieuw in 2.6 (code 17): ze houdt haar eigen stem uit de luidspreker niet meer voor "stop" of "nee" (Trigger.echtGezegd vergelijkt met de woorden van haar antwoord).

Nieuw in 2.9 (code 20), samen met server 62: "Delen naar Lara" vanuit andere apps (bestanden en tekst), losse documentmappen verwijderen, automatisch Situatie Auto-signaal via auto-bluetooth, en de privé-assistent heet nu overal Lara (standaard trigger "hallo lara", met eenmalige migratie). Server 62 voegt o.a. deadlines/actiepunten uit documenten, lokale PC/Syncthing sync-mappen (met alleen-lezen), een ingebouwde doorzoekbare handleiding en scherpere assistent-analyse toe.
Nieuw in server 63–64 (geen nieuwe Android-app nodig): 100% lokale foto-generator op je eigen toestel zonder cloud (`stable-diffusion.cpp` / `sd-cli` of lokale beeldserver op 127.0.0.1/LAN), automatische RAM-wissel (Ollama vrijgeven tijdens tekenen en direct weer opwarmen), spraak/chatcommando's (*"Maak een foto van ..."*, *"Toon mijn gemaakte foto's"*), inline weergave + PNG-download in chat, Instellingen-galerij, één-commando Termux-installatie (`assistent beeld`, in 64 gefixt voor Termux zonder NDK `libwebp`/cpufeatures + geverifieerde HuggingFace GGUF-links) en uitbreiding van de ingebouwde handleiding (22 hoofdstukken).
Nieuw in 2.10 (code 21): vijf fotorealistische hologrammodellen (**Lara, Elena, Nina, Zara en Zora**) naast Tekenfilm en Kat (`aquarel` en `strip` verwijderd), met verfijnde WebGL-gezichtsanimatie (natuurlijke Nederlandse lipbewegingen, tanden, oogleden met meebewegende wimpers, ademhaling en sterkere hoofdkanteling bij denken), keuze voor model, kapsel, haarkleur en outfits per situatie (*Werk*, *Thuis*, *Nacht*) met automatische dagelijkse rotatie wanneer meerdere outfits gekoppeld zijn.

Nieuw in server 65 (geen nieuwe Android-app nodig): de vijf nieuwe fotorealistische hologrammodellen (**Lara, Elena, Nina, Zara en Zora**, alle 49 `.webp`-portretten) zitten nu direct ingebed in `server/assistent.py` (`aquarel` en `strip` zijn verwijderd uit de hologrammen; `tekenfilm` en `kat` blijven behouden), met dezelfde verfijnde WebGL-gezichtsanimatie als de app en keuzes voor model, kapsel, haarkleur en situatie-outfits (*Werk*, *Thuis*, *Nacht*) met dagelijkse rotatie.

Samenwerking & actuele stand: `server/assistent.py` staat op `UITGAVE = 65` en de app op `2.10` (code `21`; eerdere wijzigingen 44–54 zijn hier niet apart uitgeschreven). Zie `HANDOFF.md`, `AGENTS.md`, `CLAUDE.md` en `DECISIONS.md` voor spelregels, architectuurkeuzes en overdracht.

