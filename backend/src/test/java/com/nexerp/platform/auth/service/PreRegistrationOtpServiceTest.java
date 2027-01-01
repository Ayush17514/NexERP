package com.nexerp.platform.auth.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.platform.notification.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PreRegistrationOtpServiceTest {

    private EmailService emailService;
    private PreRegistrationOtpService service;

    @BeforeEach
    void setUp() {
        emailService = mock(EmailService.class);
        service = new PreRegistrationOtpService("test-signing-secret-must-be-long-enough-123456", emailService);
    }

    @Test
    void sendAndVerify_validOtp_issuesProofForExactEmail() {
        var sent = service.sendOtp("Owner@Example.com");

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendEmailVerificationOtp(eq("owner@example.com"), otpCaptor.capture());
        String otp = otpCaptor.getValue();
        assertTrue(otp.matches("^\\d{6}$"));

        var verified = service.verifyOtp("owner@example.com", otp, sent.challengeToken());
        assertTrue(verified.verified());
        assertNotNull(verified.emailVerificationProof());

        assertDoesNotThrow(() -> service.assertValidProof("OWNER@example.com", verified.emailVerificationProof()));
        assertThrows(BadRequestException.class,
            () -> service.assertValidProof("attacker@example.com", verified.emailVerificationProof()));
    }

    @Test
    void verify_wrongOtpFiveTimes_locksOutChallenge() {
        var sent = service.sendOtp("owner@example.com");
        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendEmailVerificationOtp(eq("owner@example.com"), otpCaptor.capture());
        String realOtp = otpCaptor.getValue();
        String wrongOtp = realOtp.equals("000000") ? "111111" : "000000";

        for (int i = 0; i < 5; i++) {
            assertThrows(BadRequestException.class,
                () -> service.verifyOtp("owner@example.com", wrongOtp, sent.challengeToken()));
        }

        // Even the real OTP is rejected once the challenge is exhausted
        assertThrows(BadRequestException.class,
            () -> service.verifyOtp("owner@example.com", realOtp, sent.challengeToken()));
    }

    @Test
    void assertValidProof_missingOrTamperedToken_rejected() {
        assertThrows(BadRequestException.class, () -> service.assertValidProof("a@b.com", null));
        assertThrows(BadRequestException.class, () -> service.assertValidProof("a@b.com", ""));
        assertThrows(BadRequestException.class, () -> service.assertValidProof("a@b.com", "fake.token"));
    }
}
