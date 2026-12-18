// Where the Frog Studios platform API lives.
// Empty string = same origin (the Spring Boot server serves the site and the API together).
// If the static site is hosted elsewhere (e.g. Netlify) and the API on Render, set the API URL here,
// e.g. 'https://frog-studios.onrender.com', and add the site's origin to CORS_ALLOWED_ORIGINS.
// Netlify and Vercel proxy /api/* to Render (netlify.toml, vercel.json), so this stays empty there.
window.FROG_API_BASE = window.FROG_API_BASE || '';
