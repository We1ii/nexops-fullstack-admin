package com.nexops.security;

import com.nexops.entity.SysUser;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Getter
public class LoginUser implements UserDetails {

    private final SysUser user;
    private final Set<String> permissions;
    private final List<String> roles;
    private final String dataScope;
    private final Collection<? extends GrantedAuthority> authorities;

    public LoginUser(SysUser user, List<String> roles, Set<String> permissions, String dataScope) {
        this.user = user;
        this.roles = roles;
        this.permissions = permissions;
        this.dataScope = dataScope != null ? dataScope : "SELF";
        List<SimpleGrantedAuthority> auths = permissions.stream()
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toList());
        for (String role : roles) {
            auths.add(new SimpleGrantedAuthority("ROLE_" + role));
        }
        this.authorities = auths;
    }

    public Long getUserId() {
        return user.getId();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.getUsername();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return user.getStatus() != null && user.getStatus() == 1;
    }
}
