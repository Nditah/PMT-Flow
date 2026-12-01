package com.pmtflow.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(properties = {
        "camunda.client.enabled=false",
        "pmt.outbox.relay.enabled=false"
})
@Import(OrderProcessStubConfig.class)
public abstract class AppPostgresTest extends PostgresIntegrationTest {
}
