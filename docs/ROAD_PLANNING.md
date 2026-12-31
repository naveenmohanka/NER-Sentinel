# Gangtok road planning pilot

Open **Dashboard → Gangtok road planner** or **Road Planning**. Select A and B using
the menus, or use **Pick A** and **Pick B** on the north-up road diagram. A tap
selects the nearest graph node within 100 m. Check the selected coordinates in
the menus. The default pair demonstrates a section of Tibet Road.

This is an operator exercise. Do not use it for navigation or dispatch. There is no
live road authority feed, field validation, slope hazard penalty, bridge capacity
check, travel time model or shelter suitability assessment. A short route can be
unsafe. Inspect access and conditions with local authorities before travel.

## Verified blockages

1. Android submits `road_blockage` and the website submits `ROAD_BLOCKED`.
   Unreviewed reports contribute to a pending count near the pilot area. They
   cannot close a road. A landslide by itself does not establish a blockage.
2. In **Field report review**, examine the position and evidence, verify the
   obstruction independently and record the decision. A verified report excludes
   every segment within 35 m of its submitted position, in both directions.
   The distance uses the closest point along each polyline in a local projection.
   This is a conservative pilot assumption, not a calibrated GPS uncertainty model.
   It can affect several switchbacks or vertically separated roads. A wrong report
   position can still miss the intended road.
3. An unmatched verified report inside the bounding box suspends all route results.
   Reports just outside the boundary are considered if they affect a mapped segment.
   There is no coverage beyond this extract.
4. Reopening a review preserves its last exclusion. Rejecting an erroneous report
   removes its effect. For a genuine obstruction that has ended, confirm the
   reopening independently, open the verified report and choose **Record road
   clearance**. Enter a reason, then **Confirm road clearance**. This leaves the
   incident verified and releases only that report's current revision. Other reports
   at the same site still apply. A new verification requires a new clearance.
   No closure expires automatically. Review old records before each exercise.

## Data and routing

The [derived road database](../src/main/resources/gangtok-roads.json) is
© [OpenStreetMap contributors](https://www.openstreetmap.org/copyright),
available under [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/).
This licence notice applies to the derived database. The source is a
[Gangtok OSM XML extract](https://api.openstreetmap.org/api/0.6/map?bbox=88.585,27.300,88.630,27.350)
retrieved 30 December 2026. The extract covers 88.585–88.630° E and
27.300–27.350° N. It contains 1,017 derived segments from 199 ways and
1,009 selectable nodes. It represents a subset of the recorded roads.

The builder selects road classes listed in [the importer](../tools/build_gangtok_roads.py),
excludes mapped barriers and restricted access, trims to in-bounds nodes and splits
ways at shared nodes and roughly every 120 m. Only shared node IDs connect roads.
It respects ordinary one-way tags, reverse ways and implicit roundabout direction.
There were no turn restriction relations in the export. The importer stops for
manual review if restrictions are present. Missing tags and local vehicle rules
remain important limitations. Retain the coordinates as longitude, latitude.

To rebuild from a trusted local OSM XML export with the same bounds, run
`python tools/build_gangtok_roads.py path/to/export.osm YYYY-MM-DD`
with the actual retrieval date. The raw XML contains contributor metadata and
should stay outside the repository. Inspect changes to topology, endpoint IDs,
attribution and test expectations before publishing. The snapshot stores its
source hash and no OSM editor identities.

Dijkstra's algorithm minimizes the sum of rounded segment lengths. The planner
also omits each segment of the shortest route in turn and returns the shortest
distinct reachable alternative. Routes may overlap. This calculation is intended
for the bounded pilot graph. Both paths honor the same closure set.

## API and checks

| Endpoint | Access and behaviour |
| --- | --- |
| GET `/api/v1/roads/network` | Public graph, attribution, bounding box and source hash |
| GET `/api/v1/roads/plan?from=603492781&to=1430261902` | Requires reports.read. Returns routes and current exclusions as zero-based edge indices for the matching graph |
| GET or POST `/api/v1/reports/{id}/clearances` | Requires reports.read and reports.review. POST uses expected_version and reason. Stale or duplicate clearance returns HTTP 409 |

The dashboard checks every 20 seconds while visible. It suppresses routes on a
failed request or graph mismatch. The planner returns HTTP 400 for unknown or
identical endpoints. NO_ROUTE and UNMATCHED_BLOCKAGE contain no paths.
The local dev profile is unauthenticated. Use synthetic test data only.

For a reproducible **synthetic test** in an isolated empty database, submit a road
blockage at 27.3335593° N, 88.6162829° E. With the default pair the first path
is 822 m. After verification three segments are excluded and the shortest path
is 1,766 m. Record clearance to restore the original path. These numbers are
test expectations for this snapshot, not information about a real incident.

Run `mvn test` and, in web-dashboard, `npm ci` followed by `npm run build`.
Before expanding coverage, validate road alignments, directions and restrictions
locally, calibrate positional tolerance, add data freshness policies and
load-test routing with larger extracts and multiple operators.
