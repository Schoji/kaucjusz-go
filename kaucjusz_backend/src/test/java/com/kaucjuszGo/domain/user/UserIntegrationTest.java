package com.kaucjuszGo.domain.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.kaucjuszGo.IntegrationTest;

class UserIntegrationTest extends IntegrationTest {

    @Test
    void registrationCreatesAccountWithLevelOnePet() throws Exception {
        String token = newToken();
        String body = "{\"nickname\":\"Ola\",\"region\":\"zachodniopomorskie\"}";

        mockMvc.perform(as(token, post("/api/users/sync"))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_REGISTERED"));
        mockMvc.perform(as(token, json(post("/api/users/register"), body))).andExpect(status().isCreated());
        mockMvc.perform(as(token, post("/api/users/sync"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("Ola"))
                .andExpect(jsonPath("$.currentPoints").value(0));
        mockMvc.perform(as(token, get("/api/pet"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.name").value("Kaucjusz"));
    }

    @Test
    void secondRegistrationIsRejected() throws Exception {
        String token = registerUser("Ola", "zachodniopomorskie");

        mockMvc.perform(as(token, json(post("/api/users/register"),
                "{\"nickname\":\"Ola2\",\"region\":\"zachodniopomorskie\"}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_ALREADY_EXISTS"));
    }

    @Test
    void registrationRejectsTooShortNickname() throws Exception {
        for (String nickname : new String[] { "", "a", "a " }) {
            mockMvc.perform(as(newToken(), json(post("/api/users/register"),
                    "{\"nickname\":\"%s\",\"region\":\"zachodniopomorskie\"}".formatted(nickname))))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void profileUpdateValidatesNickname() throws Exception {
        String token = registerUser("Marek", "zachodniopomorskie");

        mockMvc.perform(as(token, json(patch("/api/users/me"), "{\"nickname\":\"M\"}")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(as(token, json(patch("/api/users/me"), "{\"nickname\":\"Mareczek\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("Mareczek"))
                .andExpect(jsonPath("$.region").value("zachodniopomorskie"));
    }
}
