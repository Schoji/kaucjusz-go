package com.kaucjuszGo.core.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.kaucjuszGo.domain.user.UserRepository;

class DevModeDisabledTest {

    @Test
    void devModeIsOffInTheCommittedConfiguration() {
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));

        assertEquals(false, yaml.getObject().get("firebase.dev-mode"));
    }

    @Test
    void devTokenIsVerifiedByFirebaseWhenDevModeIsOff() throws Exception {
        FirebaseAuth firebaseAuth = mock(FirebaseAuth.class);
        when(firebaseAuth.verifyIdToken("dev-user-1")).thenThrow(mock(FirebaseAuthException.class));
        var filter = new FirebaseAuthenticationFilter(firebaseAuth, mock(UserRepository.class));
        var request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer dev-user-1");
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}
