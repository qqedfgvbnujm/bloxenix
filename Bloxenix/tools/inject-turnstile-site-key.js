const fs = require('node:fs');
const path = require('node:path');

const siteKey = (process.env.TURNSTILE_SITE_KEY || '').trim();
if (!siteKey) {
  throw new Error('Missing TURNSTILE_SITE_KEY. Set it in Netlify environment variables before deploying.');
}
if (!/^[A-Za-z0-9_-]{10,}$/.test(siteKey)) {
  throw new Error('TURNSTILE_SITE_KEY has an unexpected format. Check the Cloudflare Turnstile site key.');
}

const htmlPath = path.join(__dirname, '..', 'web', 'index.html');
const html = fs.readFileSync(htmlPath, 'utf8');
const declaration = /const TURNSTILE_SITE_KEY = ['"][^'"]*['"];/;
if (!declaration.test(html)) {
  throw new Error('Could not find TURNSTILE_SITE_KEY declaration in web/index.html.');
}
const updated = html.replace(declaration, 'const TURNSTILE_SITE_KEY = ' + JSON.stringify(siteKey) + ';');
fs.writeFileSync(htmlPath, updated, 'utf8');
console.log('Injected the public Cloudflare Turnstile site key into the web build.');
