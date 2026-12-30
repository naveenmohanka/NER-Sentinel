# NER Sentinel command centre

The Next.js dashboard presents the configured backend's field reports, review
state, Gangtok sample zones, road network, historical evidence and
officer-reviewed notices. Counts are derived only from successful API
responses. When a feed is loading, disconnected or access-denied, counts remain
unavailable rather than reporting a false zero.

## Local preview

From the repository root, with Java, Python 3.10+, Node.js and npm installed:

```sh
python tools/dashboard_preview.py --sample
```

If npm dependencies already exist from a successful install in this worktree:

```sh
python tools/dashboard_preview.py --sample --reuse-dashboard-deps
```

The runner builds the actual backend and dashboard and binds both to random
loopback ports. It opens the local URL and waits for Enter before stopping the
servers. The `--sample` flag seeds three **synthetic** reports into a disposable
in-memory database; the top bar identifies this as a synthetic demo. One
sample road/landslide report is verified through the actual review API to
create a pending alert candidate. Push delivery, environmental requests and
experimental inference are disabled. Without `--sample`, the local database
starts empty. No existing Android reports, production credentials or servers
are accessed. Do not expose the dev preview to other networks.

## Dashboard

- Overview: API-derived report counts, pilot-zone conditions, satellite/outline
  map, optional terrain, report markers and access to the review queue.
- Live situation: the same real report feed, with search, review-status
  filtering and map focus. Past mock incident lists are not displayed.
- Report hazard: JSON without a photo or multipart with a JPEG/PNG up to 10 MB.
  Unconfirmed submissions retain the client ID until the fields change.
- Road planning: the existing Gangtok mapped network and closure-aware route
  comparison, with coverage caveats and a selectable schematic.
- Risk assessment: district records, historical model archive and static NASA
  susceptibility grid. These are not real-time operational warning levels.
- Alerts & status: current candidates and notices, multilingual messages,
  officer review history, explicit approval/cancellation.
- Response coordination: real report/alert activity and links to the available
  review actions. No fabricated responder counts, shelter availability or dispatch.
- Connection settings: short-lived API token in browser memory only.

Map imagery and terrain tiles rely on the external providers already used by
the project. Outline mode can display the API's geometries without those tiles.
The pilot does not establish travel safety or dispatch emergency services.

## Regular development

Set `NEXT_PUBLIC_API_BASE_URL` to the intended backend origin in the local
environment. In `web-dashboard`, run `npm ci`, `npm run dev` or
`npm run build`. The default API is localhost:8080. Production authorization
and deployment remain separate integration tasks.

Checks: `npm run lint`, `npm run build`, and the root Python tool tests.
