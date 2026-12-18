package studio.frog.config;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Hosts such as Render and Heroku hand out DATABASE_URL as postgres://user:pass@host:port/db.
 * Spring needs jdbc:postgresql://host:port/db plus separate credentials, so translate it.
 *
 * DB_SCHEMA (optional) keeps every platform table in one Postgres schema, so the platform can share
 * a database with other apps, e.g. a Supabase project. Flyway creates the schema on first start.
 */
public class DatabaseUrlPostProcessor implements EnvironmentPostProcessor {
    @Override
    public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication app) {
        Map<String, Object> props = new HashMap<>();
        String schema = env.getProperty("DB_SCHEMA", "").trim();
        if (!schema.isEmpty()) {
            if (!schema.matches("[a-z_][a-z0-9_]{0,62}")) {
                throw new IllegalStateException("DB_SCHEMA must be a lowercase Postgres identifier, got: " + schema);
            }
            props.put("spring.flyway.schemas", schema);
            props.put("spring.flyway.default-schema", schema);
            props.put("spring.jpa.properties.hibernate.default_schema", schema);
        }
        String raw = env.getProperty("DATABASE_URL");
        if (raw != null && (raw.startsWith("postgres://") || raw.startsWith("postgresql://"))) {
            translate(raw, props);
        }
        if (!props.isEmpty()) env.getPropertySources().addFirst(new MapPropertySource("databaseUrl", props));
    }

    private static void translate(String raw, Map<String, Object> props) {
        URI uri = URI.create(raw);
        String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
        props.put("spring.datasource.url", "jdbc:postgresql://" + uri.getHost() + (uri.getPort() > 0 ? ":" + uri.getPort() : "") + uri.getRawPath() + query);
        if (uri.getRawUserInfo() != null) {
            String[] parts = uri.getRawUserInfo().split(":", 2);
            props.put("spring.datasource.username", java.net.URLDecoder.decode(parts[0], java.nio.charset.StandardCharsets.UTF_8));
            if (parts.length > 1) props.put("spring.datasource.password", java.net.URLDecoder.decode(parts[1], java.nio.charset.StandardCharsets.UTF_8));
        }
    }
}
