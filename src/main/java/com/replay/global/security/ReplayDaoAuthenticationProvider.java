package com.replay.global.security;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

public class ReplayDaoAuthenticationProvider
        extends DaoAuthenticationProvider {

    private final PasswordEncoder passwordEncoder;
    private final String dummyPassword;

    public ReplayDaoAuthenticationProvider(
            UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder
    ) {
        super(userDetailsService);

        this.passwordEncoder = passwordEncoder;
        this.dummyPassword = passwordEncoder.encode(
                java.util.UUID.randomUUID().toString()
        );

        setPasswordEncoder(passwordEncoder);
    }

    @Override
    protected void additionalAuthenticationChecks(
            UserDetails userDetails,
            UsernamePasswordAuthenticationToken authentication
    ) {

        if (CustomUserDetailsService.NO_PASSWORD.equals(
                userDetails.getPassword()
        )) {

            if (authentication.getCredentials() != null) {
                passwordEncoder.matches(
                        authentication.getCredentials().toString(),
                        dummyPassword
                );
            }

            throw new BadCredentialsException("Bad credentials");
        }

        super.additionalAuthenticationChecks(
                userDetails,
                authentication
        );
    }
}
