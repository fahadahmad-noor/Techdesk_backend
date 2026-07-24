package com.techdesk.auth.service;

import com.techdesk.auth.dto.request.*;
import com.techdesk.auth.dto.response.MessageResponse;
import com.techdesk.auth.dto.response.TokenResponse;
import com.techdesk.auth.entity.Tenant;
import com.techdesk.auth.entity.PasswordResetToken;
import com.techdesk.auth.entity.SuperAdmin;
import com.techdesk.auth.entity.User;
import com.techdesk.auth.exception.AccountLockedException;
import com.techdesk.auth.exception.InvalidTokenException;
import com.techdesk.auth.exception.UserNotFoundException;
import com.techdesk.auth.multitenancy.TenantContextHolder;
import com.techdesk.auth.repository.PasswordResetTokenRepository;
import com.techdesk.auth.repository.SuperAdminRepository;
import com.techdesk.auth.repository.TenantRepository;
import com.techdesk.auth.repository.UserRepository;
import com.techdesk.auth.util.JwtUtil;
import com.techdesk.auth.util.RolePermissionMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

// All authentication business logic lives here — controller just delegates
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final SuperAdminRepository superAdminRepository;
    private final TenantRepository tenantRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final TokenService tokenService;
    private final EmailService emailService;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final LoginAttemptService loginAttemptService;

    public AuthService(UserRepository userRepository,
                       SuperAdminRepository superAdminRepository,
                       TenantRepository tenantRepository,
                       PasswordResetTokenRepository passwordResetTokenRepository,
                       TokenService tokenService,
                       EmailService emailService,
                       JwtUtil jwtUtil,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       LoginAttemptService loginAttemptService) {
        this.userRepository = userRepository;
        this.superAdminRepository = superAdminRepository;
        this.tenantRepository = tenantRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.tokenService = tokenService;
        this.emailService = emailService;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.loginAttemptService = loginAttemptService;
    }

    // Verifies credentials via Spring Security then returns a JWT access + refresh token pair.
    // Super Admins live in public.super_admins — checked first before falling back to the tenant users table.
    public TokenResponse login(LoginRequest request) {
        // Normalize email before any lookup — prevents case-sensitivity mismatch
        String email = request.getEmail().toLowerCase().trim();

        // Namespace lockout counters by tenant (null == super-admin login -> "super" bucket).
        String lockoutTenant = TenantContextHolder.getCurrentSchema();

        // Brute-force gate: refuse a locked account BEFORE verifying the password so the lock
        // cannot be bypassed. Generic message — never reveals whether the email exists.
        long lockRemaining = loginAttemptService.secondsUntilUnlock(lockoutTenant, email);
        if (lockRemaining > 0) {
            throw new AccountLockedException(lockRemaining);
        }

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.getPassword()));
        } catch (AuthenticationException ex) {
            // Count only genuine credential failures; disabled/invited accounts are not brute force.
            if (isBadCredentials(ex)) {
                loginAttemptService.recordFailure(lockoutTenant, email);
            }
            throw ex;
        }

        // Credentials verified — clear the failure counter for this account.
        loginAttemptService.reset(lockoutTenant, email);

        // Check public.super_admins first — Super Admin has no row in any tenant users table
        SuperAdmin superAdmin = superAdminRepository.findByEmail(email).orElse(null);
        if (superAdmin != null) {
            String role        = superAdmin.getRole();
            List<String> perms = RolePermissionMapper.getPermissions(role);
            String tenantId    = "public";

            String accessToken  = jwtUtil.generateAccessToken(superAdmin.getId(), superAdmin.getEmail(), tenantId, role, perms);
            String jti          = UUID.randomUUID().toString();
            String refreshToken = jwtUtil.generateRefreshToken(superAdmin.getId(), superAdmin.getEmail(), tenantId, role, jti);

            tokenService.saveRefreshToken(superAdmin.getId(), tenantId, role, jti);

            log.info("Super Admin {} logged in successfully", superAdmin.getEmail());
            return new TokenResponse(accessToken, refreshToken);
        }

        // Regular tenant user — schema already set in TenantContextHolder by the request interceptor
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException(
                        "User not found: " + email));

        String tenantId    = TenantContextHolder.getCurrentSchema();
        String role        = user.getRole();
        List<String> perms = RolePermissionMapper.getPermissions(role);

        String accessToken  = jwtUtil.generateAccessToken(user.getId(), user.getEmail(), tenantId, role, perms);
        String jti          = UUID.randomUUID().toString();
        String refreshToken = jwtUtil.generateRefreshToken(user.getId(), user.getEmail(), tenantId, role, jti);

        tokenService.saveRefreshToken(user.getId(), tenantId, role, jti);

        log.info("User {} logged in successfully", user.getEmail());
        return new TokenResponse(accessToken, refreshToken, user.getMustChangePassword());
    }

    public TokenResponse changeTempPassword(ChangeTempPasswordRequest request) {
        String email = request.getEmail();
        String tenantIdentifier = request.getTenantIdentifier();

        String lockoutTenant = (tenantIdentifier != null && !tenantIdentifier.isBlank())
                ? "tenant_" + tenantIdentifier.toLowerCase() : "public";
        long lockRemaining = loginAttemptService.secondsUntilUnlock(lockoutTenant, email);
        if (lockRemaining > 0) {
            throw new AccountLockedException(lockRemaining);
        }

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.getCurrentPassword()));
        } catch (AuthenticationException ex) {
            if (isBadCredentials(ex)) {
                loginAttemptService.recordFailure(lockoutTenant, email);
            }
            throw ex;
        }

        loginAttemptService.reset(lockoutTenant, email);

        String tenantSchema = resolveTenantSchemaForEmail(email);
        if (tenantSchema == null || tenantSchema.isBlank()) {
            tenantSchema = (tenantIdentifier != null && !tenantIdentifier.isBlank())
                    ? "tenant_" + tenantIdentifier.toLowerCase() : "tenant_tech_desk";
        }

        TenantContextHolder.setCurrentSchema(tenantSchema);
        try {
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new UserNotFoundException("User not found: " + email));

            user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
            user.setMustChangePassword(false);
            userRepository.save(user);

            String role = user.getRole();
            List<String> perms = RolePermissionMapper.getPermissions(role);

            String accessToken = jwtUtil.generateAccessToken(user.getId(), user.getEmail(), tenantSchema, role, perms);
            String jti = UUID.randomUUID().toString();
            String refreshToken = jwtUtil.generateRefreshToken(user.getId(), user.getEmail(), tenantSchema, role, jti);

            tokenService.saveRefreshToken(user.getId(), tenantSchema, role, jti);

            log.info("User {} updated temporary password and logged in successfully", email);
            return new TokenResponse(accessToken, refreshToken, false);
        } finally {
            TenantContextHolder.clear();
        }
    }

    // A wrong password (or unknown user, hidden as bad credentials by the provider) is brute-force
    // material; a disabled/invited account is not, so it must not count toward the lockout threshold.
    private boolean isBadCredentials(AuthenticationException ex) {
        return ex instanceof BadCredentialsException;
    }

    // Rotates the refresh token and returns a new token pair — replay detection handled inside TokenService
    public TokenResponse refreshToken(RefreshTokenRequest request) {
        String role = jwtUtil.extractRole(request.getRefreshToken());
        List<String> perms = RolePermissionMapper.getPermissions(role);
        return tokenService.validateAndRotate(request.getRefreshToken(), perms);
    }

    // Removes the refresh token from Redis — access token expires naturally
    public MessageResponse logout(RefreshTokenRequest request) {
        tokenService.invalidate(request.getRefreshToken());
        return new MessageResponse("Logged out successfully", true);
    }

    // Sends a password reset link — always returns the same message to prevent email enumeration.
    // Normalizes email to lowercase before lookup to avoid case-mismatch misses.
    public MessageResponse forgotPassword(ForgotPasswordRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        String tenantSchema = TenantContextHolder.getCurrentSchema();

        // Check super_admins first
        SuperAdmin superAdmin = superAdminRepository.findByEmail(email).orElse(null);
        if (superAdmin != null) {
            String resetToken = UUID.randomUUID().toString();

            PasswordResetToken resetRecord = new PasswordResetToken();
            resetRecord.setToken(resetToken);
            resetRecord.setUserId(superAdmin.getId().toString());
            resetRecord.setEmail(superAdmin.getEmail());
            resetRecord.setTenantSchema("public");
            resetRecord.setUsed(false);
            passwordResetTokenRepository.save(resetRecord);

            emailService.sendPasswordResetEmail(superAdmin.getEmail(), resetToken);
            log.info("Password reset token generated for super admin {}", superAdmin.getEmail());
        } else {
            if (tenantSchema == null || "public".equals(tenantSchema)) {
                tenantSchema = resolveTenantSchemaForEmail(email);
            }
            if (tenantSchema != null && !"public".equals(tenantSchema)) {
                TenantContextHolder.setCurrentSchema(tenantSchema);
                try {
                    userRepository.findByEmail(email).ifPresent(user -> {
                        String resetToken = UUID.randomUUID().toString();

                        PasswordResetToken resetRecord = new PasswordResetToken();
                        resetRecord.setToken(resetToken);
                        resetRecord.setUserId(user.getId().toString());
                        resetRecord.setEmail(user.getEmail());
                        resetRecord.setTenantSchema(TenantContextHolder.getCurrentSchema());
                        resetRecord.setUsed(false);
                        passwordResetTokenRepository.save(resetRecord);

                        emailService.sendPasswordResetEmail(user.getEmail(), resetToken);
                        log.info("Password reset token generated for {}", user.getEmail());
                    });
                } finally {
                    TenantContextHolder.clear();
                }
            }
        }

        return new MessageResponse(
                "If that email is registered, a reset link has been sent.", true);
    }

    // Validates the reset token, updates the password, and forces re-login on all devices.
    // Handles both Super Admin (public.super_admins) and tenant user (tenant schema users) accounts.
    public MessageResponse resetPassword(ResetPasswordRequest request) {
        PasswordResetToken resetRecord = passwordResetTokenRepository
                .findById(request.getToken())
                .orElseThrow(() -> new InvalidTokenException(
                        "Reset token is invalid or has expired"));

        if (resetRecord.isUsed()) {
            throw new InvalidTokenException("Reset token has already been used");
        }

        UUID userId = UUID.fromString(resetRecord.getUserId());
        String tenantSchema = resetRecord.getTenantSchema();

        if (tenantSchema == null || tenantSchema.isBlank()) {
            tenantSchema = resolveTenantSchemaForEmail(resetRecord.getEmail());
        }

        if (tenantSchema == null) {
            tenantSchema = "public";
        }

        // Set tenant context BEFORE acquiring any JDBC Connection
        TenantContextHolder.setCurrentSchema(tenantSchema);
        try {
            // Check if this reset token belongs to a Super Admin
            if ("public".equals(tenantSchema)) {
                SuperAdmin superAdmin = superAdminRepository.findById(userId).orElse(null);
                if (superAdmin != null) {
                    superAdmin.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
                    superAdminRepository.save(superAdmin);

                    resetRecord.setUsed(true);
                    passwordResetTokenRepository.save(resetRecord);

                    tokenService.invalidateAllForUser(superAdmin.getId());
                    tokenService.logSecurityEvent(superAdmin.getId(), "public",
                            "PASSWORD_RESET", "USER", superAdmin.getId().toString());

                    log.info("Password reset successful for super admin userId={}", superAdmin.getId());
                    return new MessageResponse("Password reset successful. Please log in again.", true);
                }
            }

            // Regular tenant user path
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new UserNotFoundException("User no longer exists"));

            user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
            user.setMustChangePassword(false);
            userRepository.save(user);

            resetRecord.setUsed(true);
            passwordResetTokenRepository.save(resetRecord);

            // Revoke all sessions so the user has to log in with the new password
            tokenService.invalidateAllForUser(user.getId());
            tokenService.logSecurityEvent(user.getId(), tenantSchema,
                    "PASSWORD_RESET", "USER", user.getId().toString());

            log.info("Password reset successful for userId={}", user.getId());
            return new MessageResponse("Password reset successful. Please log in again.", true);
        } finally {
            TenantContextHolder.clear();
        }
    }

    private String resolveTenantSchemaForEmail(String email) {
        if (superAdminRepository.findByEmail(email).isPresent()) {
            return "public";
        }
        List<Tenant> tenants = tenantRepository.findAll();
        for (Tenant t : tenants) {
            TenantContextHolder.setCurrentSchema(t.getSchemaName());
            try {
                if (userRepository.findByEmail(email).isPresent()) {
                    return t.getSchemaName();
                }
            } finally {
                TenantContextHolder.clear();
            }
        }
        return null;
    }
}
