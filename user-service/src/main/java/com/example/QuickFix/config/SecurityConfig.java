package com.example.QuickFix.config;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.example.QuickFix.security.GoogleOAuth2SuccessHandler;
import com.example.QuickFix.security.InternalKeyFilter;
import com.example.QuickFix.security.JwtAuthenticationFilter;
import com.example.QuickFix.security.JwtService;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final GoogleOAuth2SuccessHandler successHandler;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final InternalKeyFilter internalKeyFilter;

    public SecurityConfig(
            GoogleOAuth2SuccessHandler successHandler,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            InternalKeyFilter internalKeyFilter) {
        this.internalKeyFilter = internalKeyFilter;

        this.successHandler = successHandler;
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http)
            throws Exception {

        http
            .csrf(csrf -> csrf.disable())

            .cors(cors -> {})

            .authorizeHttpRequests(auth -> auth

                .requestMatchers(
                    "/",
                    "/oauth2/**",
                    "/login/**",
                    "/api/auth/exchange",
                    "/error"
                ).permitAll()

                .requestMatchers("/internal/**").hasAuthority("INTERNAL")

                // A pending token (no role yet) may only complete onboarding.
                .requestMatchers("/api/users/onboarding").authenticated()
                .anyRequest().access(fullAccountOnly())
            )

            .exceptionHandling(exception -> exception

                .authenticationEntryPoint(
                    (request, response, authException) -> {

                        response.sendError(
                            HttpServletResponse.SC_UNAUTHORIZED,
                            "Authentication required"
                        );
                    }
                )

                .accessDeniedHandler(
                    (request, response, accessDeniedException) -> {

                        response.sendError(
                            HttpServletResponse.SC_FORBIDDEN,
                            "Access denied"
                        );
                    }
                )
            )

            .oauth2Login(oauth2 -> oauth2
                .successHandler(successHandler)
            )

            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter.class
            )
            .addFilterBefore(
                internalKeyFilter,
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }

    /**
     * Allows any signed-in request except one carrying a PENDING token.
     * Anonymous requests are refused, so they get the usual 401.
     */
    private static AuthorizationManager<RequestAuthorizationContext> fullAccountOnly() {

        String pendingAuthority = "ROLE_" + JwtService.PENDING_ROLE;

        return (authentication, context) -> {

            Authentication auth = authentication.get();

            boolean signedIn = auth != null
                    && auth.isAuthenticated()
                    && !(auth instanceof AnonymousAuthenticationToken);

            boolean pending = auth != null
                    && auth.getAuthorities().stream()
                            .anyMatch(a -> pendingAuthority.equals(a.getAuthority()));

            return new AuthorizationDecision(signedIn && !pending);
        };
    }
}