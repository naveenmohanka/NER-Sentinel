# Environmental inputs and experimental model

## Data flow

The backend fetches Open-Meteo hourly rain and showers for the three illustrative
Gangtok zone centres. It sums the preceding 24 and 72 complete hourly intervals
and the next 24 hourly intervals. These are model-derived estimates and forecasts.
Snow is excluded. The elevation endpoint supplies Copernicus DEM height in metres.
Values describe a point, and do not establish slope stability throughout a zone.

The API returns the source, retrieval time and latest complete UTC hour. Missing
intervals, failed elevation, cached or stale data cannot produce a model estimate.
The previous snapshot remains visible with its status after a failed refresh.
Requests run every 30 minutes by default. Zone boundaries remain illustrative. Baseline susceptibility comes from the
[NASA centre pixel](SIKKIM_EVIDENCE.md) on an ordinal scale of 1 to 5. No official warning or operational risk classification is issued.

Local dev enables the feed. Production defaults to disabled. Set
SENTINEL_ENVIRONMENT_ENABLED=true only where the Open-Meteo terms apply. The free
API is for non-commercial use and has limits. Review the terms for deployment:
https://open-meteo.com/en/terms . For commercial use, configure an appropriately
licensed provider before enabling the feed. Attribution is displayed in the map.
The elevation source is documented at https://open-meteo.com/en/docs/elevation-api .
Weather definitions are at https://open-meteo.com/en/docs .

## Experimental training

Install dependencies with `python -m pip install -r ml/requirements.txt`.
Supply a CSV with these columns:

- issued_at: timezone-aware ISO timestamp of the forecast issue
- spatial_group: independent spatial block identifier
- liquid_24h_mm, liquid_72h_mm, forecast_liquid_24h_mm, elevation_m
- event_next_24h: independently verified binary outcome for the following 24 hours

Use historical as-of forecasts and estimates available at issue time. Do not use
later observations as forecasts. Negative labels require credible observation
coverage. A landslide inventory alone cannot establish negative examples.
NASA's public landslide inventory can inform positive-event discovery, subject to
coverage and reporting bias. Review https://science.nasa.gov/svs/global-landslide-catalog-update-2019/ .

Example command, using your own reviewed dataset and predefined spatial blocks

```sh
python ml/train.py --csv ml/data/reviewed.csv --cutoff 2024-01-01T00:00:00Z \
  --test-groups heldout_block --version research-v1 --provenance "Reviewed inventory and as-of forecasts" \
  --out ml/artifacts/research-v1
```

The script trains a standardized logistic regression baseline, holds out both time
and spatial groups, and leaves a 24-hour label-window gap. It writes portable model
parameters plus metrics and a dataset hash. Review ROC-AUC, average precision,
Brier score, prevalence and excluded rows. These metrics alone do not establish
scientific validity. Test additional regions, seasons, reporting bias, calibration,
false negatives and local operational thresholds with domain experts.

To try an independently reviewed artifact in research mode, set
SENTINEL_MODEL_EXPERIMENTAL_ENABLED=true and SENTINEL_MODEL_PATH to the properties
file, and enable the environmental feed. The API labels the output
EXPERIMENTAL_MODEL. It does not authorize alerts. No trained operational model or verified binary
forecast dataset is bundled. The synthetic CI test verifies the pipeline only.

## Verification

Run `mvn test` for deterministic parser, cache and inference tests and
`python -m unittest discover -s ml/tests -v` for the training smoke test.
To check the public endpoints when network access and terms permit, run
`SENTINEL_LIVE_SMOKE=true mvn -Dtest=OpenMeteoLiveTest test` on a Unix shell.
The CI network smoke job is informational because provider availability and rate
limits are external dependencies.

## Regional historical study

The [retrospective study](RETROSPECTIVE_STUDY.md) uses a real NASA GLC snapshot
and ERA5 reanalysis. Its matched backgrounds are unlabelled, so its evaluation
does not validate operational forecasts. The research classifier is separate
from the optional as-of model export described above.
