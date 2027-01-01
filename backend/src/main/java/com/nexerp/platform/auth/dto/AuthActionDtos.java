package com.nexerp.platform.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthActionDtos {

    private AuthActionDtos() {}

    public record ForgotPasswordRequest(
        @NotBlank String tenantSlug,
        @NotBlank @Email String email
    ) {}

    public record ResetPasswordRequest(
        @NotBlank String token,
        @NotBlank
        @Size(min = 8, max = 128)
        @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z\\d]).+$",
            message = "Password must include uppercase, lowercase, number, and symbol"
        )
        String newPassword
    ) {}

    public record VerifyEmailRequest(
        @NotBlank String token
    ) {}

    public record VerifyEmailOtpRequest(
        @NotBlank
        @Pattern(regexp = "^\\d{6}$", message = "Enter a valid 6-digit verification code")
        String code
    ) {}

    public record ActionMessageResponse(
        String message
    ) {}
}
