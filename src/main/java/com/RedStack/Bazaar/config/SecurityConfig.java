package com.RedStack.Bazaar.config;

import com.RedStack.Bazaar.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    public static final String BASIC_CHALLENGE = "Basic realm=\"Realm\"";

    private static final String AJAX_HEADER = "X-Requested-With";
    private static final String AJAX_VALUE = "XMLHttpRequest";

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, JsonMapper json,
            @Value("${springdoc.swagger-ui.path}") String swaggerPath,
            @Value("${springdoc.api-docs.path}") String apiDocsPath) throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, exception) -> {
            if (!AJAX_VALUE.equals(request.getHeader(AJAX_HEADER))) {
                response.setHeader(HttpHeaders.WWW_AUTHENTICATE, BASIC_CHALLENGE);
            }
            writeError(json, response, HttpStatus.UNAUTHORIZED,
                    "Valid HTTP Basic credentials are required.", request.getRequestURI());
        };

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(swaggerPath, "/swagger-ui/**",
                                apiDocsPath, apiDocsPath + "/**", apiDocsPath + ".yaml", "/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/scanner/decode", "/api/products", "/api/products/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/shop", "/shop/", "/shop/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler((request, response, exception) ->
                                writeError(json, response, HttpStatus.FORBIDDEN, "Access denied.", request.getRequestURI())))
                .httpBasic(basic -> basic.authenticationEntryPoint(unauthorized))
                .build();
    }

    private static void writeError(JsonMapper json, HttpServletResponse response,
                                   HttpStatus status, String message, String path) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), ErrorResponse.of(status, message, path));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}