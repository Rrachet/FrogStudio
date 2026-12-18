package studio.frog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FrogPlatformApplication {
    public static void main(String[] args) {
        SpringApplication.run(FrogPlatformApplication.class, args);
    }
}
