package com.example.listings;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

// Title and description shown at the top of the Swagger UI page.
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI listingsOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Listings API")
                .version("1.0")
                .description("REST API for student housing listings: search, filter, sort and page through "
                        + "listings, and add, edit or remove them. Every bad request answers 400 with "
                        + "{\"errors\": {\"field\": \"message\"}}."));
    }
}
