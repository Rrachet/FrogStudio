-- Frog Studios platform schema. Written to run on PostgreSQL and on H2 in PostgreSQL mode.

CREATE TABLE app_user (
    id              BIGSERIAL PRIMARY KEY,
    email           VARCHAR(254) NOT NULL UNIQUE,
    password_hash   VARCHAR(100) NOT NULL,
    full_name       VARCHAR(120) NOT NULL,
    role            VARCHAR(20)  NOT NULL,
    company_name    VARCHAR(160),
    industry        VARCHAR(80),
    website         VARCHAR(300),
    analyst_id      BIGINT REFERENCES app_user(id),
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP    NOT NULL,
    last_login_at   TIMESTAMP
);
CREATE INDEX idx_user_analyst ON app_user(analyst_id);
CREATE INDEX idx_user_role ON app_user(role);

CREATE TABLE content_item (
    id              BIGSERIAL PRIMARY KEY,
    client_id       BIGINT       NOT NULL REFERENCES app_user(id),
    title           VARCHAR(200) NOT NULL,
    platform        VARCHAR(20)  NOT NULL,
    format          VARCHAR(20)  NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    url             VARCHAR(500),
    published_on    DATE,
    hypothesis      VARCHAR(1000),
    verdict         VARCHAR(20)  NOT NULL DEFAULT 'TESTING',
    created_by      BIGINT REFERENCES app_user(id),
    created_at      TIMESTAMP    NOT NULL,
    updated_at      TIMESTAMP    NOT NULL
);
CREATE INDEX idx_content_client ON content_item(client_id);

-- Cumulative (lifetime-to-date) numbers for one piece of content, captured on a given day.
CREATE TABLE metric_snapshot (
    id              BIGSERIAL PRIMARY KEY,
    content_id      BIGINT  NOT NULL REFERENCES content_item(id) ON DELETE CASCADE,
    captured_on     DATE    NOT NULL,
    impressions     BIGINT  NOT NULL DEFAULT 0,
    reach           BIGINT  NOT NULL DEFAULT 0,
    views           BIGINT  NOT NULL DEFAULT 0,
    likes           BIGINT  NOT NULL DEFAULT 0,
    comments        BIGINT  NOT NULL DEFAULT 0,
    shares          BIGINT  NOT NULL DEFAULT 0,
    saves           BIGINT  NOT NULL DEFAULT 0,
    clicks          BIGINT  NOT NULL DEFAULT 0,
    leads           BIGINT  NOT NULL DEFAULT 0,
    spend           NUMERIC(14,2) NOT NULL DEFAULT 0,
    recorded_by     BIGINT REFERENCES app_user(id),
    created_at      TIMESTAMP NOT NULL,
    CONSTRAINT uq_snapshot_day UNIQUE (content_id, captured_on)
);
CREATE INDEX idx_snapshot_content ON metric_snapshot(content_id, captured_on);

CREATE TABLE analyst_note (
    id              BIGSERIAL PRIMARY KEY,
    client_id       BIGINT       NOT NULL REFERENCES app_user(id),
    author_id       BIGINT       NOT NULL REFERENCES app_user(id),
    kind            VARCHAR(20)  NOT NULL,
    title           VARCHAR(200) NOT NULL,
    body            TEXT         NOT NULL,
    created_at      TIMESTAMP    NOT NULL
);
CREATE INDEX idx_note_client ON analyst_note(client_id, created_at);

CREATE TABLE brand_dna_report (
    id              VARCHAR(36)  PRIMARY KEY,
    company_name    VARCHAR(160) NOT NULL,
    contact_name    VARCHAR(120) NOT NULL,
    contact_email   VARCHAR(254) NOT NULL,
    contact_phone   VARCHAR(40),
    website         VARCHAR(300),
    industry        VARCHAR(80)  NOT NULL,
    inputs_json     TEXT         NOT NULL,
    public_json     TEXT         NOT NULL,
    studio_json     TEXT         NOT NULL,
    logo_bytes      BYTEA,
    logo_type       VARCHAR(40),
    status          VARCHAR(20)  NOT NULL,
    created_at      TIMESTAMP    NOT NULL,
    unlock_requested_at TIMESTAMP
);
CREATE INDEX idx_dna_created ON brand_dna_report(created_at);

CREATE TABLE lead (
    id              BIGSERIAL PRIMARY KEY,
    source          VARCHAR(30)  NOT NULL,
    name            VARCHAR(120) NOT NULL,
    email           VARCHAR(254) NOT NULL,
    phone           VARCHAR(40),
    company         VARCHAR(160),
    message         TEXT,
    details_json    TEXT,
    report_id       VARCHAR(36) REFERENCES brand_dna_report(id),
    status          VARCHAR(20)  NOT NULL DEFAULT 'NEW',
    created_at      TIMESTAMP    NOT NULL
);
CREATE INDEX idx_lead_created ON lead(created_at);
