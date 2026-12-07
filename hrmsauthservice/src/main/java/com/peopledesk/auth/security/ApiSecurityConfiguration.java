package com.peopledesk.auth.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import java.util.List;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class ApiSecurityConfiguration {
    @Bean
    @Order(2)
    SecurityFilterChain adminApiSecurity(HttpSecurity http, JwtAuthenticationConverter rolesConverter) throws Exception {
        http.securityMatcher("/api/**")
                .cors(cors -> { })
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/signup").permitAll()
                        .requestMatchers("/api/me").authenticated()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resource -> resource.jwt(jwt -> jwt.jwtAuthenticationConverter(rolesConverter)));
        return http.build();
    }

    @Bean
    @Order(3)
    SecurityFilterChain browserAndHealthSecurity(HttpSecurity http, LoginRateLimitStore rateLimits) throws Exception {
        http.cors(cors -> { })
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/login", "/error", "/assets/**").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form.loginPage("/login").permitAll()
                        .failureHandler((request, response, exception) -> {
                            rateLimits.recordFailure(request.getParameter("username"));
                            response.setHeader("Cache-Control", "no-store");
                            response.sendRedirect("/login?error");
                        })
                        .successHandler((request, response, authentication) -> {
                            rateLimits.clear(authentication.getName());
                            new SavedRequestAwareAuthenticationSuccessHandler()
                                    .onAuthenticationSuccess(request, response, authentication);
                        }))
                .logout(logout -> logout.deleteCookies("JSESSIONID").invalidateHttpSession(true))
                .addFilterBefore(new LoginRateLimitFilter(rateLimits), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    JwtAuthenticationConverter rolesConverter() {

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            boolean demo = jwt.hasClaim("workspace_id");
            var claims = jwt.getClaimAsStringList("roles");
            if (claims == null) return List.of();
            return claims.stream().filter(role -> role.startsWith("DEMO_") == demo)
                    .map(role -> new org.springframework.security.core.authority.SimpleGrantedAuthority(
                            "ROLE_" + (demo ? role.substring(5) : role)))
                    .map(org.springframework.security.core.GrantedAuthority.class::cast).toList();
        });
        return converter;
    }
}
