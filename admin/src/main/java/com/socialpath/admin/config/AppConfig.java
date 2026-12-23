package com.socialpath.admin.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

@Configuration
public class AppConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    /**
     * The time everything is written down in; a bean so tests can move it.
     * @return the system clock in UTC, as in the superadmin's program
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
