package com.kaucjuszGo.core.config;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import com.kaucjuszGo.IntegrationTest;

class SecurityIntegrationTest extends IntegrationTest {

    @BeforeEach
    void forgetStartupImport() {
        clearInvocations(machineImportService);
    }

    @Test
    void requestWithoutTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/vending-machines").param("latitude", "53.4").param("longitude", "14.5"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void requestWithInvalidTokenIsUnauthorized() throws Exception {
        when(firebaseAuth.verifyIdToken(anyString())).thenThrow(mock(FirebaseAuthException.class));

        mockMvc.perform(as("not-a-token", get("/api/pet"))).andExpect(status().isUnauthorized());
    }

    @Test
    void verifiedFirebaseTokenIsAccepted() throws Exception {
        String uid = registerUser("Firebase", "zachodniopomorskie");
        FirebaseToken token = mock(FirebaseToken.class);
        when(token.getUid()).thenReturn(uid);
        when(token.getEmail()).thenReturn(uid + "@kaucjusz.pl");
        when(firebaseAuth.verifyIdToken("valid-token")).thenReturn(token);

        mockMvc.perform(as("valid-token", post("/api/users/sync")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("Firebase"));
    }

    @Test
    void newAccountHasUserRole() throws Exception {
        String token = registerUser("Zwykly", "zachodniopomorskie");

        mockMvc.perform(as(token, post("/api/users/sync")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void userCannotImportMachines() throws Exception {
        String token = registerUser("Zwykly", "zachodniopomorskie");

        mockMvc.perform(as(token, post("/api/vending-machines/import"))).andExpect(status().isForbidden());
        verify(machineImportService, never()).importMachinesFromExternalSource();
    }

    @Test
    void adminCanImportMachines() throws Exception {
        String token = registerUser("Admin", "zachodniopomorskie");
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE firebase_uid = ?", token);

        mockMvc.perform(as(token, post("/api/vending-machines/import"))).andExpect(status().isOk());
        verify(machineImportService).importMachinesFromExternalSource();
        mockMvc.perform(as(token, post("/api/users/sync"))).andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void deletedAdminLosesTheRole() throws Exception {
        String token = registerUser("BylyAdmin", "zachodniopomorskie");
        jdbc.update("UPDATE users SET role = 'ADMIN', deleted_at = now() WHERE firebase_uid = ?", token);

        mockMvc.perform(as(token, post("/api/vending-machines/import"))).andExpect(status().isForbidden());
    }
}
