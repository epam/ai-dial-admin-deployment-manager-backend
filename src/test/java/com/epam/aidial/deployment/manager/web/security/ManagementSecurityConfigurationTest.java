package com.epam.aidial.deployment.manager.web.security;

import com.epam.aidial.deployment.manager.configuration.JsonMapperConfiguration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Uses real servers on separate ports: MockMvc has no management context, so it can't show which chain guards that port.
 */
class ManagementSecurityConfigurationTest {

    @Nested
    @TestPropertySource(properties = {
            "config.rest.security.mode=oidc",
            "providers.test.issuer=https://sts.windows.net/issuer_test/",
            "providers.test.jwk-set-uri=https://test/keys",
            "providers.test.audiences=audience_test",
            "providers.test.role-claims=roles",
    })
    class OidcMode extends AbstractModeTest {
    }

    @Nested
    @TestPropertySource(properties = {
            "config.rest.security.mode=basic",
            "spring.security.user.name=user",
            "spring.security.user.password=password",
    })
    class BasicMode extends AbstractModeTest {
    }

    @Nested
    @SpringBootTest(
            classes = TestApplication.class,
            webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = {
                    "config.rest.security.mode=basic",
                    "spring.security.user.name=user",
                    "spring.security.user.password=password",
                    // An empty value makes the actuator share the server port, same as setting both to one number
                    "management.server.port=",
            })
    class SharedPort {

        @LocalServerPort
        private int serverPort;

        @Test
        void shouldRejectMetrics_whenManagementPortIsServerPort() throws Exception {
            assertThat(get(serverPort, "/actuator/prometheus").statusCode()).isEqualTo(401);
        }
    }

    @SpringBootTest(
            classes = TestApplication.class,
            webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = "management.server.port=0")
    abstract static class AbstractModeTest {

        @LocalServerPort
        private int serverPort;
        @LocalManagementPort
        private int managementPort;

        @Test
        void shouldServeMetricsOnManagementPort_whenNoCredentials() throws Exception {
            var response = get(managementPort, "/actuator/prometheus");

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).contains("jvm_memory_used_bytes");
        }

        @Test
        void shouldRejectOtherActuatorEndpoints_whenNoCredentials() throws Exception {
            assertThat(get(managementPort, "/actuator/health").statusCode()).isEqualTo(401);
            assertThat(get(managementPort, "/actuator").statusCode()).isEqualTo(401);
        }

        @Test
        void shouldRejectRequestsOnServerPort_whenNoCredentials() throws Exception {
            assertThat(get(serverPort, "/actuator/prometheus").statusCode()).isEqualTo(401);
            assertThat(get(serverPort, "/api/v1/deployments").statusCode()).isEqualTo(401);
        }
    }

    private static HttpResponse<String> get(int port, String path) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    // Deliberately not a @Configuration, so component scans of other tests don't pick it up
    @EnableAutoConfiguration(excludeName = {
            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
            "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
            "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration",
    })
    @ComponentScan(basePackageClasses = SecurityPackage.class)
    @Import(JsonMapperConfiguration.class)
    static class TestApplication {
    }
}
