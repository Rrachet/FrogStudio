package studio.frog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import studio.frog.config.DatabaseUrlPostProcessor;

class DatabaseUrlPostProcessorTest {
    @Test
    void converts_render_style_url() {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("t", Map.of("DATABASE_URL", "postgres://frog:p%40ss@db.example.com:5432/frog?sslmode=require")));
        new DatabaseUrlPostProcessor().postProcessEnvironment(env, null);
        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://db.example.com:5432/frog?sslmode=require");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("frog");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("p@ss");
    }

    @Test
    void supabase_pooler_url_with_schema() {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("t", Map.of(
                "DATABASE_URL", "postgresql://postgres.abcdref:s3cr%3At@aws-0-ap-northeast-1.pooler.supabase.com:5432/postgres?sslmode=require",
                "DB_SCHEMA", "frog")));
        new DatabaseUrlPostProcessor().postProcessEnvironment(env, null);
        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://aws-0-ap-northeast-1.pooler.supabase.com:5432/postgres?sslmode=require");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("postgres.abcdref");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("s3cr:t");
        assertThat(env.getProperty("spring.flyway.schemas")).isEqualTo("frog");
        assertThat(env.getProperty("spring.jpa.properties.hibernate.default_schema")).isEqualTo("frog");
    }

    @Test
    void rejects_unsafe_schema_name() {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("t", Map.of("DB_SCHEMA", "frog; drop")));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new DatabaseUrlPostProcessor().postProcessEnvironment(env, null))
                .isInstanceOf(IllegalStateException.class);
    }
}
