package com.kaucjuszGo.core.config;

import java.io.IOException;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import com.kaucjuszGo.domain.user.UserRepository;
import com.kaucjuszGo.domain.user.UserRole;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class FirebaseAuthenticationFilter extends OncePerRequestFilter {
    private final FirebaseAuth firebaseAuth;
    private final UserRepository userRepository;
    @Value("${firebase.dev-mode:false}")
    private boolean devMode;

    public FirebaseAuthenticationFilter(FirebaseAuth firebaseAuth, UserRepository userRepository) {
        this.firebaseAuth = firebaseAuth;
        this.userRepository = userRepository;
    }

    private List<GrantedAuthority> authoritiesFor(String uid) {
        UserRole role = userRepository.findActiveRoleByFirebaseUid(uid).orElse(UserRole.USER);

        if (role == UserRole.ADMIN) {
            return List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_ADMIN"));
        }
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");

        if (header == null || !header.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(7);

        if (devMode && token.startsWith("dev-")) {
            String mockUid = token; // Np. "dev-user-1"
            String mockEmail = token + "@kaucjusz.pl";
            String mockPhotoUrl = null;
            List<GrantedAuthority> authorities = authoritiesFor(mockUid);
            FirebaseAuthenticationToken devAuth = new FirebaseAuthenticationToken(mockUid, mockEmail, token,
                    mockPhotoUrl, authorities);
            SecurityContextHolder.getContext().setAuthentication(devAuth);
            filterChain.doFilter(request, response);
            return;
        }

        try {
            FirebaseToken decodedToken = firebaseAuth.verifyIdToken(token);
            String uid = decodedToken.getUid();
            String email = decodedToken.getEmail();
            String photoUrl = decodedToken.getPicture();

            List<GrantedAuthority> authorities = authoritiesFor(uid);
            FirebaseAuthenticationToken authentication = new FirebaseAuthenticationToken(uid, email, token, photoUrl,
                    authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);

            filterChain.doFilter(request, response);
        }

        catch (FirebaseAuthException e) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid Firebase ID token");
            return;
        }
    }
}