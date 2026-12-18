# TheLionKing (Fabric 1.21.11)

Hub-Menü für HugoAH Sell, StunSlam, Vault Loot Selector und TotemGuard (fest eingebettet) plus eigene Mods:
Sell-Makro, Crosshair, HUD-Anzeigen, Minispiele, Adventskalender, Profile, Notizen, Schnellbefehle, Musik-Discs.

## Bauen (am einfachsten)
1. Auf fabricmc.net/develop ein leeres Mod-Projekt für Minecraft 1.21.11 erzeugen (Mojang-Mappings, Java 21).
   Die dort angezeigten Versionen für Loom, Fabric Loader und Fabric API in `build.gradle`/`gradle.properties` übernehmen
   (meine Versionsnummern sind geschätzt).
2. Aus diesem Projekt `src/` (inkl. `META-INF/jars/` mit den vier Original-Mods) und die Dateien ersetzen/kopieren.
3. `./gradlew build` -> `build/libs/thelionking-<version>.jar`
4. Im Spiel nötig: Fabric API, YACL (StunSlam/TotemGuard), owo-lib (Vault Loot).
5. WICHTIG: die vier alten Einzel-Jars aus dem mods-Ordner löschen, sie stecken jetzt in TheLionKing (sonst Duplikat-Fehler).

## Bedienung
Rechte Shift-Taste öffnet das Menü. Kachel: Linksklick = AN/AUS, Rechtsklick = Einstellungen.
Tastenkürzel für Sell-Makro, Crosshair, HUD: Steuerung -> "TheLionKing".

## GitHub (github.com/Nbv2453/hugosmp-hub, Public)
Dateien im Hauptverzeichnis (Branch main): hub.json (Version, extras), music.json, users.json, advent.json.
Release: Tag v<version>, Jar als **thelionking.jar** (genau dieser Name) anhängen, danach "version" in hub.json erhöhen.

## Hinweise
- Sell-Makro: nur auf Servern nutzen, die Makros erlauben.
- Jukebox-Mixin (`playJukeboxSong`) und mehrere 1.21.11-Methodennamen sind aus dem Gedächtnis geschrieben;
  bei Compilerfehlern die Fehlerliste schicken.
- Adventskalender: Geschenke sind Gutscheine, das Server-Team löst sie ein.

## v0.12.0 – Custom Sounds
Ereignisse: Totem-Pop (du / andere), Tod, Welt betreten. Quelle = Pfad oder Direktlink auf eine .ogg-Datei.
TikTok-/YouTube-/Spotify-Links sind keine Audiodateien und werden nicht unterstützt (Spotify: DRM; Herunterladen von
YouTube/TikTok verstößt gegen deren Regeln). Audio selbst als OGG exportieren (z. B. Audacity), bei GitHub-Release,
Discord-Anhang oder Dropbox (dl=1) hochladen, Direktlink eintragen. Nur Sounds nutzen, an denen du die Rechte hast.

## Jar ohne Installation bauen (GitHub Actions)
Projekt-Inhalt (inkl. Ordner .github) in ein GitHub-Repo hochladen -> Reiter "Actions" -> "Build TheLionKing" läuft automatisch
-> nach dem Durchlauf unten unter "Artifacts" die Datei "thelionking-jar" herunterladen (Zip mit der Jar).
Schlägt der Lauf fehl: Log kopieren und an Claude schicken (meist stimmen dann nur Versionsnummern in gradle.properties nicht).

## v0.13.0
- Design: alle Ecken abgerundet (Menü, Kacheln, Buttons, Textfelder, Regler, Minispiele). Zeichen-Helfer: `ui/UiKit.java`.
- "Alle Mods" scrollt mit dem Mausrad (Scrollleiste rechts), beliebig viele Kacheln.
- Fix: HugoAH Auto-Sell zeigte "nicht installiert" (Mod-ID ist `hugoah`, nicht `hugoahsell`).
- Neue Mods: Nachtsicht, Auto-Sprint, Anti-AFK, Rüstungs-HUD, CPS-Anzeige, Todespunkt, Haltbarkeits-Warnung (`feature/ExtraMods.java`).

## v0.14.0
- Kompakte Mod-Kacheln mit Ein/Aus-Schieber (Schalter = Ein/Aus, Rest der Kachel = Einstellungen).
- Klick-Sound im Menü (abschaltbar im Design-Tab).
- Neu: Drop-Schutz (Menü zum Auswählen der Items, optional Doppelklick zum Droppen). Mixin: `MultiPlayerGameModeMixin`.

## v0.15.0
- Invsee-Zähler: zählt im /invsee-Fenster die gewählten Items (Auswahl per Item-Suche im Hub).
- Wert-Messer: lernt Preise aus dem /ah-Menü (Preis aus der Item-Beschreibung / Stückzahl) und zeigt im Tooltip einer Shulker-Box den Gesamtwert. Preisliste im Hub.

## v0.16.0
- Ecken jetzt geglättet (Anti-Aliasing) statt Treppenstufen.
- Sell-Makro: wiederholt sich automatisch, wenn das Inventar wieder voll ist; hängende Slots werden übersprungen; neue Optionen (freie Slots, Zeitintervall).
- Einstellungsseiten scrollen bei vielen Zeilen.
- Neu: Spawner-Preise (eigene Liste, Import aus Zwischenablage, Rechner, Tooltip), Item-Zähler, Kompass, Beitritts-Befehl.

## v0.17.0 – Casino (Spielgeld)
- Neuer Hub-Eintrag **Casino**: Blackjack, Höher/Tiefer, Russisches Roulette, Schach (KI Stufe 1–3).
- Nur Spielgeld-Chips (Start 1000), kein echtes Geld.
- Duelle gegen andere Spieler mit der Mod über `/msg` (Marker `~TLK~` wird aus dem Chat gefiltert). Einladungen erscheinen im Casino-Menü.

## v0.18.0 – Schach im Chess.com-Look, Duell-Auszahlung
- Schach: grünes Brett, Koordinaten in den Feldern, glatt gezeichnete Figuren mit Umriss, Zug-Markierungen, Brettgröße passt sich dem Fenster an.
- Duelle (alle Spiele): Der Verlierer zahlt den Einsatz sofort per `/pay <Gewinner> <Betrag>`; der Befehl wird 2× gesendet (Bestätigung). Auch beim Verlassen/Aufgeben.
- Einstellbar in `config/thelionking-casino.json`: `payDuels`, `payCommand` (`%p` Gewinner, `%a` Betrag), `payRepeat`.
