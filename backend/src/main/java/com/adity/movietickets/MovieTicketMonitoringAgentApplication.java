package com.adity.movietickets;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class MovieTicketMonitoringAgentApplication {

    public static void main(String[] args) {
        loadDotEnv();
        SpringApplication.run(MovieTicketMonitoringAgentApplication.class, args);
    }

    private static void loadDotEnv() {
        Path path = Paths.get(".env");
        if (!Files.exists(path)) {
            path = Paths.get("../.env");
        }
        System.out.println("[dotenv] Checking for .env file at: " + path.toAbsolutePath());
        if (Files.exists(path)) {
            System.out.println("[dotenv] Found .env file, loading keys...");
            try {
                List<String> lines = Files.readAllLines(path);
                for (String line : lines) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    String[] parts = line.split("=", 2);
                    if (parts.length == 2) {
                        String key = parts[0].trim();
                        if (key.startsWith("\uFEFF")) {
                            key = key.substring(1);
                        }
                        String value = parts[1].trim();
                        if (value.startsWith("\"") && value.endsWith("\"")) {
                            value = value.substring(1, value.length() - 1);
                        } else if (value.startsWith("'") && value.endsWith("'")) {
                            value = value.substring(1, value.length() - 1);
                        }
                        System.setProperty(key, value);
                    }
                }
            } catch (IOException e) {
                System.err.println("[dotenv] Error reading .env file: " + e.getMessage());
            }
        } else {
            System.err.println("[dotenv] Could not find .env file at " + path.toAbsolutePath());
        }
    }
}
