package com.nexerp.platform.auth.controller;

import com.nexerp.platform.auth.dto.AuthActionDtos.*;
import com.nexerp.platform.auth.dto.AuthResponse;
import com.nexerp.platform.auth.dto.LoginRequest;
import com.nexerp.platform.auth.dto.RefreshTokenRequest;
import com.nexerp.platform.auth.service.AuthActionTokenService;
import com.nexerp.platform.auth.service.AuthService;
import com.nexerp.platform.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthActionTokenService authActionTokenService;

    public AuthController(AuthService authService, AuthActionTokenService authActionTokenService) {
        this.authService = authService;
        this.authActionTokenService = authActionTokenService;
    }

    @PostMapping("/login")
    public AuthResponse login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest httpRequest
    ) {
        return authService.login(request, httpRequest.getRemoteAddr());
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(
        @Valid @RequestBody RefreshTokenRequest request,
        HttpServletRequest httpRequest
    ) {
        return authService.refresh(request.refreshToken(), httpRequest.getRemoteAddr());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody(required = false) RefreshTokenRequest request) {
        if (request != null && request.refreshToken() != null) {
            authService.logout(request.refreshToken());
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ActionMessageResponse> forgotPassword(
        @Valid @RequestBody ForgotPasswordRequest request,
        HttpServletRequest httpRequest
    ) {
        authActionTokenService.requestPasswordReset(request.tenantSlug(), request.email(), httpRequest.getRemoteAddr());
        return ResponseEntity.accepted().body(new ActionMessageResponse(
            "If an account matches that organization and email, a password reset link has been sent."
        ));
    }

    @PostMapping("/reset-password")
    public ActionMessageResponse resetPassword(
        @Valid @RequestBody ResetPasswordRequest request,
        HttpServletRequest httpRequest
    ) {
        authActionTokenService.resetPassword(request.token(), request.newPassword(), httpRequest.getRemoteAddr());
        return new ActionMessageResponse("Password has been updated. You can now sign in.");
    }

    @PostMapping("/request-email-verification")
    public ResponseEntity<ActionMessageResponse> requestEmailVerification(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        HttpServletRequest httpRequest
    ) {
        authActionTokenService.requestEmailVerification(currentUser.tenantId(), currentUser.userId(), httpRequest.getRemoteAddr());
        return ResponseEntity.accepted().body(new ActionMessageResponse("Verification link sent if your email is not yet verified."));
    }

    @PostMapping("/verify-email")
    public ActionMessageResponse verifyEmail(
        @Valid @RequestBody VerifyEmailRequest request,
        HttpServletRequest httpRequest
    ) {
        authActionTokenService.verifyEmail(request.token(), httpRequest.getRemoteAddr());
        return new ActionMessageResponse("Email address verified.");
    }

    @GetMapping("/me")
    public AuthenticatedUser me(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return currentUser;
    }
}
