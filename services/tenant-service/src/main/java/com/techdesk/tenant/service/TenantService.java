package com.techdesk.tenant.service;

import com.techdesk.tenant.dto.request.CreateTenantRequest;
import com.techdesk.tenant.dto.request.UpdateTenantStatusRequest;
import com.techdesk.tenant.dto.response.TenantResponse;
import com.techdesk.tenant.dto.response.TenantSummaryResponse;
import com.techdesk.tenant.entity.Tenant;
import com.techdesk.tenant.entity.TenantPlan;
import com.techdesk.tenant.entity.TenantStatus;
import com.techdesk.tenant.exception.SchemaProvisioningException;
import com.techdesk.tenant.exception.TenantAlreadyExistsException;
import com.techdesk.tenant.exception.TenantNotFoundException;
import com.techdesk.tenant.repository.TenantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// Handles the full tenant onboarding flow — schema creation, migrations, admin user, and email
@Service
public class TenantService {

    private static final Logger log = LoggerFactory.getLogger(TenantService.class);

    // Whitelist regex — must match TenantConnectionProvider's SAFE_SCHEMA
    private static final Pattern SAFE_SCHEMA = Pattern.compile("^tenant_[a-z0-9_]+$");

    // Excludes visually ambiguous characters like 0/O and l/I to reduce copy-paste errors
    private static final String TEMP_PASSWORD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789!@#$%";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final TenantRepository tenantRepository;
    private final SchemaProvisioningService schemaProvisioningService;
    private final EmailService emailService;
    private final JdbcTemplate jdbcTemplate;
    private final BCryptPasswordEncoder passwordEncoder;

    public TenantService(TenantRepository tenantRepository,
                         SchemaProvisioningService schemaProvisioningService,
                         EmailService emailService,
                         JdbcTemplate jdbcTemplate,
                         BCryptPasswordEncoder passwordEncoder) {
        this.tenantRepository = tenantRepository;
        this.schemaProvisioningService = schemaProvisioningService;
        this.emailService = emailService;
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    // Creates schema, runs migrations, creates admin user, sends email.
    // On any failure after the tenant record is saved, the record is deleted to prevent ghost PENDING tenants.
    public TenantResponse createTenant(CreateTenantRequest request) {
        log.info("Processing tenant creation request for: {}", request.getCompanyName());

        if (tenantRepository.existsByName(request.getCompanyName())) {
            throw new TenantAlreadyExistsException(request.getCompanyName());
        }

        String schemaName = generateSchemaName(request.getCompanyName());

        // Also check the generated schema name — "Acme Corp" and "Acme-Corp" both map to tenant_acme_corp
        if (tenantRepository.existsBySchemaName(schemaName)) {
            throw new TenantAlreadyExistsException(request.getCompanyName());
        }

        Tenant tenant = new Tenant();
        tenant.setId(UUID.randomUUID());
        tenant.setName(request.getCompanyName());
        tenant.setSchemaName(schemaName);
        tenant.setStatus(TenantStatus.PENDING);
        tenant.setPlan(TenantPlan.valueOf(request.getPlan()));

        // Catches the rare case where two concurrent requests both pass the name check
        try {
            tenantRepository.save(tenant);
        } catch (DataIntegrityViolationException ex) {
            throw new TenantAlreadyExistsException(request.getCompanyName());
        }

        try {
            schemaProvisioningService.provisionSchema(schemaName);

            String temporaryPassword = generateTemporaryPassword();
            String hashedPassword = passwordEncoder.encode(temporaryPassword);

            createDefaultAdminUser(schemaName, request, hashedPassword);

            // Email failure is non-fatal — tenant is already active at this point
            emailService.sendWelcomeEmail(
                    request.getAdminEmail(),
                    request.getAdminFirstName(),
                    request.getCompanyName(),
                    temporaryPassword
            );

            tenant.setStatus(TenantStatus.ACTIVE);
            tenantRepository.save(tenant);

            log.info("Tenant '{}' successfully onboarded with schema '{}'.", request.getCompanyName(), schemaName);

        } catch (Exception ex) {
            // Clean up the orphan tenant record so it doesn't stay as PENDING forever
            log.error("Tenant onboarding failed for '{}'. Cleaning up tenant record.", request.getCompanyName(), ex);
            try {
                tenantRepository.delete(tenant);
            } catch (Exception cleanupEx) {
                log.error("CRITICAL: Failed to clean up orphan tenant record id={}. Manual cleanup required.", tenant.getId(), cleanupEx);
            }
            // SchemaProvisioningException already drops the schema itself on internal failure.
            // Any other exception means schema provisioning succeeded but a later step
            // (admin user creation, etc.) failed — the schema is now orphaned and must be dropped too.
            if (!(ex instanceof SchemaProvisioningException)) {
                schemaProvisioningService.dropSchema(schemaName);
            }
            throw ex;
        }

        return new TenantResponse(
                tenant.getId(),
                tenant.getName(),
                tenant.getSchemaName(),
                tenant.getStatus(),
                tenant.getPlan(),
                request.getAdminEmail(),
                tenant.getCreatedAt()
        );
    }

    // Returns paginated tenants, optionally filtered by status
    @Transactional(readOnly = true)
    public Page<TenantSummaryResponse> getAllTenants(TenantStatus status, Pageable pageable) {
        Page<Tenant> tenants = (status != null)
                ? tenantRepository.findByStatus(status, pageable)
                : tenantRepository.findAll(pageable);

        return tenants.map(this::toSummary);
    }

    // Fetches a single tenant by ID — returns 404 via TenantNotFoundException if not found
    @Transactional(readOnly = true)
    public TenantSummaryResponse getTenantById(UUID tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException(tenantId.toString()));
        return toSummary(tenant);
    }

    // Updates tenant to ACTIVE or SUSPENDED
    @Transactional
    public TenantSummaryResponse updateTenantStatus(UUID tenantId, UpdateTenantStatusRequest request) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException(tenantId.toString()));

        // valueOf() is safe here — @Pattern on the DTO already validated the string is ACTIVE or SUSPENDED
        TenantStatus newStatus = TenantStatus.valueOf(request.getStatus());
        tenant.setStatus(newStatus);
        tenantRepository.save(tenant);

        log.info("Tenant '{}' status updated to {}.", tenant.getName(), newStatus);

        return toSummary(tenant);
    }

    // Converts company name to a valid PostgreSQL schema name e.g. "Acme Corp" -> "tenant_acme_corp"
    String generateSchemaName(String companyName) {
        String normalized = companyName
                .toLowerCase()
                .replaceAll("[^a-z0-9]", "_")
                .replaceAll("_+", "_")
                .replaceAll("^_|_$", "");
        return "tenant_" + normalized;
    }

    private String generateTemporaryPassword() {
        return SECURE_RANDOM
                .ints(14, 0, TEMP_PASSWORD_CHARS.length())
                .mapToObj(i -> String.valueOf(TEMP_PASSWORD_CHARS.charAt(i)))
                .collect(Collectors.joining());
    }

    // Well-known id seeded by V13__seed_default_roles_permissions.sql — same in every tenant schema
    private static final UUID COMPANY_ADMIN_ROLE_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");

    // Inserts the first COMPANY_ADMIN directly into the new schema using raw SQL.
    // schemaName is validated against SAFE_SCHEMA before use — SQL injection is not possible.
    private void createDefaultAdminUser(String schemaName, CreateTenantRequest request, String hashedPassword) {
        // Defense-in-depth: re-validate schema name before embedding in SQL
        if (!SAFE_SCHEMA.matcher(schemaName).matches()) {
            throw new IllegalStateException("Refused to insert user: invalid schema name format: " + schemaName);
        }

        String sql = String.format(
            "INSERT INTO \"%s\".users (id, email, password_hash, first_name, last_name, role, role_id, status, must_change_password) " +
            // ACTIVE, not INVITED: the welcome email delivers a temporary password directly,
            // so the admin must be able to log in with it. INVITED is reserved for the
            // accept-invite token flow (user-service), where no password exists yet.
            // must_change_password forces a new password on the admin's first login.
            "VALUES (?, ?, ?, ?, ?, 'COMPANY_ADMIN', ?, 'ACTIVE', true)",
            schemaName
        );

        jdbcTemplate.update(sql,
                UUID.randomUUID(),
                request.getAdminEmail(),
                hashedPassword,
                request.getAdminFirstName(),
                request.getAdminLastName(),
                COMPANY_ADMIN_ROLE_ID
        );

        log.info("Default COMPANY_ADMIN created in schema '{}' for email '{}'.", schemaName, request.getAdminEmail());
    }

    private TenantSummaryResponse toSummary(Tenant t) {
        return new TenantSummaryResponse(
                t.getId(), t.getName(), t.getSchemaName(),
                t.getStatus(), t.getPlan(), t.getCreatedAt()
        );
    }
}
