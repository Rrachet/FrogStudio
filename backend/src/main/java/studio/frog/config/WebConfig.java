package studio.frog.config;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final FrogProperties props;

    public WebConfig(FrogProperties props) { this.props = props; }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Portfolio media lives on disk, not in the jar. Only this one folder is exposed.
        String dir = Path.of(props.web().imagesDir()).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/images/**")
                .addResourceLocations(dir.endsWith("/") ? dir : dir + "/")
                .setCacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable());
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/main.html", "/index.html");
        registry.addViewController("/brand-dna").setViewName("forward:/brand-dna.html");
        registry.addViewController("/login").setViewName("forward:/login.html");
        registry.addViewController("/dashboard").setViewName("forward:/dashboard.html");
        registry.addViewController("/console").setViewName("forward:/console.html");
        registry.addViewController("/terms").setViewName("forward:/terms.html");
        registry.addViewController("/privacy").setViewName("forward:/privacy.html");
    }
}
