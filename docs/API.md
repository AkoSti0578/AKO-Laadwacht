# DOT-NL (NDW) GeoJSON-API: verkenning (fase 0)

Verkend op 13-12-2026 met echte calls (geen aannames).

## Endpoint

```
GET https://dotnl.ndw.nu/api/rest/geojson/dynamic-road-status/charge-point-data/v1/features?bbox={minLon},{minLat},{maxLon},{maxLat}
```

* Geen API-key, geen headers nodig. Antwoord `200`, `Content-Type: application/json`.
* Limieten volgens de [NDW-documentatie](https://docs.ndw.nu/en/data-uitwisseling/interface-beschrijvingen/dafne-api/dafne_api_consumer_pull/):
  * bbox-oppervlak max. **1,0 graad²**
  * max. **1000 features** per antwoord
  * max. **10 requests/seconde** (daarboven HTTP 429)
* bbox moet voldoen aan `^-?\d+(?:\.\d+)?,-?\d+(?:\.\d+)?,-?\d+(?:\.\d+)?,-?\d+(?:\.\d+)?$`.
* NDW meldt dat de API nog in ontwikkeling is. Per 16-11-2026 is de property `open` verwijderd (die gaf onjuiste waarden).
* Er is **geen endpoint per locatie-ID**. Eén locatie ophalen gaat via een kleine bbox rond de coördinaat, waarna je filtert op `id`.

Voorbeeldcalls:

| bbox | features | grootte |
|---|---|---|
| `5.90,52.25,6.00,52.32` (Vaassen/Apeldoorn-noord) | 45 | 22 KB → `docs/sample-response.json` |
| `5.85,52.15,6.10,52.35` (heel Apeldoorn) | 827 | 414 KB |

Uit de tweede call staan de 14 locaties met meer dan één connectorgroep in `docs/sample-response-multi.json`.

## Structuur

```jsonc
{
  "type": "FeatureCollection",
  "features": [
    {
      "type": "Feature",
      "id": "NL-NUO-10b6334d-…",          // OCPI-locatie-ID: {land}-{party}-{locatie}
      "geometry": { "type": "Point", "coordinates": [5.975447, 52.295593] },  // [lon, lat]
      "properties": {
        "address": "Vuurdoornstraat 51",   // straat + huisnummer, geen postcode of plaats
        "last_updated": "2026-12-13T16:07:51Z",  // ISO-8601 UTC
        "cpo_id": "NUO",                   // OCPI party-ID van de exploitant
        "country": "NLD",
        "operator_name": "Vattenfall InCharge",  // kan null zijn (1 op 827)
        "owner_name": null,                // vaak null
        "suboperator_name": null,          // vaak null
        "availabilities": [                // één regel per groep connectoren met hetzelfde type/vermogen
          {
            "available": 1,                // aantal nu vrij  ← LIVE STATUS
            "total": 2,                    // totaal in deze groep
            "connector_type": "IEC_62196_T2",
            "connector_format": "SOCKET",  // SOCKET | CABLE
            "power_type": "AC3",           // AC1 | AC3 | DC
            "power_max": 11040.0,          // watt
            "tariff_ids": ["2000319612-2000011292"]
          }
        ]
      }
    }
  ]
}
```

### Waargenomen waarden (827 features, Apeldoorn)

| veld | waarden |
|---|---|
| `geometry.type` | altijd `Point` |
| `connector_type` | `IEC_62196_T2` (815), `IEC_62196_T2_COMBO` (= CCS, 25), `CHADEMO` (6). Volgens OCPI zijn ook andere waarden mogelijk (`DOMESTIC_F`, `TESLA_S`, …): de app vangt die op als "overig". |
| `connector_format` | `SOCKET`, `CABLE` |
| `power_type` | `AC1`, `AC3`, `DC` |
| `power_max` | 3680 tot 350000 W |
| `availabilities` per feature | 1 (813×), 2 (10×), 3 (3×), 4 (1×) |
| `last_updated` | 77% vandaag, de rest tot ruim een jaar oud |
| null-velden | `owner_name` (484), `suboperator_name` (676), `operator_name` (1) |

## Belangrijkste bevinding: geen status per EVSE

De opdracht noemde statussen per EVSE (AVAILABLE / CHARGING / BLOCKED / RESERVED / OUTOFORDER / UNKNOWN). **Die zitten niet in deze API.** Er is wel live status, maar alleen als telling per connectorgroep: `available` van `total`. De tellingen veranderen gedurende de dag, en `last_updated` loopt mee.

Gevolgen:

1. **"X van Y vrij" kan gewoon.** Groen/oranje op de kaart ook.
2. **Bezet, storing en gereserveerd zijn niet van elkaar te onderscheiden.** Alles wat niet `available` is, telt als "niet vrij". Grijs ("onbekend") baseert de app daarom op `total == 0` of op verouderde data (zie `DECISIONS.md`).
3. **Het detailscherm toont status per connectorgroep**, niet per losse laadpaal.
4. **Dubbeltelling bij multi-connector-EVSE's.** Eén EVSE met een CCS- én een CHAdeMO-kabel lijkt in twee groepen voor te komen. Het duidelijkste voorbeeld is Tesla `Van Golsteinlaan`: CCS 10/12 én T2 10/12, beide 150 kW, dus dezelfde 12 palen. Zie `DECISIONS.md` voor hoe de app hiermee omgaat.

Status per EVSE staat wel in de OCPI-Locations-dump van heel Nederland (`https://opendata.ndw.nu/charging_point_locations_ocpi.json.gz`). Dat is één groot bestand zonder bbox-filter en daardoor ongeschikt om op een telefoon vaak op te halen. Het is wel een optie voor een eigen proxy later.
