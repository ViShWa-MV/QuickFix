package com.example.QuickFix.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.example.QuickFix.entity.User;
import com.example.QuickFix.repository.UserRepo;

/**
 * A pending token (issued to a Google user who has not picked a role) may
 * complete onboarding and nothing else.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PendingTokenTest {

    private static final String ONBOARDING = "/api/users/onboarding";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepo userRepo;

    private User newPendingUser() {
        User user = new User();
        user.setGoogleId("google-" + UUID.randomUUID());
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setOnboardingCompleted(false);
        return userRepo.save(user);
    }

    @Test
    void pendingTokenCanCompleteOnboarding() throws Exception {
        User user = newPendingUser();
        String pending = jwtService.generatePendingToken(user.getId(), user.getEmail());

        mvc.perform(post(ONBOARDING)
                        .header("Authorization", "Bearer " + pending)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"CUSTOMER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void pendingTokenCannotReadTheProfile() throws Exception {
        User user = newPendingUser();
        String pending = jwtService.generatePendingToken(user.getId(), user.getEmail());

        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + pending))
                .andExpect(status().isForbidden());
    }

    @Test
    void onboardingWithoutAnyTokenIsUnauthorized() throws Exception {
        mvc.perform(post(ONBOARDING)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"CUSTOMER\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void onboardingCannotBeRepeated() throws Exception {
        User user = newPendingUser();
        String pending = jwtService.generatePendingToken(user.getId(), user.getEmail());

        mvc.perform(post(ONBOARDING)
                        .header("Authorization", "Bearer " + pending)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"CUSTOMER\"}"))
                .andExpect(status().isOk());

        mvc.perform(post(ONBOARDING)
                        .header("Authorization", "Bearer " + pending)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"TECHNICIAN\"}"))
                .andExpect(status().isConflict());
    }
}
