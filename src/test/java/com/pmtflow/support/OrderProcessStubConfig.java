package com.pmtflow.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration
public class OrderProcessStubConfig {

    @Bean
    ScriptedOrderProcess orderProcess() {
        return new ScriptedOrderProcess();
    }
}
