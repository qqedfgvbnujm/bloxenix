# Unified Bloxenix website

Deploy one Netlify site from this repository:

- Netlify site name / primary domain: `bloxenix` / `https://bloxenix.netlify.app`
- Production branch: `main`
- Base directory: `Bloxenix/web`
- Build command: leave empty
- Publish directory: `.`

The single site serves all public pages:

- `/` redirects to `/web`
- `/web` is the main Bloxenix Web application
- `/download` is the application download page
- `/download/<GAME_ID>` opens the same download page while preserving the requested game ID

`Bloxenix/web/_redirects` contains the Netlify rewrites required for these routes. The main page reads the game ID from the `/download/<GAME_ID>` path and retains legacy `?gameId=` / `?game=` query support.

## Existing Netlify sites

The old download-site source is retained for compatibility, but its page forwards visitors to the unified domain. The main web page also forwards visitors arriving through `bloxenix-web.netlify.app` to the canonical `bloxenix.netlify.app` address.

In Netlify, connect or rename the production site so its primary site name is `bloxenix`. Netlify site names must be available; repository changes alone cannot reserve or rename a Netlify site. Do not deploy the old `Bloxenix/download-site` folder as a separate production site.
