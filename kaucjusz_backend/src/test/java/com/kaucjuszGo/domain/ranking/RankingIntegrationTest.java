package com.kaucjuszGo.domain.ranking;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.kaucjuszGo.IntegrationTest;

class RankingIntegrationTest extends IntegrationTest {

    private String szczecin;

    @BeforeEach
    void setUp() throws Exception {
        szczecin = registerUser("RankSzczecin", "podlaskie");
        String krakow = registerUser("RankKrakow", "opolskie");
        jdbc.update("UPDATE pets SET level = 500 WHERE user_id = (SELECT id FROM users WHERE firebase_uid = ?)", szczecin);
        jdbc.update("UPDATE pets SET level = 501 WHERE user_id = (SELECT id FROM users WHERE firebase_uid = ?)", krakow);
    }

    @Test
    void globalRankingIsSortedByLevel() throws Exception {
        mockMvc.perform(as(szczecin, get("/api/rankings/global"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.leaderboard.items[0].nickname").value("RankKrakow"))
                .andExpect(jsonPath("$.leaderboard.items[*].nickname", hasItem("RankSzczecin")))
                .andExpect(jsonPath("$.currentUser.nickname").value("RankSzczecin"));
    }

    @Test
    void localRankingContainsOnlyTheSameRegion() throws Exception {
        mockMvc.perform(as(szczecin, get("/api/rankings/local"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.leaderboard.items[*].nickname", hasItem("RankSzczecin")))
                .andExpect(jsonPath("$.leaderboard.items[*].nickname", not(hasItem("RankKrakow"))));
    }
}
