package com.epam.aidial.deployment.manager.web.security;

import org.springframework.boot.actuate.autoconfigure.web.server.ConditionalOnManagementPort;
import org.springframework.boot.actuate.autoconfigure.web.server.ManagementPortType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Lets Prometheus scrape metrics without credentials in the secured modes.
 *
 * <p>Spring Boot applies the application's security chains to the management port as well, so without this chain the
 * scrape is rejected by the {@code denyAll} fallback of the main one.
 *
 * <p>Applies only while the management port differs from the server port: {@link EndpointRequest} then matches on the
 * management port only. On a shared port it would match on the API port, so there metrics stay closed instead.
 */
@Configuration
@ConditionalOnManagementPort(ManagementPortType.DIFFERENT)
@ConditionalOnExpression("'${config.rest.security.mode}' == 'oidc' OR '${config.rest.security.mode}' == 'basic'")
public class ManagementSecurityConfiguration {

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public SecurityFilterChain prometheusSecurityFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(EndpointRequest.to("prometheus"))
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }
}
