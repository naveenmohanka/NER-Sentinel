"""Evaluate weak event/background discrimination. No deployable artifact is produced."""
import argparse
import csv
import hashlib
import json
from pathlib import Path

import numpy as np
import sklearn
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (average_precision_score, balanced_accuracy_score, precision_score,
                             recall_score, roc_auc_score)
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler

from retrospective import FEATURES


def evaluate(path):
    with path.open(newline="", encoding="utf-8") as stream:
        rows = list(csv.DictReader(stream))
    train = [r for r in rows if r["split"] == "train"]
    test = [r for r in rows if r["split"] == "test"]
    train_cells, test_cells = {r["cell"] for r in train}, {r["cell"] for r in test}
    if not train or not test or train_cells & test_cells:
        raise ValueError("Empty or overlapping spatial splits")
    if max(r["date_utc"] for r in train) >= min(r["date_utc"] for r in test):
        raise ValueError("Temporal split overlap")
    if {r["pair_event_id"] for r in train} & {r["pair_event_id"] for r in test}:
        raise ValueError("Matched pair crosses splits")

    def arrays(subset):
        x = np.array([[float(r[f]) for f in FEATURES] for r in subset])
        y = np.array([int(r["reported_event"]) for r in subset])
        if not np.isfinite(x).all() or set(y) != {0, 1}:
            raise ValueError("Both labels and finite features required")
        return x, y

    x, y = arrays(train)
    xt, yt = arrays(test)
    model = make_pipeline(StandardScaler(), LogisticRegression(max_iter=2000, random_state=42))
    model.fit(x, y)
    score = model.predict_proba(xt)[:, 1]
    label = (score >= 0.5).astype(int)
    # Spatial-block bootstrap reflects some within-cell dependence.
    cells = sorted(test_cells)
    indexes = {c: np.array([i for i, r in enumerate(test) if r["cell"] == c]) for c in cells}
    rng = np.random.default_rng(42)
    aucs = []
    for _ in range(300):
        sample = np.concatenate([indexes[cells[i]] for i in rng.integers(0, len(cells), len(cells))])
        if len(set(yt[sample])) == 2:
            aucs.append(float(roc_auc_score(yt[sample], score[sample])))
    return {
        "status": "EXPLORATORY_WEAK_LABELS_NOT_OPERATIONAL",
        "dataset_sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
        "sklearn_version": sklearn.__version__, "features": list(FEATURES),
        "train_rows": len(train), "test_rows": len(test),
        "train_cells": len(train_cells), "test_cells": len(test_cells),
        "excluded_split_rows": sum(r["split"] == "excluded_split" for r in rows),
        "roc_auc": float(roc_auc_score(yt, score)),
        "roc_auc_cell_bootstrap_95_interval": [float(v) for v in np.quantile(aucs, [0.025, 0.975])] if aucs else None,
        "average_precision": float(average_precision_score(yt, score)),
        "balanced_accuracy_at_0_5": float(balanced_accuracy_score(yt, label)),
        "precision_at_0_5": float(precision_score(yt, label, zero_division=0)),
        "recall_at_0_5": float(recall_score(yt, label, zero_division=0)),
        "interpretation": "Classifies reported days versus matched unlabelled days in ERA5. "
                          "Background is not verified absence. Metrics do not measure operational "
                          "landslide forecast skill or calibrated event probability."
    }


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--data", type=Path, default=Path("ml/research/event_background_era5.csv"))
    p.add_argument("--out", type=Path, default=Path("ml/research/evaluation.json"))
    args = p.parse_args()
    report = evaluate(args.data)
    args.out.write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
