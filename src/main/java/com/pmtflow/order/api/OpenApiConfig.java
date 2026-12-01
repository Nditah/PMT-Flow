package com.pmtflow.order.api;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI pmtFlowOpenApi() {
        return new OpenAPI().info(new Info()
                .title("PMT-Flow")
                .version("v1")
                .description("Place a prepaid order, then confirm gate-out with the order reference that comes back. "
                        + "The sample bodies and the expected balances are in the README."));
    }
}
