package com.midnightmunchies.application.reg;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The demo trusts edge headers, but permits no cross-origin browser clients. */
@SpringBootTest(properties = {
        "server.forward-headers-strategy=framework",
        "APP_CORS_ALLOWED_ORIGINS="
})
@AutoConfigureMockMvc
class DemoProxyIntegrationTests {
    @Autowired private MockMvc mvc;

    @Test
    void httpsLoginThroughEdgeHeadersRetainsTheSessionAndSeededCatalog() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/api/auth/login").session(session)
                        .header("Host", "munchies.demo.example")
                        .header("Origin", "https://munchies.demo.example")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "munchies.demo.example")
                        .header("X-Forwarded-Port", "443")
                        .contentType("application/json")
                        .content("""
                                {"username":"customer@example.com","password":"password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CUSTOMER"));

        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("customer@example.com"));
        mvc.perform(get("/api/ord/restaurants").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void localRehearsalPreservesTheNondefaultPublicPort() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .header("Host", "localhost:8088")
                        .header("Origin", "http://localhost:8088")
                        .contentType("application/json")
                        .content("""
                                {"username":"operator@example.com","password":"password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PLATFORM_OPERATOR"));
    }

    @Test
    void anotherDemoCannotSendACrossOriginLogin() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .header("Host", "munchies.demo.example")
                        .header("Origin", "https://another.demo.example")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "munchies.demo.example")
                        .header("X-Forwarded-Port", "443")
                        .contentType("application/json")
                        .content("""
                                {"username":"customer@example.com","password":"password"}
                                """))
                .andExpect(status().isForbidden());
    }
}
