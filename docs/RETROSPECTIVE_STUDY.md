# Northeast India landslide research study

## Data and provenance

The 30 December 2026 snapshot uses NASA Goddard's Global Landslide Catalog
(GLC) points exposed through the Cooperative Open Online Landslide Repository
(COOLR). The query, retrieval time, counts, date range and SHA-256 are recorded
in `ml/inventory/manifest.json`. The minimal CSV contains source IDs, dates,
coordinates, state, location accuracy and trigger. It excludes report narratives
and source contact details. The NASA permission notice is in
`ml/inventory/NASA_GLC_PERMISSION.txt`.

Source service
https://gis.earthdata.nasa.gov/portal/rest/services/Landslides/COOLR_Reports_Points/FeatureServer/0
and viewer https://gpm.nasa.gov/applications/landslides/coolr .

Please cite Kirschbaum et al., 2010, *A global landslide catalog for hazard
applications: method, results, and limitations*, DOI 10.1007/s11069-009-9401-4,
and Kirschbaum, Stanley and Zhou, 2015, *Spatial and Temporal Analysis of a
Global Landslide Catalog*, DOI 10.1016/j.geomorph.2015.03.016.

The snapshot retains 501 reported events across the eight Northeast states.
Location accuracy varies and reporting is incomplete. Dates and coordinates
may be approximate. These records cannot establish the absence of landslides.

Weather is Open-Meteo Historical Weather API ERA5 reanalysis, with attribution
to Open-Meteo and Copernicus Climate Change Service / ECMWF. Review the
[Open-Meteo terms](https://open-meteo.com/en/terms) for usage and attribution.
The research CSV uses preceding 1-, 3- and 7-day total precipitation in mm
(including snow water equivalent) and point elevation in metres. Data are
sampled on a 0.25-degree grid. Reanalysis is not an archived forecast.

## Experiment

The script selected rain, downpour and continuous-rain reports with exact,
1 km or 5 km location accuracy. It retained one report per grid cell/day.
For each event it sampled an unlabelled day in the same cell and month, more
than seven days from all known reports in that cell. This background may
contain unreported landslides. Matching does not eliminate reporting bias.

There are 200 matched pairs and 400 rows. The fixed split uses dates before
2015 in non-holdout cells for training and dates from 2015 in hashed holdout
cells for testing. The other 218 rows are excluded from evaluation. Adjacent
cells may remain correlated. A standardized logistic regression is evaluated
on 142 training rows and 40 test rows. See `ml/research/evaluation.json`
for metrics and the spatial-cell bootstrap interval.

The test ROC-AUC is about 0.62, with a wide interval. This measures separation
of reported days from matched unlabelled days in this sample. It cannot
establish real-world forecast skill, population prevalence, calibrated risk
or safe alert thresholds. The research model is deliberately not exported
to the operational inference service.

## Reproduce

From the repository root, using Python 3.12

```sh
python -m pip install -r ml/requirements.txt
python -m unittest discover -s ml/tests -v
python ml/evaluate_retrospective.py
```

To refresh the public data, subject to provider terms and rate limits

```sh
python ml/prepare_inventory.py
python ml/retrospective.py --fetch-weather
python ml/evaluate_retrospective.py
```

Refreshes can change the inventory and results. Weather requests are cached
under `ml/data/era5-cache`. Delete that cache deliberately when a fresh
reanalysis download is needed. The checked-in manifests record hashes.

## Next validation requirements

Obtain independently verified event and non-event coverage for the target
corridors, with observation windows and reporting completeness. Assemble
forecasts actually available at each issue time, local susceptibility and
rain-gauge data. Evaluate on independent regions and seasons, check
calibration and missed events, and obtain domain review before considering
any operational warning. The current research features differ from the
optional runtime model's as-of forecast schema.
