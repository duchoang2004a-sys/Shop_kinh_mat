package com.eyestore.security;

import com.eyestore.user.UserStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class UserPrincipal implements UserDetails {
    private final String userId;
    private final String fullName;
    private final String email;
    private final String passwordHash;
    private final UserStatus status;
    private final List<String> roles;

    public UserPrincipal(String userId, String fullName, String email, String passwordHash,
                         UserStatus status, List<String> roles) {
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.status = status;
        this.roles = List.copyOf(roles);
    }

    public String getUserId() { return userId; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public UserStatus getStatus() { return status; }
    public List<String> getRoles() { return roles; }

    public boolean hasRole(String roleName) {
        return roles.contains(roleName);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles.stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
    }

    @Override
    public String getPassword() { return passwordHash; }

    @Override
    public String getUsername() { return userId; }

    @Override
    public boolean isAccountNonLocked() { return status == UserStatus.ACTIVE; }

    @Override
    public boolean isEnabled() { return status == UserStatus.ACTIVE; }
}
