package com.iset.request.security;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of(
                "http://localhost:*",
                "http://127.0.0.1:*",
                "http://10.*:*",
                "http://172.*:*",
                "http://192.168.*:*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write(
                                    "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Authentication required\"}");
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write(
                                    "{\"status\":403,\"error\":\"Forbidden\",\"message\":\"Access denied\"}");
                        }))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/requests/assignment/**")
                            .hasAnyRole("INTERNAL_SERVICE", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/requests/association/**")
                            .hasAnyRole("INTERNAL_SERVICE", "ADMIN", "COORDINATOR")
                        .requestMatchers(HttpMethod.GET, "/api/requests/mine")
                            .authenticated()
                        .requestMatchers(HttpMethod.GET,
                                "/api/requests",
                                "/api/requests/available",
                                "/api/requests/filter",
                                "/api/requests/*").permitAll()
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/requests/*/assign",
                                "/api/requests/*/status")
                            .hasAnyRole("INTERNAL_SERVICE", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/requests/*/moderate-remove")
                            .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/requests")
                            .hasAnyRole("BENEFICIARY", "COORDINATOR", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/requests/*")
                            .hasAnyRole("BENEFICIARY", "COORDINATOR", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/requests/*/cancel")
                            .hasAnyRole("BENEFICIARY", "COORDINATOR", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/requests/*")
                            .hasAnyRole("BENEFICIARY", "COORDINATOR", "ADMIN")
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
