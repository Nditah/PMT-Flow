package com.pmtflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import io.camunda.client.annotation.Deployment;

@SpringBootApplication
@EnableScheduling
@Deployment(resources = "classpath:bpmn/order-to-authorize.bpmn")
public class PmtFlowApplication {
    public static void main(String[] args) {
        SpringApplication.run(PmtFlowApplication.class, args);
    }
}
