# Bloxenix website on Netlify

The whole website (all 4 pages) is self-contained in **`Bloxenix/web`**.
That folder is the publish root: a ZIP of its contents can be imported into Netlify as-is.

| URL | File in `web/` |
|---|---|
| `/` | `landing.html` (forced rewrite in `_redirects`) |
| `/web`, `/web/*` | `index.html` (Bloxenix Web app) |
| `/download`, `/download/<GAME_ID>` | `download/index.html` |
| `/verify` (and `/verify.html`) | `verify.html` |

Also served: `/captcha.html` (Android Turnstile captcha), `/assets/icons/ic_launcher.svg`,
`/.netlify/functions/app-check-token` (Netlify function).

## Contents of `Bloxenix/web`

```
web/
├── landing.html                       # /
├── index.html                         # /web
├── download/index.html                # /download, /download/<GAME_ID>
├── verify.html                        # /verify
├── captcha.html                       # used by the Android app
├── assets/icons/ic_launcher.svg
├── _redirects                         # routes for the 4 pages
├── _headers                           # security headers (also works for drag-and-drop)
├── netlify.toml                       # build command, publish ".", functions dir
├── package.json                       # firebase-admin for the function, build script
├── tools/inject-turnstile-site-key.js # injects TURNSTILE_SITE_KEY into index.html at build
├── netlify/functions/app-check-token.js
└── .env.example                       # names of the required environment variables
```

## Option A — Git deploy (recommended, everything works)

- Repository: `qqedfgvbnujm/bloxenix`, production branch `main`
- **Base directory: `Bloxenix/web`** (build command and publish dir come from `web/netlify.toml`)
- Set the environment variables below.

An existing site with Base directory `Bloxenix` still works: `Bloxenix/netlify.toml`
builds and publishes the `web` folder.

## Option B — ZIP import / drag-and-drop (static only)

Use the ready archive `Bloxenix/bloxenix.zip` (rebuilt by the
"Package Bloxenix website ZIP" workflow from `Bloxenix/web`; the public
`TURNSTILE_SITE_KEY` repository secret is injected into the ZIP copy of `index.html`),
or zip the **contents** of `Bloxenix/web` yourself (`index.html` must be at the ZIP root):

```bash
cd Bloxenix/web && zip -r ../bloxenix-site.zip . -x 'node_modules/*'
```

Limitations of drag-and-drop: no build runs and Netlify Functions with npm dependencies
are not deployed, so `/.netlify/functions/app-check-token` (Turnstile → Firebase App Check)
will not work. If you zip by hand, replace `YOUR_CLOUDFLARE_TURNSTILE_SITE_KEY` in
`index.html` first. For full functionality use Option A or `netlify deploy --build`
from `Bloxenix/web`.

## Required Netlify environment variables

- `TURNSTILE_SITE_KEY` — public Cloudflare Turnstile site key (build fails if missing).
- `TURNSTILE_SECRET_KEY` — private Turnstile secret, used only by the function.
- `TURNSTILE_HOSTNAME` — normally `bloxenix.netlify.app` (or the custom domain).
- `FIREBASE_WEB_APP_ID` — Firebase **Web app** ID used for App Check tokens.
- `FIREBASE_SERVICE_ACCOUNT_JSON` — Firebase service-account JSON (keep private).

Do not enable Firebase App Check enforcement until valid tokens appear in App Check metrics.
