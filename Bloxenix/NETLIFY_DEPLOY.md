# Unified Bloxenix website

Deploy one Netlify site from this repository:

- Production branch: `main`
- Base directory: `Bloxenix`
- Build command: configured in `netlify.toml` as `npm run build:website`
- Publish directory: `.`

The single site contains:

- `/` — landing page (`index.html`)
- `/web` — main Bloxenix Web application (`web/index.html`)
- `/download` and `/download/<GAME_ID>` — download page (`web/download/index.html`)
- `/verify` — email confirmation result page (`verify.html`)

The root `_redirects` file provides the friendly routes. The root `netlify.toml` is the production configuration; do not deploy `Bloxenix/web` as a separate Netlify site because it depends on files and the serverless function in the parent directory.

## Required Netlify environment variables

Copy the names from `.env.example` into Netlify Site configuration → Environment variables. Do not commit real secret values.

- `TURNSTILE_SITE_KEY` — public Cloudflare Turnstile site key. The build script injects it into `web/index.html`. The build intentionally fails if it is missing.
- `TURNSTILE_SECRET_KEY` — private Cloudflare Turnstile secret key, used only by the Netlify function.
- `TURNSTILE_HOSTNAME` — expected hostname, normally `bloxenix.netlify.app` (or the production custom domain).
- `FIREBASE_WEB_APP_ID` — App ID of the Firebase **Web app** used for App Check token issuance.
- `FIREBASE_SERVICE_ACCOUNT_JSON` — service-account JSON for the Firebase project. Keep this value private.

The web app also uses its existing Firebase web configuration embedded in `web/index.html`. Firebase App Check must be configured for the same Firebase project and Web app. Do not enable Firebase enforcement until valid tokens are confirmed in App Check metrics.

## Files required by the unified site

- `index.html`, `assets/icons/ic_launcher.svg`
- `_redirects`, `netlify.toml`, `package.json`, `.env.example`
- `verify.html`, `captcha.html`
- `netlify/functions/app-check-token.js`
- `tools/inject-turnstile-site-key.js`
- `web/index.html`, `web/download/index.html`

The `web/netlify.toml` file is retained for reference/legacy use. The unified production deployment must use `Bloxenix/netlify.toml`.

## Existing Netlify sites

The old download-site source is retained as a compatibility redirect to the unified `/download` route. Visitors using `bloxenix-web.netlify.app` should be forwarded to `bloxenix.netlify.app/web`.

Netlify site names must be available; repository changes alone cannot reserve or rename a Netlify site.
