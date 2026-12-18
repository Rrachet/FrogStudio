// Where the Frog Studios platform API lives.
// Empty string = same origin: the Spring Boot server (frog-studios.onrender.com) serves the site
// and the API together, and Netlify/Vercel proxy /api/* to it (netlify.toml, vercel.json).
// The free static copy of the site (frogstudio.onrender.com) has no proxy, so it calls the API
// directly; that origin is listed in the backend's CORS_ALLOWED_ORIGINS.
(function () {
  var direct = { 'frogstudio.onrender.com': 'https://frog-studios.onrender.com' };
  window.FROG_API_BASE = window.FROG_API_BASE || direct[location.hostname] || '';
})();
