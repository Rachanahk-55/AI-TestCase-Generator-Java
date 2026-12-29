package com.aitestgen;

import com.aitestgen.config.GeminiProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Main entry point for the AI-TestCase-Generator-Java Spring Boot application.
 *
 * <p>For Selenium/TestNG engineers: think of this class as your test suite runner's main()
 * method. Spring Boot scans everything under the {@code com.aitestgen} package, wires up
 * dependencies automatically (Dependency Injection), and starts an embedded Tomcat web server.
 */
@SpringBootApplication
@EnableConfigurationProperties(GeminiProperties.class)
public class AiTestCaseGeneratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiTestCaseGeneratorApplication.class, args);
    }
}
