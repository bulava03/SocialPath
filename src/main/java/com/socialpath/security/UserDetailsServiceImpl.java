package com.socialpath.security;

import com.socialpath.entity.User;
import com.socialpath.repository.SiteAdminRepository;
import com.socialpath.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service("userDetailsServiceImpl")
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserService userService;
    private final SiteAdminRepository siteAdmins;

    @Autowired
    public UserDetailsServiceImpl(UserService userService, SiteAdminRepository siteAdmins) {
        this.userService = userService;
        this.siteAdmins = siteAdmins;
    }

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        User user = userService.findByLogin(login);
        if (user == null) {
            throw(new UsernameNotFoundException("User doesn't exists"));
        }
        // Asked on every request, so a removed administrator loses the rights at once.
        return SecurityUser.fromUser(user, siteAdmins.existsByLoginAndActiveTrue(login));
    }

}
