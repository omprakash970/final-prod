package com.cravedash.apigatewaycravedash;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "jwt.secret=test-only-secret-test-only-secret-test-only-secret",
        "eureka.client.enabled=false"
})
class ApiGatewayCravedashApplicationTests {

    @Test
    void contextLoads() {
    }
}
