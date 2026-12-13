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
