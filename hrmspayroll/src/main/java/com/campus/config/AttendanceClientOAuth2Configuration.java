package com.campus.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;

@Configuration
public class AttendanceClientOAuth2Configuration {
    @Bean
    RequestInterceptor attendanceServiceAuthorization(OAuth2AuthorizedClientManager authorizedClientManager) {
        return request -> {
            var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (!com.campus.security.Workspace.LEGACY.equals(com.campus.security.Workspace.from(authentication))
                    && authentication.getPrincipal() instanceof org.springframework.security.oauth2.jwt.Jwt jwt) {
                request.header("Authorization", "Bearer " + jwt.getTokenValue());
                return;
            }
            OAuth2AuthorizeRequest authorizeRequest = OAuth2AuthorizeRequest
                    .withClientRegistrationId("attendance-service")
                    .principal("hrmspayroll-service")
                    .build();
            OAuth2AuthorizedClient client = authorizedClientManager.authorize(authorizeRequest);
            if (client == null || client.getAccessToken() == null) {
                throw new IllegalStateException("Attendance service credentials could not be authorized");
            }
            request.header("Authorization", "Bearer " + client.getAccessToken().getTokenValue());
        };
    }
}
