package com.demo.catalog.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadonnees de la documentation OpenAPI (Swagger UI).
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI catalogServiceOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Catalog Service API")
                .version("v2")
                .description("Microservice Catalogue - sejours, recherche filtree et devis (base H2 fichier)."));
    }
}
