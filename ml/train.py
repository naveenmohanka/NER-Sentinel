"""Train an experimental next-24h classifier from independently labelled, as-of CSV data."""
import argparse
import csv
import hashlib
import json
import re
from datetime import datetime, timedelta, timezone
from pathlib import Path

import numpy as np
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import average_precision_score, brier_score_loss, roc_auc_score
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler

FEATURES = ("liquid_24h_mm", "liquid_72h_mm", "forecast_liquid_24h_mm", "elevation_m")


def instant(value):
    dt = datetime.fromisoformat(value.replace("Z", "+00:00"))
    if dt.tzinfo is None:
        raise ValueError("Timestamps must include a timezone")
    return dt.astimezone(timezone.utc)


def load_rows(path):
    rows = []
    seen = set()
    with path.open(newline="", encoding="utf-8") as stream:
        for row in csv.DictReader(stream):
            issued = instant(row["issued_at"])
            group = row["spatial_group"].strip()
            key = (group, issued)
            if not group or key in seen:
                raise ValueError("Missing group or duplicate group/issue time")
            seen.add(key)
            x = [float(row[f]) for f in FEATURES]
            label = row["event_next_24h"]
            if not all(np.isfinite(x)) or min(x[:3]) < 0 or x[1] < x[0] or label not in ("0", "1"):
                raise ValueError("Invalid feature or label")
            rows.append((issued, group, x, int(label)))
    return rows


def split(rows, cutoff, test_groups):
    # Leave a 24h gap so training label windows end before the holdout period.
    train = [r for r in rows if r[1] not in test_groups and r[0] + timedelta(hours=24) < cutoff]
    test = [r for r in rows if r[1] in test_groups and r[0] >= cutoff]
    for name, subset in (("train", train), ("test", test)):
        if len(subset) < 20 or len({r[3] for r in subset}) != 2:
            raise ValueError(f"{name} needs at least 20 rows and both labels")
    return train, test


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--csv", type=Path, required=True)
    parser.add_argument("--cutoff", required=True, help="UTC ISO timestamp")
    parser.add_argument("--test-groups", required=True, help="Comma-separated spatial holdout groups")
    parser.add_argument("--version", required=True)
    parser.add_argument("--provenance", required=True, help="Description of dataset and label collection")
    parser.add_argument("--out", type=Path, required=True, help="Output artifact prefix")
    args = parser.parse_args()
    if not re.fullmatch(r"[A-Za-z0-9_.-]{1,80}", args.version):
        parser.error("Version must contain only letters, digits, dot, dash or underscore")
    groups = {g.strip() for g in args.test_groups.split(",") if g.strip()}
    if not groups or not args.provenance.strip():
        parser.error("Holdout groups and dataset provenance are required")
    rows = load_rows(args.csv)
    if not groups <= {r[1] for r in rows}:
        parser.error("Unknown holdout group")
    train, test = split(rows, instant(args.cutoff), groups)
    x_train, y_train = np.array([r[2] for r in train]), np.array([r[3] for r in train])
    x_test, y_test = np.array([r[2] for r in test]), np.array([r[3] for r in test])
    model = make_pipeline(StandardScaler(), LogisticRegression(max_iter=2000, random_state=42))
    model.fit(x_train, y_train)
    probability = model.predict_proba(x_test)[:, 1]
    scaler, classifier = model.steps[0][1], model.steps[1][1]
    properties = {
        "schema_version": "1", "status": "EXPERIMENTAL", "model_version": args.version,
        "features": ",".join(FEATURES), "intercept": repr(float(classifier.intercept_[0]))
    }
    for i in range(len(FEATURES)):
        properties.update({f"weight.{i}": repr(float(classifier.coef_[0, i])),
                           f"mean.{i}": repr(float(scaler.mean_[i])),
                           f"scale.{i}": repr(float(scaler.scale_[i]))})
    metrics = {
        "status": "EXPERIMENTAL", "version": args.version, "provenance": args.provenance,
        "dataset_sha256": hashlib.sha256(args.csv.read_bytes()).hexdigest(),
        "cutoff": args.cutoff, "holdout_groups": sorted(groups),
        "train_rows": len(train), "test_rows": len(test),
        "excluded_rows": len(rows) - len(train) - len(test),
        "test_positive_rate": float(y_test.mean()),
        "roc_auc": float(roc_auc_score(y_test, probability)),
        "average_precision": float(average_precision_score(y_test, probability)),
        "brier_score": float(brier_score_loss(y_test, probability)),
    }
    args.out.parent.mkdir(parents=True, exist_ok=True)
    Path(str(args.out) + ".properties").write_text(
        "".join(f"{k}={v}\n" for k, v in properties.items()), encoding="ascii")
    Path(str(args.out) + ".metrics.json").write_text(json.dumps(metrics, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(metrics, indent=2))


if __name__ == "__main__":
    main()
