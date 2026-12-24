package com.tomato.live.configuration;

import com.tomato.live.common.ApiError;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {
    private final ObjectMapper mapper;

    SecurityConfiguration(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http) {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/", "/docs", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs/**", "/actuator/health").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, error) ->
                                writeError(response, new ApiError(401, "UNAUTHORIZED", "Authentication required.")))
                        .accessDeniedHandler((request, response, error) ->
                                writeError(response, new ApiError(403, "FORBIDDEN", "Access denied."))))
                .build();
    }

    private void writeError(HttpServletResponse response, ApiError error) throws IOException {
        response.setStatus(error.status());
        response.setContentType("application/json");
        mapper.writeValue(response.getOutputStream(), error);
    }
}
