const { initializeApp, cert, getApps } = require('firebase-admin/app');
const { getAppCheck } = require('firebase-admin/app-check');

exports.handler = async (event) => {
  if (event.httpMethod !== 'POST') {
    return { statusCode: 405, headers: { Allow: 'POST' }, body: 'Method not allowed' };
  }

  try {
    const { token, action } = JSON.parse(event.body || '{}');
    const secret = process.env.TURNSTILE_SECRET_KEY;
    const expectedHostname = (process.env.TURNSTILE_HOSTNAME || 'bloxenix.netlify.app').toLowerCase();
    const appId = process.env.FIREBASE_WEB_APP_ID;
    const serviceAccountJson = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;

    if (!secret || !appId || !serviceAccountJson) {
      return { statusCode: 503, body: JSON.stringify({ error: 'Security verification is not configured.' }) };
    }
    if (typeof token !== 'string' || token.length < 1 || token.length > 2048 || action !== 'appcheck') {
      return { statusCode: 400, body: JSON.stringify({ error: 'Invalid verification request.' }) };
    }

    const form = new URLSearchParams();
    form.set('secret', secret);
    form.set('response', token);
    const verificationResponse = await fetch('https://challenges.cloudflare.com/turnstile/v0/siteverify', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: form.toString()
    });
    if (!verificationResponse.ok) {
      return { statusCode: 502, body: JSON.stringify({ error: 'Could not verify the security challenge.' }) };
    }

    const verification = await verificationResponse.json();
    if (!verification.success ||
        verification.hostname !== expectedHostname ||
        verification.action !== 'appcheck') {
      return { statusCode: 403, body: JSON.stringify({ error: 'Security verification failed. Please try again.' }) };
    }

    const serviceAccount = JSON.parse(serviceAccountJson);
    const app = getApps().length
      ? getApps()[0]
      : initializeApp({ credential: cert(serviceAccount) });
    const appCheckToken = await getAppCheck(app).createToken(appId);

    return {
      statusCode: 200,
      headers: { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' },
      body: JSON.stringify({
        token: appCheckToken.token,
        expireTimeMillis: Date.now() + appCheckToken.ttlMillis
      })
    };
  } catch (error) {
    console.error('App Check token issuance failed:', error);
    return { statusCode: 500, body: JSON.stringify({ error: 'Security verification is temporarily unavailable.' }) };
  }
};
