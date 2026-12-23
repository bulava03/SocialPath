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

    private static final String ADMIN = "ROLE_ADMIN";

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
     * The principal for an account.
     * @param user the account
     * @param admin whether they are an administrator of the site
     * @return the principal, disabled while the account is blocked
     */
    public static UserDetails fromUser(User user, boolean admin) {
        List<SimpleGrantedAuthority> roles = admin
                ? List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority(ADMIN))
                : List.of(new SimpleGrantedAuthority("ROLE_USER"));
        return new SecurityUser(user, roles, !user.isBlocked());
    }

    public boolean isAdmin() {
        return authorities.contains(new SimpleGrantedAuthority(ADMIN));
    }
}
