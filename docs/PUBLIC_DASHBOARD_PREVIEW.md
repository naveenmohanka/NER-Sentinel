# Public dashboard preview

The optional preview displays public pilot zones and the road network. It has no
report submission, officer review, notification controls or authentication flow.
The normal dashboard remains the default build.

Set these variables on a separate dashboard service before building:

- `NEXT_PUBLIC_READ_ONLY_PREVIEW=true`
- `NEXT_PUBLIC_API_BASE_URL=/api/preview`
- `NER_PREVIEW_API_ORIGIN=https://YOUR-PUBLIC-PREVIEW-API`

The server proxy accepts only GET requests for the two public endpoints. It does
not forward client credentials. Use an HTTPS origin without a path, query or
credentials. The public API must expose only information suitable for anonymous
viewing. The preview does not change the API's CORS or authentication settings.

On Render, use the `web-dashboard` root directory, Node 24, build command
`npm ci && npm run build`, and start command
`npm run start -- --hostname 0.0.0.0 --port $PORT`. Use `/` for the health
check. Rebuild after changing the public build-time variables. Verify the map
and zone feed, and confirm that requests for reports and writes are rejected.
The preview is not a substitute for the authenticated staging dashboard.
