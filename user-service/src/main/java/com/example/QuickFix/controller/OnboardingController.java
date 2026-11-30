package com.example.QuickFix.controller;

import com.example.QuickFix.DTO.AuthResponse;
import com.example.QuickFix.DTO.OnboardingRequest;
import com.example.QuickFix.entity.User;
import com.example.QuickFix.security.JwtService;
import com.example.QuickFix.service.UserService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users")
public class OnboardingController {

    private final UserService userService;
    private final JwtService jwtService;

    public OnboardingController(
            UserService userService,
            JwtService jwtService) {

        this.userService = userService;
        this.jwtService = jwtService;
    }

    /**
     * Sets the role for a new Google user. The caller proves identity with the
     * pending token issued at sign-in (Authorization: Bearer ...). The user ID
     * comes from that token, never from the request body.
     */
    @PostMapping("/onboarding")
    public AuthResponse completeOnboarding(
            Authentication authentication,
            @RequestBody OnboardingRequest request) {

        // JwtAuthenticationFilter sets the user ID as the principal.
        // A session login (OidcUser) is not accepted here.
        if (!(authentication.getPrincipal() instanceof Long userId)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Sign in again to continue");
        }

        User user = userService.completeOnboarding(
                userId,
                request.getRole()
        );

        // Generate QuickFix JWT after role selection
        String token = jwtService.generateToken(
                user.getId(),
                user.getEmail(),
                user.getRole().name()
        );

        // Return structured authentication response
        return new AuthResponse(
                "Onboarding completed",
                token,
                user.getId(),
                user.getEmail(),
                user.getRole().name()
        );
    }
}