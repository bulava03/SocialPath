package com.socialpath.admin.config;

import com.socialpath.admin.account.SessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

/** Everything but the way in is for signed-in administrators. */
@Configuration
public class SecurityConfig {

    /**
     * Builds the security chain. Forms carry a CSRF token: the site may live
     * on a neighbouring address (example.com beside admin.example.com), and
     * SameSite cookies do not tell such neighbours apart.
     * @param http the builder
     * @param sessions finds sessions
     * @return the chain
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SessionService sessions) {
        CookieCsrfTokenRepository csrf = new CookieCsrfTokenRepository();
        // The prefix keeps neighbours from planting a cookie of their own.
        csrf.setCookieName("__Host-admin-csrf");
        csrf.setCookiePath("/");
        csrf.setCookieCustomizer(cookie -> cookie.secure(true).httpOnly(true).sameSite("Strict"));
        return http
                // By default the token changes whenever somebody signs in, which without server-side
                // sessions means on every request: a form would be out of date as soon as it is shown.
                .csrf(config -> config.csrfTokenRepository(csrf)
                        .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .logout(logout -> logout.disable())
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/login", "/activate", "/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/style/**", "/script/**", "/pictures/**").permitAll()
                        .anyRequest().hasRole("ADMIN"))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new LoginUrlAuthenticationEntryPoint("/login")))
                .headers(headers -> headers.contentSecurityPolicy(policy -> policy.policyDirectives(
                        "default-src 'self'; frame-ancestors 'none'; form-action 'self'; base-uri 'none'")))
                .addFilterBefore(new SessionFilter(sessions), UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
