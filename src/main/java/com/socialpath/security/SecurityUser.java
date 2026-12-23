package com.socialpath.security;

import com.socialpath.entity.User;
import lombok.Data;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * The authenticated principal. Besides what Spring Security needs it keeps
 * the {@link User} loaded while authenticating the request, which controllers
 * receive through {@link CurrentUser}.
 */
@Data
public class SecurityUser implements UserDetails {

    private final String username;
    private final String password;
    private final List<SimpleGrantedAuthority> authorities;
    private final boolean isActive;
    private final User user;

    public SecurityUser(User user, List<SimpleGrantedAuthority> authorities, boolean isActive) {
        this.username = user.getLogin();
        this.password = user.getPassword();
        this.authorities = authorities;
        this.isActive = isActive;
        this.user = user;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return isActive;
    }

    @Override
    public boolean isAccountNonLocked() {
        return isActive;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return isActive;
    }

    @Override
    public boolean isEnabled() {
        return isActive;
    }

    /**
     * The principal for an account. With a blocked one a user can sign in,
     * but gets only what is about the block (SecurityConfig).
     * @param user the account
     * @return the principal
     */
    public static UserDetails fromUser(User user) {
        return new SecurityUser(user, List.of(new SimpleGrantedAuthority(user.isBlocked() ? "ROLE_BLOCKED" : "ROLE_USER")),
                true);
    }
}
