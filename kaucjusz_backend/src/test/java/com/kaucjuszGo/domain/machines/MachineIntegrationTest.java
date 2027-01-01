package com.kaucjuszGo.domain.machines;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.kaucjuszGo.IntegrationTest;

class MachineIntegrationTest extends IntegrationTest {

    private static final double LAT = 53.4285;
    private static final double LON = 14.5528;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM machine_reviews");
        jdbc.update("DELETE FROM vending_machines");
        token = registerUser("Mapa", "zachodniopomorskie");
    }

    private ResultActions search(String... params) throws Exception {
        var request = as(token, get("/api/vending-machines"))
                .param("latitude", String.valueOf(LAT)).param("longitude", String.valueOf(LON));
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mockMvc.perform(request).andExpect(status().isOk());
    }

    private void review(String user, UUID machine, int rating) throws Exception {
        mockMvc.perform(as(user, json(post("/api/vending-machines/" + machine + "/reviews"),
                "{\"rating\":" + rating + "}"))).andExpect(status().isCreated());
    }

    @Test
    void machinesInRadiusAreSortedByDistance() throws Exception {
        insertMachine("Dalej", LAT + 0.05, LON, 0);
        insertMachine("Blisko", LAT + 0.01, LON, 0);
        insertMachine("Poza zasiegiem", LAT + 1, LON, 0);

        search("radius", "10000").andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Blisko"))
                .andExpect(jsonPath("$[1].name").value("Dalej"));
    }

    @Test
    void machinesAreFilteredByPhraseAndRating() throws Exception {
        insertMachine("Lidl", LAT, LON, 4.49);
        insertMachine("Biedronka", LAT, LON, 4.5);

        search("query", "LIDL").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Lidl"));
        search("isTopRated", "true").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Biedronka"));
    }

    @Test
    void machinesAreFilteredByStatus() throws Exception {
        UUID closed = insertMachine("Zepsuty", LAT, LON, 0);
        insertMachine("Dziala", LAT, LON, 0);
        jdbc.update("UPDATE vending_machines SET status = 'OUT_OF_SERVICE' WHERE id = ?", closed);

        search("isOpen", "true").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Dziala"));
    }

    @Test
    void detailsContainOpeningHoursWhenTheyAreKnown() throws Exception {
        UUID machine = insertMachine("Godziny", LAT, LON, 0);
        String path = "/api/vending-machines/" + machine;

        mockMvc.perform(as(token, get(path))).andExpect(status().isOk())
                .andExpect(jsonPath("$.openingHours").isEmpty());

        jdbc.update("UPDATE vending_machines SET opening_hours = '{\"monday\":\"06:00-22:00\"}'::jsonb WHERE id = ?",
                machine);
        mockMvc.perform(as(token, get(path))).andExpect(jsonPath("$.openingHours.monday").value("06:00-22:00"));
    }

    @Test
    void unknownMachineIsNotFound() throws Exception {
        mockMvc.perform(as(token, get("/api/vending-machines/" + UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void averageUsesOnlyTheLatestReviewOfEachUser() throws Exception {
        String other = registerUser("Druga", "zachodniopomorskie");
        UUID machine = insertMachine("Oceniany", LAT, LON, 0);
        review(token, machine, 5);
        review(token, machine, 3);
        review(other, machine, 4);
        review(other, machine, 2);

        mockMvc.perform(as(token, get("/api/vending-machines/" + machine)))
                .andExpect(jsonPath("$.averageRating").value(2.5))
                .andExpect(jsonPath("$.reviewsCount").value(2))
                .andExpect(jsonPath("$.userRating").value(3));
        mockMvc.perform(as(token, get("/api/vending-machines/" + machine + "/reviews")))
                .andExpect(jsonPath("$.items.length()").value(4))
                .andExpect(jsonPath("$.items[0].isOwn").value(true))
                .andExpect(jsonPath("$.items[1].isOwn").value(true));
    }

    @Test
    void reviewWithInvalidRatingIsRejected() throws Exception {
        UUID machine = insertMachine("Walidacja", LAT, LON, 0);

        for (String body : new String[] { "{\"rating\":0}", "{\"rating\":6}", "{\"comment\":\"bez oceny\"}" }) {
            mockMvc.perform(as(token, json(post("/api/vending-machines/" + machine + "/reviews"), body)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void reviewsOfOtherUsersCanBeReadPageByPage() throws Exception {
        String other = registerUser("Autor", "zachodniopomorskie");
        UUID machine = insertMachine("Z opiniami", LAT, LON, 0);
        review(other, machine, 1);
        review(other, machine, 2);
        review(other, machine, 3);

        mockMvc.perform(as(token, get("/api/vending-machines/" + machine + "/reviews?page=0&size=2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].user").value("Autor"))
                .andExpect(jsonPath("$.items[0].rating").value(3))
                .andExpect(jsonPath("$.items[0].isOwn").value(false))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.hasNext").value(true));
        mockMvc.perform(as(token, get("/api/vending-machines/" + machine + "/reviews?page=1&size=2")))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.hasNext").value(false));
    }
}
