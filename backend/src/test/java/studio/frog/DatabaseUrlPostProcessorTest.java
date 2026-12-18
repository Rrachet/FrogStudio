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
}
