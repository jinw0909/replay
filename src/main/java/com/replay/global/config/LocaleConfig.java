package com.replay.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

import java.time.Duration;
import java.util.Locale;

@Configuration
public class LocaleConfig implements WebMvcConfigurer {

    @Bean
    public LocaleResolver localeResolver(Environment environment) {
        CookieLocaleResolver resolver =
                new CookieLocaleResolver("REPLAY_LOCALE");

        resolver.setDefaultLocale(Locale.KOREAN);
        resolver.setCookieMaxAge(Duration.ofDays(365));
        resolver.setCookiePath("/");
        resolver.setCookieHttpOnly(true);
        resolver.setCookieSecure(
                environment.matchesProfiles("prod")
        );

        return resolver;
    }

    @Bean
    public LocaleChangeInterceptor localeChangeInterceptor() {
        LocaleChangeInterceptor interceptor =
                new LocaleChangeInterceptor() {

                    @Override
                    protected Locale parseLocaleValue(String localeValue) {
                        return switch (localeValue) {
                            case "ko" -> Locale.KOREAN;
                            case "en" -> Locale.ENGLISH;
                            default -> throw new IllegalArgumentException(
                                    "Unsupported locale"
                            );
                        };
                    }
                };

        interceptor.setParamName("lang");
        interceptor.setIgnoreInvalidLocale(true);
        interceptor.setHttpMethods("GET");

        return interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(localeChangeInterceptor())
                .excludePathPatterns(
                        "/css/**",
                        "/js/**",
                        "/icons/**",
                        "/images/**"
                );
    }
}