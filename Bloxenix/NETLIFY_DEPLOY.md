# Unified Bloxenix website

Deploy one Netlify site from this repository:

- Netlify site name / primary domain: `bloxenix` / `https://bloxenix.netlify.app`
- Production branch: `main`
- Base directory: `Bloxenix`
- Build command: leave empty
- Publish directory: `.`

The single site contains all three pages:

- `/` — Bloxenix information / landing page
- `/web` — main Bloxenix Web application (`web/index.html`)
- `/download` — application download page (`download/index.html`)
- `/download/<GAME_ID>` — the same download page with the requested game ID preserved

The root `_redirects` file rewrites `/web` and `/download` routes to their respective HTML files without changing the address shown in the browser. The download page reads IDs from `/download/<GAME_ID>` and also accepts legacy `?gameId=` / `?game=` query parameters.

## Existing Netlify sites

The old download-site source is retained as a compatibility redirect to the unified `/download` route. Visitors using `bloxenix-web.netlify.app` are forwarded to `bloxenix.netlify.app/web`.

In Netlify, connect or rename the production site so its primary site name is `bloxenix`. Netlify site names must be available; repository changes alone cannot reserve or rename a Netlify site. Do not deploy `Bloxenix/web` or `Bloxenix/download-site` as separate production sites.
