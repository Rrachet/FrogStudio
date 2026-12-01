// Netlify Function wrapper around the shared handler in api/submit-form.js
// (the same file Vercel uses), so the contact form sends email on both hosts.
const handler = require('../../api/submit-form.js');

exports.handler = async (event) => {
  let statusCode = 200;
  const headers = { 'Content-Type': 'application/json' };
  let body = '';
  const res = {
    status(code) { statusCode = code; return res; },
    setHeader(k, v) { headers[k] = v; },
    json(obj) { body = JSON.stringify(obj); return res; }
  };
  const raw = event.isBase64Encoded ? Buffer.from(event.body || '', 'base64').toString() : event.body;
  let parsed = {};
  try { parsed = raw ? JSON.parse(raw) : {}; } catch { parsed = Object.fromEntries(new URLSearchParams(raw || '')); }
  await handler({ method: event.httpMethod, body: parsed, headers: event.headers }, res);
  return { statusCode, headers, body };
};
