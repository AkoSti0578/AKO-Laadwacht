# Beslissingen

Keuzes die ik zelf heb gemaakt waar de opdracht ruimte liet of niet aansloot op de werkelijkheid.

## Data (fase 0)

1. **Geen EVSE-status, wel live tellingen.** DOT-NL geeft per connectorgroep `available`/`total`, geen status per EVSE (zie `docs/API.md`). Omdat er wél live beschikbaarheid in zit, ben ik doorgegaan in plaats van te stoppen. Het domeinmodel werkt met tellingen per groep (`ConnectorGroup`). Een toekomstige bron met EVSE-status kan die tellingen eenvoudig zelf opbouwen.
2. **Kleurcodering**
   * groen: ≥ 1 vrij in de groepen die door het filter komen
   * oranje: alles bezet (`available == 0`, `total > 0`)
   * grijs: onbekend, dat wil zeggen `total == 0`, geen groepen of `last_updated` ouder dan **7 dagen**. Veel palen melden zich één keer per dag (bijv. 50five rond 02:00) als er niets verandert; 24 uur zou dus te streng zijn.
3. **Dubbeltelling tegengaan.** Bij het optellen voeg ik groepen samen die hetzelfde `power_max`, `available` en `total` hebben maar een ander connectortype. Dat zijn vrijwel zeker dezelfde EVSE's met meerdere kabels (Tesla: CCS 10/12 + T2 10/12 → 10/12). Groepen die verschillen (Fastned CCS 4/8 + CHAdeMO 2/3) tel ik wel op, omdat ik niet kan zien of ze palen delen. Met het standaardfilter (Type 2 + CCS) valt CHAdeMO er toch al uit.
4. **Connectortypen in het filter:** Type 2 (`IEC_62196_T2`), CCS (`IEC_62196_T2_COMBO`), CHAdeMO, Overig. Standaard staan Type 2 en CCS aan.
5. **Eén locatie ophalen** (bij een geofence-melding) gaat via een bbox van ±0,003° rond de opgeslagen coördinaat. Daarna filter ik op `id`. Een endpoint per ID bestaat niet.
6. **Adres** bevat alleen straat en huisnummer. De locatienaam in de app is dat adres, of de eigen naam van een favoriet.

## Techniek

7. **Versies.** AGP 9.5.3 met ingebouwde Kotlin-ondersteuning (geen `kotlin-android`-plugin), Gradle 9.9.4, compileSdk 37.2 (de Compose-BOM eist minimaal 37.1) en targetSdk 37 (nieuwste stabiele). **Kotlin 2.4.21 in plaats van 2.5.0**: Hilt 2.61 kan de metadata van Kotlin 2.5 nog niet lezen.
8. **Debug-build** heeft `applicationIdSuffix ".debug"`, zodat debug en release (met eigen geofences en meldingen) naast elkaar kunnen staan.
9. **Release:** R8/minify en shrinkResources staan aan. Signing gaat via `LAADWACHT_*`-omgevingsvariabelen of `local.properties`. `versionCode` = major·10000 + minor·100 + patch. De Gradle-taak `sideloadApk` levert `AKO-Laadwacht-<versie>.apk`.
10. **`allowBackup=false`.** Geofences en favorieten zijn apparaatgebonden. Een teruggezette back-up zonder geregistreerde geofences zou misleidend zijn.

## Kaart & lijst

11. De lijst volgt het **laatst geladen gebied**: bij de start 5 km rond je positie, daarna het zichtbare kaartgebied (met 25% marge, 600 ms debounce). Sortering is altijd op afstand tot je eigen positie, of tot het kaartmidden als die er niet is. Zonder locatietoestemming is Vaassen het startpunt.
12. Groter dan 1 graad² laadt de app niet ("zoom verder in"). Bij 1000 features verschijnt een waarschuwing.
13. Filters worden opgeslagen (DataStore) en gelden ook voor de tellingen in meldingen. Met filter "alleen CCS" gaat een melding dus over CCS-plekken.

## Geofences & meldingen

14. **Geen initiële trigger** bij registreren. Anders krijg je na elke reboot thuis meteen een melding. Testen kan met de bel-knop (gesimuleerde ENTER) of door de straal echt binnen te komen.
15. **Meer dan 100 favorieten:** de 100 die het dichtst bij de laatst bekende positie liggen. Die selectie wordt elke 12 uur opnieuw gemaakt (periodieke herregistratie), en ook bij elke app-start, wijziging, reboot en update.
16. ENTER → **expedited WorkManager-job** (met netwerk-constraint, max. 3 pogingen). `ExistingWorkPolicy.KEEP` per locatie voorkomt dubbel werk. Op Android 10/11 draait die job kort als foreground service (type `dataSync`).
17. **Afstand in de melding** is gemeten vanaf de positie waarop de geofence afging, naar de laadlocatie.
18. **Status onbekend** (API faalt na de pogingen, of data verouderd) behandel ik als "niet vrij". Je krijgt dan alleen een melding als "Ook melden als alles bezet is" aanstaat.
19. **Cooldown** instelbaar van 5 tot 180 min, standaard 30. De **stille periode** staat standaard uit (23:00–07:00 is voorgevuld) en mag over middernacht heen lopen.
20. **Herhaalcheck** (standaard aan, elke 5 min, instelbaar 2–30). Na een ENTER-check plant de app een volgende check, max. 12 rondes. Elke ronde vraagt de huidige positie op en stopt als je verder dan 1,2× de straal weg bent. Gemeld wordt *vrij → bezet* en ook *bezet → weer vrij*, omdat dat net zo nuttig is. Herhaalmeldingen negeren de cooldown (het is een wijziging), maar respecteren de stille periode. Ze vervangen de eerdere melding van die locatie.
21. Tik op de melding opent het detailscherm. **Navigeer** gebruikt `google.navigation:q=` met `setPackage(Google Maps)`. Zonder Maps valt het terug op `geo:lat,lng?q=lat,lng(naam)`. Daarvoor staan `<queries>`-declaraties in het manifest (package visibility).

## Databron wisselen

22. Naast DOT-NL is er een **"eigen proxy"**-bron die hetzelfde GeoJSON-formaat verwacht, met een optionele `X-Api-Key`-header. Zo hoeft een TomTom- of Google-key nooit in de APK. TomTom en Google zelf heb ik (nog) niet geïmplementeerd: geen key beschikbaar, en de opdracht vroeg om uitwisselbaarheid, niet om de implementatie. Het stappenplan staat in de README.
23. De key staat in DataStore, niet versleuteld. Voor een sideload-app op een eigen toestel acht ik dat voldoende. Een proxy-URL met eigen auth is de veiligere route.

## Na feedback "ik mis laadpunten"

24. **Max. 1000 features → gebied opsplitsen.** DOT-NL kapt stilzwijgend af op 1000. In een straal van 5 km rond Amsterdam-centrum zijn er echter 4316 locaties, en rond Utrecht 2360. Geeft een call precies 1000 terug, dan splitst `DotNlDataSource` het gebied in vier kwadranten en haalt die apart op, recursief tot max. 3 niveaus en met 120 ms tussen de calls. Dubbele locaties worden samengevoegd op ID.
25. **Markers op dezelfde plek** (afgerond op 4 decimalen, ~10 m) worden één marker met het opgetelde aantal vrije plekken en een extra ring. Een tik toont alle locaties op die plek. Voorheen lagen ze precies over elkaar heen.

## Google Places als aanvulling

26. **Waarom:** de 60 kW-lader aan de Laan van Fasna (Vaassen) staat niet in DOT-NL, en ook niet in de volledige NDW-OCPI-dump (90.642 locaties, 39 in Vaassen). De exploitant levert niet aan NDW.
27. **Combinatie in plaats van vervanging.** Google Nearby Search geeft max. 20 resultaten per call. DOT-NL blijft daarom de basis (compleet, gratis) en Google vult aan. Een Google-locatie die binnen 60 m van een DOT-NL-locatie ligt met een subset van diens connectortypen geldt als dubbel. Een DC-lader van Google naast AC-palen van DOT-NL blijft dus staan.
28. **Nearby Search met `rankPreference: DISTANCE`** en een cirkel die het opgevraagde gebied omvat. De 20 dichtstbijzijnde zijn het nuttigst rond je positie. Text Search met paginering kost meer calls voor weinig winst.
29. **ID's van Google krijgen het prefix `google:`.** Zo routeert de app `location(id)` (geofence-check, detailscherm) naar de juiste bron. Favorieten blijven werken als je van bron wisselt.
30. **`availableCount` ontbreekt** als de exploitant geen live data levert. Zo'n groep krijgt `availabilityKnown = false` en telt niet als "bezet". De locatie wordt grijs, en met een mix van bekend en onbekend alleen groen als er bekend vrije plekken zijn.
31. **Kostenbeheersing:** geen Google-call boven 0,12 graad², 2 minuten cache per gebied en Google-fouten laten DOT-NL ongemoeid. Op de statuspagina staat apart de "Laatste Google-call".
32. **Key-beveiliging:** de key staat in DataStore (instelling), niet in de APK. De app stuurt `X-Android-Package` en `X-Android-Cert`, zodat de key in Google Cloud tot deze app beperkt kan worden.
