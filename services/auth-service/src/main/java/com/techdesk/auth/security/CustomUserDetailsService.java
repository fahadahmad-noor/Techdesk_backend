package com.techdesk.auth.security;

import com.techdesk.auth.entity.SuperAdmin;
import com.techdesk.auth.entity.User;
import com.techdesk.auth.exception.AccountDisabledException;
import com.techdesk.auth.repository.SuperAdminRepository;
import com.techdesk.auth.repository.UserRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

// Loads user credentials — checks public.super_admins first, then the tenant schema
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final SuperAdminRepository superAdminRepository;

    public CustomUserDetailsService(UserRepository userRepository,
                                    SuperAdminRepository superAdminRepository) {
        this.userRepository = userRepository;
        this.superAdminRepository = superAdminRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {

        // P0 fix: check public.super_admins BEFORE touching any tenant schema
        Optional<SuperAdmin> superAdmin = superAdminRepository.findByEmail(email);
        if (superAdmin.isPresent()) {
            SuperAdmin sa = superAdmin.get();
            if (!"ACTIVE".equals(sa.getStatus())) {
                throw new AccountDisabledException("Super admin account is inactive.");
            }
            return org.springframework.security.core.userdetails.User.builder()
                    .username(sa.getEmail())
                    .password(sa.getPasswordHash())
                    .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + sa.getRole())))
                    .accountExpired(false)
                    .accountLocked(false)
                    .credentialsExpired(false)
                    .disabled(false)
                    .build();
        }

        // Regular tenant user lookup — schema already set in TenantContextHolder by interceptor
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found with email: " + email));

        // P2 fix: INVITED users must activate via email link before they can log in
        if ("INACTIVE".equals(user.getStatus()) || "INVITED".equals(user.getStatus())) {
            throw new AccountDisabledException(
                    "Account is not active. Please check your email to activate your account.");
        }

        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getEmail())
                .password(user.getPasswordHash())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))
                .accountExpired(false)
                .accountLocked(false)
                .credentialsExpired(false)
                .disabled(false)
                .build();
    }
}
