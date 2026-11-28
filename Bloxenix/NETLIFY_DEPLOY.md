# Netlify deployment

Deploy both sites from the repository `qqedfgvbnujm/bloxenix`, using the `main` branch.

## 1. Download / project information site

- Netlify site name: `bloxenix-download`
- Production branch: `main`
- Base directory: `Bloxenix/download-site`
- Build command: leave empty
- Publish directory: `.`
- Config file: `Bloxenix/download-site/netlify.toml`
- Expected address: https://bloxenix-download.netlify.app

This page contains the Bloxenix overview, a link to the Android release page on GitHub, and a link to the web client.

## 2. Bloxenix Web client

- Netlify site name: `blocenix-web`
- Production branch: `main`
- Base directory: `Bloxenix/web`
- Build command: leave empty
- Publish directory: `.`
- Config file: `Bloxenix/web/netlify.toml`
- Expected address: https://blocenix-web.netlify.app

The existing `Bloxenix/web/index.html` client is preserved; only Netlify security headers/configuration were added.

## Important

The repository changes do not create or claim Netlify sites automatically. In Netlify, create/import each site from this GitHub repository and apply the settings above. The requested `.netlify.app` names must be available in the Netlify account. The Android download button points to GitHub Releases; publish a release containing the APK before announcing it as available.
