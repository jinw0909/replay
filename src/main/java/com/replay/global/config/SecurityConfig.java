package com.replay.global.config;

import com.replay.global.security.*;
import com.replay.domain.player.service.PlayerAccountService;
import com.replay.domain.player.service.PlayerSocialAccountService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.beans.factory.ObjectProvider;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.security.web.authentication.rememberme.RememberMeAuthenticationFilter;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.session.HttpSessionEventPublisher;


@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories
                .createDelegatingPasswordEncoder();
    }

    @Bean
    public ReplayDaoAuthenticationProvider replayDaoAuthenticationProvider(
            CustomUserDetailsService customUserDetailsService,
            PasswordEncoder passwordEncoder
    ) {
        return new ReplayDaoAuthenticationProvider(
                customUserDetailsService,
                passwordEncoder
        );
    }

    @Bean
    public JdbcPersistentTokenRepository persistentTokenRepository(
            JdbcTemplate jdbcTemplate
    ) {

        return new JdbcPersistentTokenRepository(
                jdbcTemplate
        );
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }


    @Bean
    public AuthorizationRequestRepository<OAuth2AuthorizationRequest>
    googleAuthorizationRequestRepository() {

        return new GoogleAuthorizationRequestRepository();
    }

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public HttpSessionRequestCache requestCache() {

        HttpSessionRequestCache cache = new HttpSessionRequestCache();

        cache.setRequestMatcher(request -> {

            String path = request.getServletPath();
            String accept = request.getHeader("Accept");

            return request.getDispatcherType() == DispatcherType.REQUEST
                    && "GET".equals(request.getMethod())
                    && accept != null
                    && accept.contains("text/html")
                    && !path.equals("/error")
                    && !path.equals("/login")
                    && !path.equals("/logout")
                    && !path.equals("/register")
                    && !path.startsWith("/register/")
                    && !path.startsWith("/api/");
        });

        return cache;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            Environment environment,
            CustomUserDetailsService customUserDetailsService,
            PersistentTokenRepository persistentTokenRepository,
            SessionRegistry sessionRegistry,
            @Value("${replay.security.remember-me-validity-seconds}")
            int rememberMeValiditySeconds,
            GoogleAuthenticationResultConverter googleAuthenticationResultConverter,
            GoogleRegistrationSession googleRegistrationSession,
            GoogleRegistrationLoginService googleRegistrationLoginService,
            GooglePasswordSetupSession googlePasswordSetupSession,
            PlayerAccountService userAccountService,
            PlayerSocialAccountService userSocialAccountService,
            ObjectProvider<ClientRegistrationRepository>
                    clientRegistrationRepositoryProvider

    ) throws Exception {

        http
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers(
                                "/login",
                                "/error",
                                "/css/**",
                                "/js/**",
                                "/images/**",
                                "/favicon.ico"
                        ).permitAll()
                        .requestMatchers("/icons/**").permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/register",
                                "/register/google"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/register",
                                "/api/auth/register/google",
                                "/api/auth/register/google/cancel"
                        ).permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .exceptionHandling(exception -> exception
                        .accessDeniedHandler((request, response, denied) -> {

                            String path = request.getServletPath();

                            if (denied instanceof CsrfException
                                    && "POST".equals(request.getMethod())
                                    && ("/login".equals(path)
                                    || "/logout".equals(path))) {

                                response.sendRedirect(
                                        request.getContextPath()
                                                + "/login?csrfExpired"
                                );

                                return;
                            }

                            new AccessDeniedHandlerImpl().handle(
                                    request,
                                    response,
                                    denied
                            );
                        })
                )
                .requestCache(cache -> cache
                        .requestCache(requestCache())
                )
                .sessionManagement(session -> session
                        .maximumSessions(-1)
                        .sessionRegistry(sessionRegistry)
                        .expiredUrl("/login")
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .defaultSuccessUrl("/", false)
                        .failureUrl("/login?error")
                        .permitAll()
                )
                .rememberMe(remember -> remember
                        .userDetailsService(customUserDetailsService)
                        .tokenRepository(persistentTokenRepository)
                        .rememberMeParameter("remember-me")
                        .rememberMeCookieName("remember-me")
                        .tokenValiditySeconds(rememberMeValiditySeconds)
                        .alwaysRemember(false)
                        .useSecureCookie(
                                environment.matchesProfiles("prod")
                        )
                        .withObjectPostProcessor(
                                new ObjectPostProcessor<RememberMeAuthenticationFilter>() {

                                    @Override
                                    public <O extends RememberMeAuthenticationFilter>
                                    O postProcess(O filter) {

                                        filter.setSessionAuthenticationStrategy(
                                                http.getSharedObject(
                                                        SessionAuthenticationStrategy.class
                                                )
                                        );

                                        return filter;
                                    }
                                }
                        )
                )
                .logout(logout -> logout
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                );

        if (environment.matchesProfiles("local")) {
            http.csrf(csrf -> csrf.spa());
        }

        if (environment.matchesProfiles("google")) {

            http.addFilterBefore(
                    new GoogleAccountVerificationFilter(
                            googleAuthorizationRequestRepository(),
                            clientRegistrationRepositoryProvider.getObject(),
                            userAccountService,
                            userSocialAccountService,
                            googlePasswordSetupSession
                    ),
                    OAuth2LoginAuthenticationFilter.class
            );

            http.oauth2Login(oauth -> oauth
                    .loginPage("/login")
                    .successHandler(
                            new GoogleAuthenticationSuccessHandler(
                                    googlePasswordSetupSession,
                                    requestCache()
                            )
                    )
                    .authorizationEndpoint(endpoint -> endpoint
                            .authorizationRequestRepository(
                                    googleAuthorizationRequestRepository()
                            )
                    )
                    .failureHandler((request, response, exception) -> {

                        googleRegistrationSession.clear(request);
                        googlePasswordSetupSession.clear(request);

                        if (exception instanceof
                                GoogleRegistrationRequiredException ex) {

                            request.getSession(true);
                            request.changeSessionId();

                            googleRegistrationSession.save(
                                    request,
                                    ex.getSubject(),
                                    ex.getEmail(),
                                    ex.isRememberMe()
                            );

                            response.sendRedirect("/register/google");

                        } else {

                            response.sendRedirect("/login?googleError");
                        }
                    })
                    .withObjectPostProcessor(
                            new ObjectPostProcessor<OAuth2LoginAuthenticationFilter>() {

                                @Override
                                public <O extends OAuth2LoginAuthenticationFilter>
                                O postProcess(O filter) {

                                    filter.setAuthenticationResultConverter(
                                            googleAuthenticationResultConverter::convert
                                    );

                                    filter.setRememberMeServices(
                                            new GoogleRememberMeServices(
                                                    filter.getRememberMeServices()
                                            )
                                    );

                                    return filter;
                                }
                            }
                    )
            );
        }

        SecurityFilterChain filterChain = http.build();

        if (environment.matchesProfiles("google")) {

            googleRegistrationLoginService.configure(
                    http.getSharedObject(
                            SessionAuthenticationStrategy.class
                    ),
                    http.getSharedObject(
                            SecurityContextRepository.class
                    ),
                    http.getSharedObject(
                            RememberMeServices.class
                    )
            );
        }

        return filterChain;
    }
}