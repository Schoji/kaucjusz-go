package com.kaucjuszGo.core.config;

import java.util.Collection;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

public class FirebaseAuthenticationToken extends AbstractAuthenticationToken {
    private final String uid;
    private final String email;
    private final String token;
    private final String photoUrl;

    public FirebaseAuthenticationToken(String uid, String email, String token, String photoUrl,
            Collection<? extends GrantedAuthority> authorities) {
        super(authorities);
        this.uid = uid;
        this.email = email;
        this.token = token;
        this.photoUrl = photoUrl;
        setAuthenticated(true);
    }

    public String getEmail() {
        return email;
    }

    public String getPhotoUrl() {
        return photoUrl;
    }

    @Override
    public Object getCredentials() {
        return token;
    }

    @Override
    public Object getPrincipal() {
        return uid;
    }

}
