# Field report review

## Operator workflow

1. Open **Dashboard → Field report review**. Pending includes existing reports that have never been reviewed and reports explicitly reopened for correction.
2. Check the capture time, coordinates, report type and zone. **Locate on map** shows the submitted position. This coordinate may be inaccurate. Map imagery and terrain load from external providers and tile requests may disclose the viewed area.
3. Select **Review report**. Open the optional photo and check the history. Confirm the report with a trusted field contact or independent observation. Leave it pending if evidence is insufficient.
4. Choose **Verify report** or **Reject report**, record the basis for the decision and save. Avoid personal data in comments. To correct an earlier decision, reopen it with a reason, then record a new decision. The old one remains visible.
5. If another operator has already changed the report, reload the history and reassess. After a network timeout, check the revision before resubmitting.

A decision records an operator's assessment of one submission. It never authorizes a public warning, changes the experimental model, creates a training label or closes a road. Public zone counts still include all submissions.

## Access

| Operation | Required production token scopes |
| --- | --- |
| Submit a new report or retry a queued upload | `reports.write` |
| Read report list with current status and revision | `reports.read` |
| Read history or preview, save a decision | Both `reports.read` and `reports.review` |

Production verifies JWTs against the configured issuer and audience. Each decision records the token subject from that issuer. Use individual operator identities with stable subject IDs. Configure scopes at the identity provider. The dashboard Settings token is temporary and held in memory. The current policy grants reviewer access across the whole pilot area. Decide district-level permissions and separation of duties before expanding access.

In local dev and test profiles review endpoints are open and decisions use the fixed identity `local-demo`. Use synthetic records and an isolated local database only. Never expose those profiles publicly.

## API and storage

The Android JSON and multipart submission contracts are unchanged. Retrying the same client ID cannot overwrite a review. The report list adds `review_status` and `review_version`. Reports without history start at PENDING, version 0.

- `GET /api/v1/reports/{id}/reviews` returns decisions in descending revision order, including status, reason, reviewer and server time in Unix milliseconds.
- `POST /api/v1/reports/{id}/reviews` accepts a status, a nonblank reason up to 500 characters and the current revision. The example below verifies an initial submission.
- `GET /api/v1/reports/{id}/preview` returns a re-encoded JPEG up to 1200 pixels on its longest side, with no original metadata and a no-store cache directive. A missing file gives HTTP 404. Unsupported inputs can return HTTP 415. EXIF orientation is discarded. The original stays private and unmodified.

```json
{"status":"VERIFIED","reason":"District field team confirmed the road obstruction.","expected_version":0}
```

The server locks the report row, checks the current revision and appends one decision. A stale revision or invalid transition returns HTTP 409. Invalid fields return HTTP 400. Unknown reports return HTTP 404. The additive `report_reviews` table has a foreign key to the original report and a unique report/revision pair. The application exposes no edit or delete operation for decisions. Audit retention, database permissions and backup policy still need production review.

## Verification

Run `mvn test` at the repository root and `npm ci` followed by `npm run build` in web-dashboard.
The backend tests exercise the production filter chain with a test JWT decoder, concurrent writes, mandatory reasons, history, retries and preview decoding. H2 is used for automated tests. Repeat against staging PostgreSQL and a real identity provider before launch. Test photo orientation and a complete offline-to-online upload from a physical Android device.

## Road clearance

Reviewers can record a separate clearance for a verified road blockage.
[Road planning](ROAD_PLANNING.md) explains how closures affect the graph,
including the behaviour during a reopened review. Use rejection only when
the original report was incorrect.
