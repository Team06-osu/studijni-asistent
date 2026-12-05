package cz.osu.tym06.asistent;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
    "GOOGLE_CLIENT_ID=test-client-id",
    "GOOGLE_CLIENT_SECRET=test-client-secret",
    // test (i pri docker build) nesmi potrebovat skutecny klic AI
    "AI_PROVIDER=mock"
})
class BackendApplicationTests {

    @Test
    void contextLoads() {
    }
}
