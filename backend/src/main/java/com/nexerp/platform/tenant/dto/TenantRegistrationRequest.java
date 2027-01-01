package com.nexerp.platform.tenant.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record TenantRegistrationRequest(
    @NotBlank(message = "Organization name is required")
    @Size(max = 150, message = "Organization name must not exceed 150 characters")
    String organizationName,

    @NotBlank(message = "Organization slug is required")
    @Size(min = 3, max = 100, message = "Organization slug must be between 3 and 100 characters")
    @Pattern(
        regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$",
        message = "Slug must contain lowercase letters, numbers, and single hyphens only"
    )
    String organizationSlug,

    @NotBlank(message = "Owner first name is required")
    @Size(max = 100, message = "First name must not exceed 100 characters")
    String ownerFirstName,

    @Size(max = 100, message = "Last name must not exceed 100 characters")
    String ownerLastName,

    @NotBlank(message = "Owner email is required")
    @Email(message = "Owner email must be a valid email address")
    @Size(max = 255, message = "Email must not exceed 255 characters")
    String ownerEmail,

    @NotBlank(message = "Owner password is required")
    @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters")
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).+$",
        message = "Password must include uppercase, lowercase, a number, and a special character"
    )
    String ownerPassword,

    List<String> selectedModules,

    @Pattern(regexp = "^(USD|INR|EUR|GBP)$", message = "Currency must be USD, INR, EUR, or GBP")
    String currency,

    @Size(max = 100, message = "Industry must not exceed 100 characters")
    String industry,

    @Size(max = 30, message = "Tax ID / GSTIN must not exceed 30 characters")
    String gstin,

    @Size(max = 30, message = "Phone number must not exceed 30 characters")
    String phone,

    @Size(max = 100, message = "City must not exceed 100 characters")
    String city,

    Boolean consentAccepted,

    @Size(max = 40, message = "Policy version must not exceed 40 characters")
    String policyVersion,

    @Pattern(regexp = "^(TRIAL|PAID)$", message = "planMode must be TRIAL or PAID")
    String planMode,

    String emailVerificationProof
) {
    public TenantRegistrationRequest(
        String organizationName,
        String organizationSlug,
        String ownerFirstName,
        String ownerLastName,
        String ownerEmail,
        String ownerPassword
    ) {
        this(organizationName, organizationSlug, ownerFirstName, ownerLastName, ownerEmail, ownerPassword,
            null, "USD", null, null, null, null, null, null, "TRIAL", null);
    }

    public TenantRegistrationRequest(
        String organizationName,
        String organizationSlug,
        String ownerFirstName,
        String ownerLastName,
        String ownerEmail,
        String ownerPassword,
        List<String> selectedModules
    ) {
        this(organizationName, organizationSlug, ownerFirstName, ownerLastName, ownerEmail, ownerPassword,
            selectedModules, "USD", null, null, null, null, null, null, "TRIAL", null);
    }

    public TenantRegistrationRequest(
        String organizationName,
        String organizationSlug,
        String ownerFirstName,
        String ownerLastName,
        String ownerEmail,
        String ownerPassword,
        List<String> selectedModules,
        String currency
    ) {
        this(organizationName, organizationSlug, ownerFirstName, ownerLastName, ownerEmail, ownerPassword,
            selectedModules, currency, null, null, null, null, null, null, "TRIAL", null);
    }
}
