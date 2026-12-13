# AKO Laadwacht

Android-app (sideload, eigen gebruik) die de beschikbaarheid van publieke laadpalen toont en een melding geeft als je een opgeslagen laadlocatie nadert, met het aantal vrije plekken en een knop **Navigeer**.

* Data: **DOT-NL (NDW)**, gratis en zonder API-key. Zie [`docs/API.md`](docs/API.md) voor de veldanalyse.
* Kaart: osmdroid / OpenStreetMap, dus geen Google Maps-key nodig.
* Gemaakte keuzes: [`DECISIONS.md`](DECISIONS.md).

## Functies

| | |
|---|---|
| **Lijst** | Laadlocaties rond je positie, gesorteerd op afstand. Per locatie: adres, exploitant, `X van Y vrij`, max. vermogen, connectortypen, laatste update. |
| **Kaart** | Markers met het aantal vrije plekken. Groen = ≥1 vrij, oranje = alles bezet, grijs = onbekend of verouderd. Verschuif of zoom de kaart en het zichtbare gebied wordt geladen. |
| **Detail** | Status per connectorgroep, Navigeer-knop, opslaan als favoriet. |
| **Filters** | Connectortype (standaard Type 2 + CCS), minimaal vermogen, alleen beschikbaar. |
| **Favorieten** | Eigen naam en naderingsstraal (0,5–10 km, standaard 2 km). Per favoriet een geofence (max. 100). |
| **Melding** | `Laadplein Marktstraat` / `2 van 4 vrij · 22 kW · 1,8 km` met de knop **Navigeer**. Tik op de melding voor het detailscherm. |
| **Anti-spam** | Max. één melding per locatie per 30 min (instelbaar). Stille periode, optioneel ook melden als alles bezet is. |
| **Herhaalcheck** | Zolang je binnen de straal bent, elke X min opnieuw kijken. Melding als het van vrij naar bezet gaat (of weer vrij wordt). |
| **Betrouwbaarheid** | Geofences opnieuw na reboot en app-update, en elke 12 uur als vangnet. Onboarding voor permissies en accu-optimalisatie, plus een statuspagina. |

## Bouwen

Vereist: JDK 17 of nieuwer (getest met JDK 21) en de Android SDK met **platform 37.2** en build-tools 37. Android Studio installeert die zelf. Op de command line:

```bash
sdkmanager "platforms;android-37.2" "build-tools;37.0.0" "platform-tools"
```

Zet `sdk.dir=/pad/naar/android-sdk` in `local.properties`, of zet `ANDROID_HOME`.

```bash
./gradlew assembleDebug
```

De debug-APK komt in `app/build/outputs/apk/debug/app-debug.apk`. Debug heeft package `nl.arnoldkolkman.laadwacht.debug`, zodat debug en release naast elkaar kunnen staan.

Versies: AGP 9.5.3, Gradle 9.9.4, Kotlin 2.4.21, Compose BOM 2026.12, compileSdk 37.2, targetSdk 37, minSdk 29.

### Tests

```bash
./gradlew testDebugUnitTest
```

* `DotNlMapperTest`: JSON-parsing op basis van `docs/sample-response.json` en `docs/sample-response-multi.json`.
* `AvailabilityAggregatorTest`: vrij/bezet/onbekend, multi-connector-ontdubbeling, filters, sortering.
* `NotificationPolicyTest`: cooldown, stille periode (ook over middernacht), "melden als vol", herhaalcheck.
* `DotNlLiveTest`: echte call naar DOT-NL via dezelfde Retrofit-stack. Draait alleen met de omgevingsvariabele erbij:

```bash
LIVE_API=1 ./gradlew testDebugUnitTest --tests '*DotNlLiveTest*'
```

## Signeren (release)

De keystore staat **buiten de repo**. Wachtwoorden komen uit omgevingsvariabelen of uit `local.properties` (staat in `.gitignore`).

1. Eenmalig een keystore maken (bewaar hem goed, want zonder deze sleutel kun je geen updates meer installeren):

   ```bash
   keytool -genkeypair -v -keystore ~/keys/laadwacht.jks -alias laadwacht -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Ofwel in `local.properties`:

   ```properties
   LAADWACHT_KEYSTORE=/home/jij/keys/laadwacht.jks
   LAADWACHT_STORE_PASSWORD=...
   LAADWACHT_KEY_ALIAS=laadwacht
   LAADWACHT_KEY_PASSWORD=...
   ```

   ofwel dezelfde namen als omgevingsvariabelen (die gaan voor).

3. Bouwen:

   ```bash
   ./gradlew sideloadApk
   ```

   Resultaat: `app/build/dist/AKO-Laadwacht-<versie>.apk` (R8 aan, signed). Zonder keystore-instellingen krijg je `AKO-Laadwacht-<versie>-unsigned.apk`, en die is niet te installeren.

Controleren:

```bash
apksigner verify --print-certs app/build/dist/AKO-Laadwacht-1.0.0.apk
```

### Versienummers

`appVersionName` in `app/build.gradle.kts` volgt semver (`1.0.0`). `versionCode` wordt eruit berekend: `major*10000 + minor*100 + patch`, dus `1.0.0` → `10000` en `1.2.3` → `10203`. Hoog bij elke release minstens de patch op, anders weigert Android de update.

## Bouwen in GitHub Actions

`.github/workflows/build.yml` draait bij elke push, pull request of handmatig (Actions › Build APK › *Run workflow*). De workflow doet het volgende:

1. unit tests
2. debug-APK, als artifact `AKO-Laadwacht-<versie>-debug`
3. release-APK via `sideloadApk`, als artifact `AKO-Laadwacht-<versie>-release`. Die is signed als de secrets hieronder bestaan, anders unsigned.
4. bij een tag `v*` (bijv. `v1.1.0`): een **GitHub Release** met de signed APK. De versie komt uit de tag (`-PappVersionName=1.1.0` → versionCode 10100).

> **"App niet geïnstalleerd"?** Dan heb je waarschijnlijk een unsigned APK. Zonder de secrets hieronder maakt CI alleen de debug-APK (`…-debug-installeerbaar`), die wel te installeren is. Pak de zip eerst uit, want de APK zit erin. Had je al een versie met een andere sleutel geïnstalleerd (bijv. lokaal gebouwd)? Verwijder die eerst.

Artifacts download je onderaan de pagina van een workflow-run (zip met de APK).

**Secrets** (Settings › Secrets and variables › Actions › *New repository secret*):

| Secret | Inhoud |
|---|---|
| `LAADWACHT_KEYSTORE_BASE64` | de keystore als base64 |
| `LAADWACHT_STORE_PASSWORD` | wachtwoord van de keystore |
| `LAADWACHT_KEY_ALIAS` | bijv. `laadwacht` |
| `LAADWACHT_KEY_PASSWORD` | wachtwoord van de sleutel |

De keystore omzetten naar base64 (Linux; op macOS: `base64 -i ~/keys/laadwacht.jks | pbcopy`):

```bash
base64 -w0 ~/keys/laadwacht.jks
```

Gebruik **dezelfde** keystore als lokaal, anders kun je CI-builds niet over een lokaal geïnstalleerde versie heen installeren (en andersom).

Een release maken:

```bash
git tag v1.1.0
```

```bash
git push origin v1.1.0
```

## Installeren

**Via adb** (USB-foutopsporing aan in Ontwikkelaarsopties):

```bash
adb install -r app/build/dist/AKO-Laadwacht-1.0.0.apk
```

**Zonder computer (sideload):** zet de APK op de telefoon (Drive, mail, USB) en open hem in Bestanden. Android vraagt dan om toestemming om apps uit deze bron te installeren: sta dat eenmalig toe voor die app (Instellingen › Apps › Speciale toegang › Onbekende apps installeren). Play Protect kan waarschuwen dat de app onbekend is. Kies dan *Toch installeren*.

Updates installeer je op dezelfde manier. Dat lukt alleen als ze met dezelfde keystore zijn gesigneerd.

## Permissies

| Permissie | Waarom |
|---|---|
| `ACCESS_FINE_LOCATION` / `COARSE` | Laadpalen rond je positie, afstand |
| `ACCESS_BACKGROUND_LOCATION` | Geofences: **"Altijd toestaan"** is verplicht |
| `POST_NOTIFICATIONS` (Android 13+) | De naderingsmelding |
| `RECEIVE_BOOT_COMPLETED` | Geofences opnieuw registreren na herstart |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Vragen om uitzondering op accu-optimalisatie, zodat meldingen niet worden uitgesteld |
| `FOREGROUND_SERVICE(_DATA_SYNC)` | Op Android 10/11 draait de directe statuscheck kort als foreground service (WorkManager expedited) |
| `INTERNET`, `ACCESS_NETWORK_STATE` | API-calls en kaarttegels |

De onboarding bij de eerste start loopt alles stap voor stap langs. Later vind je die stappen terug via **Instellingen › Permissies & accu-optimalisatie**. Op Samsung zet je de app daarnaast op *Nooit in slaapstand* (Instellingen › Batterij › Achtergrondgebruik). Tips per merk staan op dontkillmyapp.com.

## Geofences testen met een neplocatie

De app registreert geofences zonder initiële trigger. Ben je er al als je de favoriet opslaat (of na een reboot), dan komt er dus geen melding. Je moet de straal echt **binnenkomen**.

**Snelle check zonder bewegen:** tik bij Favorieten op het bel-icoon. Dat simuleert een ENTER (zonder cooldown): de app haalt de status op en toont de melding met de Navigeer-knop.

**Op een telefoon:**

1. Ontwikkelaarsopties aan (Instellingen › Over de telefoon › 7× op Buildnummer).
2. Installeer een mock-location-app (bijv. *Fake GPS location*) en kies hem bij Ontwikkelaarsopties › **App voor neplocatie selecteren**.
3. Zet in Laadwacht een favoriet met straal 0,5 km.
4. Zet de neplocatie ruim (> 2 km) buiten de favoriet en wacht ±1 minuut.
5. Zet de neplocatie binnen de straal. De melding volgt meestal binnen 1–3 minuten. Een app die zelf actief locatie opvraagt (zoals Google Maps open) versnelt dat.
6. Kijk op **Instellingen › Statuspagina** naar *Laatste geofence-event*, *Laatste melding* en *Laatste API-call*.

**In de emulator** (Google APIs- of Play-image, want geofencing heeft Play Services nodig): gebruik Extended controls › Location, of:

```bash
adb emu geo fix 5.9300 52.3200
```

```bash
adb emu geo fix 5.9273 52.3138
```

Let op: `geo fix` neemt eerst de lengtegraad en dan de breedtegraad. Vraag eventueel in de emulator Google Maps om je locatie, zodat de fused provider de wijziging oppikt.

**Reboot testen:**

```bash
adb reboot
```

Open de app daarna niet. Controleer na het opstarten met `adb shell dumpsys activity broadcasts | grep -i laadwacht` dat de receiver is gestart, of open later de statuspagina: *Laatste registratie* hoort dan het tijdstip van de boot te tonen.

## API-bron wisselen

**In de app:** Instellingen › Databron.

* **DOT-NL (NDW)**: standaard. Gratis, geen key, max. 10 requests/s, bbox max. 1 graad², max. 1000 features.
* **Eigen proxy**: een eigen server die **hetzelfde pad en GeoJSON-formaat** serveert als DOT-NL:
  `GET {proxy-basis-URL}/api/rest/geojson/dynamic-road-status/charge-point-data/v1/features?bbox=minLon,minLat,maxLon,maxLat`.
  Een API-key (optioneel) gaat mee als header `X-Api-Key`. Zo blijft een eventuele TomTom- of Google-key op de proxy en niet in de APK. De proxy kan TomTom- of Google-data naar dit formaat omzetten.

* **DOT-NL + Google Places (aanvulling)**: DOT-NL als basis. Laders die niet bij NDW staan (zoals de 60 kW-lader aan de Laan van Fasna in Vaassen) komen uit Google Places. Dubbele locaties worden weggefilterd: dezelfde plek (≤ 60 m) met dezelfde connectortypen.
* **Alleen Google Places**: max. 20 laadstations per gebied, dichtstbijzijnde eerst.

### Google Places instellen

1. Maak in [Google Cloud Console](https://console.cloud.google.com/) een project aan, koppel een betaalaccount en zet **Places API (New)** aan.
2. Maak bij *APIs & Services › Credentials* een **API-key** aan en beperk hem:
   * *API restrictions*: alleen **Places API (New)**.
   * *Application restrictions*: **Android apps**, met package `nl.arnoldkolkman.laadwacht` en de SHA-1 van je release-keystore. De app stuurt `X-Android-Package` en `X-Android-Cert` automatisch mee. De SHA-1 haal je zo op:

     ```bash
     keytool -list -v -keystore ~/keys/laadwacht.jks -alias laadwacht
     ```

     Voor de debug-build voeg je ook `nl.arnoldkolkman.laadwacht.debug` toe, met SHA-1 `C9:89:6D:5F:E3:A7:08:5A:49:5A:6E:62:62:A7:65:94:7C:A2:F3:47`. Dat is de vaste debug-sleutel `app/debug.keystore`, die lokaal en in CI hetzelfde is.

     Het makkelijkst: de app toont package en SHA-1 zelf, met een kopieerknop, op **Instellingen › Statuspagina › App-handtekening**.
3. Zet bij *Places API (New) › Quotas* een daglimiet, bijv. 200 requests per dag, zodat de kosten nooit uit de hand lopen.
4. Kies in de app Instellingen › Databron › *DOT-NL + Google Places* en plak de key.

**Kosten:** Nearby Search en Place Details met `evChargeOptions` vallen onder het Enterprise-tarief van Google. Elke maand is er een gratis tegoed; kijk op de prijspagina van Google Maps Platform voor de actuele bedragen. De app beperkt het aantal calls:

* Google wordt alleen gevraagd bij een gebied tot ~30×30 km.
* Een gebied dat al is opgevraagd komt 2 minuten uit de cache.
* De kaart vraagt pas data op als je even stilstaat (debounce).
* Een melding bij een Google-favoriet kost één Place Details-call.

**Live status:** Google geeft `availableCount` alleen als de exploitant live data aan Google levert. Zonder die data toont de app "N punten · status onbekend" (grijs).

**In code: een nieuwe bron toevoegen** (bijv. TomTom EV Search / Charging Availability, of Google Places API (New) met `evChargeOptions.connectorAggregation.availableCount`):

1. Implementeer `data/source/ChargingDataSource`:
   * `locationsIn(bbox)`: alle locaties in een gebied
   * `location(id, lat, lon)`: actuele status van één locatie (voor de geofence-melding)

   Map de bron naar `ChargingLocation` met per connectortype/vermogen een `ConnectorGroup(available, total)`. Dat sluit één-op-één aan op Google's `connectorAggregation`. Bij TomTom tel je de statussen per connector op.
2. Voeg een waarde toe aan `DataSourceType` en geef de bron terug in `DataSourceProvider.current()`.
3. Lees de API-key uit `AppSettings.apiKey` (DataStore). Zet hem nooit in de code of in `build.gradle`.

## Projectstructuur

```
app/src/main/java/nl/arnoldkolkman/laadwacht/
  model/          domeinmodellen (ChargingLocation, ConnectorGroup, …)
  domain/         pure logica: aggregatie, filters, anti-spam, geo, formattering
  data/source/    ChargingDataSource + DOT-NL-implementatie + provider
  data/db/        Room: favorieten, meldstatus per locatie
  data/settings/  DataStore: instellingen
  data/diagnostics/ DataStore: gegevens voor de statuspagina
  geofence/       GeofenceManager, receivers (geofence, boot), workers
  notify/         notificaties en navigatie-intents
  ui/             Compose-schermen (lijst, kaart, detail, favorieten, instellingen, status, onboarding)
docs/             API-analyse en voorbeeldresponses
```
