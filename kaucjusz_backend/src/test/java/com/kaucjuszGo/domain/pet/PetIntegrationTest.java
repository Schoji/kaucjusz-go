package com.kaucjuszGo.domain.pet;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Collections;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.kaucjuszGo.IntegrationTest;

class PetIntegrationTest extends IntegrationTest {

    private static String action(UUID id, String type, long seq) {
        return "{\"operationId\":\"%s\",\"actionType\":\"%s\",\"expectedSeq\":%d,\"clientTimestamp\":\"%s\"}"
                .formatted(id, type, seq, Instant.now());
    }

    private ResultActions sync(String token, String actions) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/pet/sync"), "{\"actions\":[" + actions + "]}")));
    }

    @Test
    void feedingCostsPointsAndRetryIsNotChargedTwice() throws Exception {
        String token = registerUser("Karmiciel", "zachodniopomorskie");
        setPoints(token, 100);
        setPet(token, 50, 50);
        UUID operation = UUID.randomUUID();
        String feed = action(operation, "FEED", 0);

        for (int attempt = 0; attempt < 2; attempt++) {
            sync(token, feed).andExpect(status().isOk())
                    .andExpect(jsonPath("$.appliedOperationIds", contains(operation.toString())))
                    .andExpect(jsonPath("$.rejectedOperations", empty()))
                    .andExpect(jsonPath("$.balance.currentPoints").value(80))
                    .andExpect(jsonPath("$.balance.lifetimePoints").value(100))
                    .andExpect(jsonPath("$.pet.actionSeq").value(1))
                    .andExpect(jsonPath("$.pet.baseHunger", greaterThan(50)));
        }
        mockMvc.perform(as(token, get("/api/points/transactions"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void fullPetIsNotFed() throws Exception {
        String token = registerUser("Pelny", "zachodniopomorskie");
        setPoints(token, 100);
        setPet(token, 100, 100);

        sync(token, action(UUID.randomUUID(), "FEED", 0)).andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectedOperations[0].reason").value("PET_ALREADY_FULL"))
                .andExpect(jsonPath("$.balance.currentPoints").value(100));
    }

    @Test
    void feedingWithoutPointsIsRejected() throws Exception {
        String token = registerUser("Bezpunktow", "zachodniopomorskie");
        setPoints(token, 19);
        setPet(token, 50, 50);

        sync(token, action(UUID.randomUUID(), "FEED", 0)).andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectedOperations[0].reason").value("INSUFFICIENT_POINTS"))
                .andExpect(jsonPath("$.balance.currentPoints").value(19));
    }

    @Test
    void playingRaisesMoodAndLowersHunger() throws Exception {
        String token = registerUser("Zabawa", "zachodniopomorskie");
        setPet(token, 80, 50);

        sync(token, action(UUID.randomUUID(), "PLAY", 0)).andExpect(status().isOk())
                .andExpect(jsonPath("$.pet.baseHunger").value(70))
                .andExpect(jsonPath("$.pet.baseMood", greaterThan(50)));
    }

    @Test
    void wrongSequenceRejectsTheRestOfTheBatch() throws Exception {
        String token = registerUser("Kolejka", "zachodniopomorskie");
        setPoints(token, 100);
        setPet(token, 10, 50);

        sync(token, action(UUID.randomUUID(), "FEED", 0) + "," + action(UUID.randomUUID(), "FEED", 5) + ","
                + action(UUID.randomUUID(), "FEED", 1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.appliedOperationIds.length()").value(1))
                .andExpect(jsonPath("$.rejectedOperations.length()").value(2))
                .andExpect(jsonPath("$.rejectedOperations[0].reason").value("SEQUENCE_MISMATCH"))
                .andExpect(jsonPath("$.balance.currentPoints").value(80));
    }

    @Test
    void batchOverFiftyActionsIsRejected() throws Exception {
        String token = registerUser("Paczka", "zachodniopomorskie");
        String actions = String.join(",", Collections.nCopies(51, action(UUID.randomUUID(), "PLAY", 0)));

        sync(token, actions).andExpect(status().isBadRequest());
    }

    @Test
    void petNameIsValidated() throws Exception {
        String token = registerUser("Imie", "zachodniopomorskie");

        for (String name : new String[] { "", "   ", "x".repeat(51) }) {
            mockMvc.perform(as(token, json(patch("/api/pet"), "{\"name\":\"" + name + "\"}")))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(as(token, json(patch("/api/pet"), "{\"name\":\"" + "x".repeat(50) + "\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("x".repeat(50)));
    }
}
