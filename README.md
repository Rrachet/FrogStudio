# Frog Studios

> A brand-building platform for Frog Studios. It combines the studio website, a free **Brand DNA** report generator, a **client intelligence dashboard** where clients track how their posts, videos and campaigns perform, and an **analyst & admin console**. The backend is a Java (Spring Boot) API and the frontend is plain JavaScript.

[![Java](https://img.shields.io/badge/Backend-Java%2021%20%2F%20Spring%20Boot-6DB33F?logo=springboot&logoColor=white)](backend/)
[![PostgreSQL](https://img.shields.io/badge/DB-PostgreSQL-4169E1?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

## The platform

| Area | Page | Who | What it does |
|---|---|---|---|
| Studio website | `index.html` | Everyone | Portfolio, services, contact form, and the Frog Platform section |
| Brand DNA | `brand-dna.html` | Everyone (free) | Upload a logo and answer questions to get an archetype, colour psychology, personality map, voice guide, six-strand DNA score and quick wins. Brand Architecture and the full proposal stay locked behind **Contact Frog Studios** |
| Client dashboard | `dashboard.html` | Clients | KPIs with period-over-period change, trend chart, platform breakdown, per-post performance, marketing-idea verdicts and analyst notes |
| Studio console | `console.html` | Analysts, admins | Analysts log content and metrics and publish insights for their assigned clients. Admins also manage leads, Brand DNA reports (review the studio draft, then unlock it), accounts and analyst assignments |
| Legal | `terms.html`, `privacy.html` | Everyone | Terms & Conditions and a Privacy Policy written for India (DPDP Act 2023) |

### Quick start (Java platform)

Requires Java 21 and Maven.

```bash
cd backend
SEED_DEMO=true ADMIN_EMAIL=you@example.com ADMIN_PASSWORD=change-me-please mvn spring-boot:run
```

Open http://localhost:8080. With `SEED_DEMO=true` you can sign in as `client@demo.frogstudios.in`, `analyst@demo.frogstudios.in` or `admin@demo.frogstudios.in` (password `frog-demo-2026`). Data is stored in an H2 file under `backend/data/` unless `DATABASE_URL` points at PostgreSQL.

Run the tests with `cd backend && mvn test`.

### Deploying

* **Render + Supabase (recommended):** `render.yaml` creates a Docker web service built from `Dockerfile`, which serves the site and the API from one origin. The database is Supabase Postgres: set `DATABASE_URL` to the project's **Session pooler** connection string (Supabase dashboard → Connect; port 5432, `?sslmode=require`). `DB_SCHEMA=frog` keeps every platform table in a `frog` schema, so the platform can share a Supabase project with other apps; Flyway creates the schema and tables on first start. Also set `ADMIN_EMAIL` and `ADMIN_PASSWORD`. `JWT_SECRET` is generated for you.
* **Live site:** https://frogstudio.onrender.com is a free Render static site (built from `main`, publishing only the site files) that calls the API directly; its origin is in the backend's `CORS_ALLOWED_ORIGINS`.
* **Platform:** the API and a full copy of the site run at https://frog-studios.onrender.com. Netlify (`netlify.toml`) and Vercel (`vercel.json`) serve the static site and proxy `/api/*` to it, so Brand DNA, login and the dashboards work on those domains too. The contact form keeps using each host's own `/api/submit-form` function. On Render's free plan the service sleeps when idle, so the first API call after a quiet spell can take about a minute.

All settings are documented in `.env.example` and `backend/src/main/resources/application.yml`.

### API at a glance

| Method & path | Access |
|---|---|
| `GET /api/brand-dna/options`, `POST /api/brand-dna`, `GET /api/brand-dna/{id}`, `POST /api/brand-dna/{id}/unlock` | Public (rate-limited) |
| `POST /api/contact` (alias `/api/submit-form`) | Public (rate-limited) |
| `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/password` | Login / signed-in |
| `GET /api/client/dashboard?days=30` | Client (own data only) |
| `/api/analyst/**`: clients, dashboards, content, metrics, notes | Analyst (assigned clients) or admin |
| `/api/admin/**`: overview, users, leads, Brand DNA reports | Admin |

---

## Original website (Node/Express)

The sections below describe the original static site and its optional Node contact-form service, which still work unchanged.

### Overview

Frog Studios is a conversion-focused studio website built around a bold visual identity, responsive layouts, animated sections, portfolio media, custom interactions, and a contact workflow.

The frontend is static HTML/CSS/JavaScript. The optional Express service handles contact-form submission and integrations with Google Sheets and Gmail.

## Features

- Responsive studio website
- Animated hero and scroll-reveal interactions
- Custom cursor and interactive portfolio cards
- Image and video portfolio support
- Mobile navigation
- Contact form with client-side submission flow
- `POST /api/submit-form` contact endpoint
- Google Sheets lead capture through Apps Script
- Optional Gmail notifications through Nodemailer
- `GET /api/health` health endpoint
- Environment-based configuration for secrets

## Architecture

```text
HTML / CSS / JavaScript
          |
          | POST /api/submit-form
          v
   Node.js + Express
       |         |
       |         +--------> Gmail / Nodemailer (optional)
       |
       +------------------> Google Apps Script
                                  |
                                  v
                            Google Sheets
```

See [ARCHITECTURE.md](ARCHITECTURE.md) for the system design and data flow.

## Tech Stack

| Layer | Technology |
|---|---|
| Frontend | HTML5, CSS3, JavaScript |
| Styling | Responsive CSS, CSS variables, animations |
| Backend | Node.js, Express |
| Lead capture | Google Apps Script, Google Sheets |
| Email | Nodemailer, Gmail SMTP |
| Hosting | Vercel / static hosting compatible with the frontend |

## Project Structure

```text
.
├── index.html
├── frog extra.html
├── server.js
├── netlify.toml
├── package.json
├── package-lock.json
├── .env.example
├── GOOGLE_SHEETS_SETUP.md
├── EMAIL_SETUP.md
├── NETLIFY_TESTPLAN.md
└── contact-form-submit-test.ps1
```

## Local Development

```bash
npm install
npm start
```

For development with automatic restarts:

```bash
npm run dev
```

If you are using the static page directly, open `index.html` or the configured main page. The Express API runs on the port defined by `PORT`, defaulting to `3000`.

### Environment variables

Copy `.env.example` to `.env` and configure the integrations you need.

Never commit `.env` or real credentials.

## API

### `GET /api/health`

Returns the current server and integration configuration state.

### `POST /api/submit-form`

Accepts contact-form data such as:

```json
{
  "name": "Jane Doe",
  "company": "Example Co",
  "email": "jane@example.com",
  "phone": "+91 9000000000",
  "service": "Brand Strategy",
  "budget": "₹1L - ₹3L",
  "message": "We need a new brand identity."
}
```

The Google Sheets integration expects:

```text
Timestamp | Name | Company | Email | Phone | Service | Budget | Message
```

## Verification

The repository includes local validation and contact-form test documentation. Historical testing recorded successful validation for missing required fields, while some integration scenarios returned server errors and require re-testing with the production integration credentials.

This distinction is intentional: the repository does not claim a production integration is fully verified unless it has actually been tested against the configured deployment.

## Deployment

The frontend can be deployed as a static site. The Express API requires a Node-capable deployment such as Vercel's server runtime or another backend host.

Before production deployment:

- Configure environment variables
- Verify the Google Apps Script URL
- Verify Gmail credentials if email notifications are enabled
- Test `/api/health`
- Test valid and invalid form submissions
- Confirm Google Sheets writes
- Confirm email delivery if enabled

See [DEPLOYMENT_CHECKLIST.md](DEPLOYMENT_CHECKLIST.md).

## Security

- Keep `.env` and credentials out of source control.
- Use environment variables for Google and email configuration.
- Validate and sanitize public form input.
- Add rate limiting and spam protection before high-volume production use.
- Do not expose provider credentials in frontend JavaScript.

## Roadmap

- [ ] Add automated API tests to CI
- [ ] Add stronger email validation
- [ ] Add rate limiting and bot protection
- [ ] Add Lighthouse accessibility/performance checks
- [ ] Add production screenshots
- [ ] Add structured logging
- [ ] Add deployment status to CI

## Documentation

- [Architecture](ARCHITECTURE.md)
- [Deployment Checklist](DEPLOYMENT_CHECKLIST.md)
- [Contributing](CONTRIBUTING.md)
- [Code of Conduct](CODE_OF_CONDUCT.md)
- [License](LICENSE)

## Author

**Amarnath Mishra** — Software Engineer and product-focused developer.

[GitHub](https://github.com/Rrachet)
