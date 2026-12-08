package com.replay.global.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.util.Map;

public class ReplayOidcUser extends User implements OidcUser {

    private final OidcUser googleUser;

    public ReplayOidcUser(
            UserDetails userDetails,
            OidcUser googleUser
    ) {

        super(
                userDetails.getUsername(),
                "",
                userDetails.isEnabled(),
                userDetails.isAccountNonExpired(),
                userDetails.isCredentialsNonExpired(),
                userDetails.isAccountNonLocked(),
                userDetails.getAuthorities()
        );

        this.googleUser = googleUser;
    }

    @Override
    public String getName() {
        return getUsername();
    }

    @Override
    public Map<String, Object> getClaims() {
        return googleUser.getClaims();
    }

    @Override
    public Map<String, Object> getAttributes() {
        return googleUser.getAttributes();
    }

    @Override
    public OidcIdToken getIdToken() {
        return googleUser.getIdToken();
    }

    @Override
    public OidcUserInfo getUserInfo() {
        return googleUser.getUserInfo();
    }
}