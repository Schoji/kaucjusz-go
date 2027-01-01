package com.kaucjuszGo;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.google.firebase.auth.FirebaseAuth;
import com.kaucjuszGo.domain.machines.MachineImportService;
import com.kaucjuszGo.domain.receipt.ocr.OcrEngine;

/**
 * Starts the whole application against a throwaway PostGIS container.
 * Firebase, the external machine list and Tesseract are replaced with mocks,
 * so the tests need only Docker. Without Docker they are skipped.
 */
@SpringBootTest(properties = {
        "firebase.dev-mode=true",
        "spring.jpa.show-sql=false",
        "kaucjusz.receipt.storage-dir=${java.io.tmpdir}/kaucjusz-test-receipts"
})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@Import(IntegrationTest.Database.class)
public abstract class IntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class Database {
        @Bean
        @ServiceConnection
        PostgreSQLContainer postgis() {
            return new PostgreSQLContainer(
                    DockerImageName.parse("postgis/postgis:16-3.4").asCompatibleSubstituteFor("postgres"));
        }
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @MockitoBean
    protected FirebaseAuth firebaseAuth;

    @MockitoBean
    protected MachineImportService machineImportService;

    @MockitoBean
    protected OcrEngine ocrEngine;

    protected static String newToken() {
        return "dev-" + UUID.randomUUID();
    }

    protected static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected String registerUser(String nickname, String region) throws Exception {
        String token = newToken();
        mockMvc.perform(as(token, json(post("/api/users/register"),
                "{\"nickname\":\"%s\",\"region\":\"%s\"}".formatted(nickname, region))))
                .andExpect(status().isCreated());
        return token;
    }

    protected void setPoints(String token, int points) {
        jdbc.update("UPDATE users SET current_points = ?, lifetime_points = ? WHERE firebase_uid = ?",
                points, points, token);
    }

    protected void setPet(String token, int hunger, int mood) {
        jdbc.update("UPDATE pets SET base_hunger = ?, base_mood = ?, last_interaction_at = now() - interval '1 minute' "
                + "WHERE user_id = (SELECT id FROM users WHERE firebase_uid = ?)", hunger, mood, token);
    }

    protected UUID insertMachine(String name, double latitude, double longitude, double rating) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO vending_machines (id, name, brand, city, address, location, average_rating, "
                + "reviews_count, status, created_at) VALUES (?, ?, ?, 'Testowo', 'ul. Testowa 1', "
                + "ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?, 0, 'ACTIVE', now())",
                id, name, name, longitude, latitude, rating);
        return id;
    }
}
