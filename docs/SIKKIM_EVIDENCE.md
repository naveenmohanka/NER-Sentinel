# Gangtok landslide records and susceptibility

Open **Risk Assessment** in the dashboard. The Spring endpoint
`GET /api/v1/evidence/gangtok` serves a public, versioned snapshot from
`src/main/resources/gangtok.json`. It has no dependency on a working weather feed.
The source URLs, retrieval date and hashes of the downloaded TIFF and weather responses
are in that file. Private field reports are separate.

## How to read the dates

Nine entries come from five [Government of Sikkim](https://www.sikkim.gov.in/)
Gangtok District Disaster Management Authority releases. Each entry links to its release
through `source_id` in [the reference index](../ml/sikkim/references.json).
Only Sokey Gaon (22 May 2025, around 11 AM IST) and Kopi Bhari (28 July 2025)
have an explicit event day in this sample. Kopi Bhari was published on 29 July.
The other seven entries describe inspections or district reporting. Publication dates
are shown for browsing only. Entries may overlap and include a district summary.
No incident coordinates, independent event counts or negative labels are inferred.

## Model precipitation

The [Open-Meteo single runs API](https://open-meteo.com/en/docs/single-runs-api)
provides ECMWF IFS model runs. Each request uses 27.3314° N, 88.6138° E (ZONE-A
centre). The returned grid point is 27.38137° N, 88.59218° E. Local topography and
rainfall can vary sharply within a model cell. This is context for Gangtok only.

| IST reference day | Date basis | Model total (mm) |
| --- | --- | ---: |
| 22 May 2025 | Event | 11.3 |
| 28 July 2025 | Event | 34.5 |
| 29 July 2025 | Publication | 39.6 |
| 29 June 2026 | Publication | 50.5 |
| 17 September 2026 | Publication | 18.9 |

The requested run starts at 00 UTC on the previous day. Sum the 24 preceding-hour
amounts ending at lead hours 20 through 43. This covers 00:30 IST to 00:30 IST
the next day. The run includes time after potential incidents and the precipitation
variable includes snow water equivalent. It differs from the live liquid rainfall
features. The 2025 IFS archive includes retrospective hindcasts. Initialization
alone cannot establish what was available to a responder at the time.

Weather data by [Open-Meteo](https://open-meteo.com/) and ECMWF, under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Hourly values were
subset and summed here. Review [API terms](https://open-meteo.com/en/terms)
before refreshing or deploying. This example uses the non-commercial service.

## Static map

The [NASA GSFC global susceptibility map](https://gis.earthdata.nasa.gov/portal/home/item.html?id=d9c8e1279e3e48c2ab3dd318a6649b3a)
is described by [Stanley and Kirschbaum (2017)](https://doi.org/10.1007/s11069-017-2757-y).
The extract is a 15 × 15 nearest-neighbour grid in EPSG:4326, 30 arcseconds per cell,
with rows running south from the north-west corner. The five ordered classes range
from very low to very high. These describe relative terrain susceptibility.
They provide neither event timing nor an operational probability.

**API change.** Zone field `baseline_susceptibility` now contains a nullable integer
1–5 sampled at the centre, replacing the old example scores. Clients should check
`susceptibility_scale` and `susceptibility_source` before displaying the value.
A missing pixel remains unknown. A rank of 5 leaves priority unassessed.
The rectangles are illustrative. A centre pixel cannot represent an entire road or zone.

The [GSI 1:10,000 index](https://bhusanket.gsi.gov.in/NLSM_10K_Map.html)
provides eight linked Sikkim corridor PDFs. Refresh checks their PDF signatures.
Before extracting features, obtain permission and suitable georeferenced layers,
verify map dates, CRS and alignment against local control points with a GIS specialist.

## Refresh and verification

Review the releases manually before editing the reference index. Run from the repository
root in a Python environment with the research dependencies installed.

```sh
python -m pip install Pillow
python ml/sikkim_context.py
python -m unittest discover -s ml/tests -v
mvn test
```

Review changes to the snapshot, totals and source versions together.
Raw response hashes can vary with provider metadata. The refresh fails before writing
if a download, grid check or forecast window fails. CI reads the bundled snapshot offline.

## Before prediction

Keep this archive out of training. The 2007–2019 historical study predates these runs.
Obtain geolocated event times with uncertainty estimates, independently monitored
non-event windows and actual forecast delivery timestamps. Evaluate on separate
time periods and regions with local experts before considering any warning thresholds.
