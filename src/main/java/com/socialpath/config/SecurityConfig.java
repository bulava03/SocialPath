package com.socialpath.config;

import com.socialpath.security.BlockedAccessHandler;
import com.socialpath.security.JwtAuthenticationEntryPoint;
import com.socialpath.security.JwtTokenFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtTokenFilter jwtTokenFilter;
    private final JwtAuthenticationEntryPoint authenticationEntryPoint;
    private final BlockedAccessHandler blockedAccessHandler;

    public SecurityConfig(JwtTokenFilter jwtTokenFilter,
                          JwtAuthenticationEntryPoint authenticationEntryPoint,
                          BlockedAccessHandler blockedAccessHandler) {
        this.jwtTokenFilter = jwtTokenFilter;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.blockedAccessHandler = blockedAccessHandler;
    }

    /**
     * Keeps the JWT filter out of the plain servlet filter chain. Spring Boot
     * registers every Filter bean there automatically, so without this the
     * filter would run twice per request - once there and once inside the
     * security chain below - and load the user from the database twice.
     * @param filter the JWT filter bean
     * @return a disabled registration for it
     */
    @Bean
    public FilterRegistrationBean<JwtTokenFilter> jwtTokenFilterRegistration(JwtTokenFilter filter) {
        FilterRegistrationBean<JwtTokenFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // CSRF filter is disabled deliberately: the session token lives in an
        // HttpOnly SameSite=Strict cookie (see AuthController), so the browser
        // never attaches it to cross-site requests, which is what the CSRF
        // token would otherwise protect against.
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(
                                "/",
                                "/auth/login",
                                "/api/auth/login",
                                "/api/registrations/**",
                                "/api/reference",
                                "/registration",
                                "/registration/registration",
                                "/registration/confirm",
                                "/registration/resend",
                                "/registration/cancel",
                                // The link in a confirmation letter may be opened on any device.
                                "/email/confirm",
                                // Answers 404 unless the demo inbox is on (DemoSmsController).
                                "/dev/sms",
                                "/dev/sms/messages",
                                "/pictures/**",
                                "/script/**",
                                "/style/**").permitAll()
                        // All that is open to a user with a blocked account as well.
                        .requestMatchers("/decisions/**", "/notifications/**", "/auth/logout", "/error",
                                "/api/auth/me", "/api/auth/logout", "/api/me/moderation", "/api/me/reports",
                                "/api/me/decisions/**", "/api/me/notifications/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/reports").authenticated()
                        .anyRequest().hasRole("USER")
                )
                .exceptionHandling(ex -> ex.authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(blockedAccessHandler))
                .addFilterBefore(jwtTokenFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
