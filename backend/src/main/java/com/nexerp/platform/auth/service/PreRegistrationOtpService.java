package com.nexerp.platform.auth.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.platform.notification.service.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Stateless, HMAC-SHA256-protected pre-registration email OTP orchestration.
 * Verifies inbox ownership BEFORE any tenant, user, trial, or billing row is created.
 *
 * Security properties:
 * - Server-keyed HMAC over (email, otp, nonce): offline brute-force of 6-digit OTP is infeasible.
 * - Constant-time signature & MAC comparisons prevent timing side-channels.
 * - Bounded per-nonce attempt tracker (max 5 wrong guesses) blocks distributed online brute-force.
 * - Proof token is bound strictly to purpose + canonical email + 30-minute expiry.
 */
@Service
public class PreRegistrationOtpService {

    private static final String HMAC_ALG = "HmacSHA256";
    private static final String PURPOSE_CHALLENGE = "PRE_REG_OTP";
    private static final String PURPOSE_VERIFIED = "PRE_REG_EMAIL_VERIFIED";
    private static final long CHALLENGE_TTL_SECONDS = 600; // 10 minutes
    private static final long PROOF_TTL_SECONDS = 1800;    // 30 minutes
    private static final int MAX_ATTEMPTS_PER_CHALLENGE = 5;
    private static final int MAX_TRACKED_CHALLENGES = 10_000;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder B64_ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_DEC = Base64.getUrlDecoder();

    private final byte[] secretKey;
    private final EmailService emailService;
    private final Map<String, ChallengeAttempts> failedAttempts = new ConcurrentHashMap<>();

    @Autowired
    public PreRegistrationOtpService(
        @Value("${nexerp.security.jwt.secret}") String signingSecret,
        EmailService emailService
    ) {
        if (signingSecret == null || signingSecret.isBlank()) {
            throw new IllegalStateException("Signing secret is required for PreRegistrationOtpService");
        }
        this.secretKey = signingSecret.getBytes(StandardCharsets.UTF_8);
        this.emailService = emailService;
    }

    public SendOtpResult sendOtp(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        if (email.isEmpty() || !email.contains("@")) {
            throw new BadRequestException("Enter a valid email address");
        }

        String otp = String.valueOf(100_000 + RANDOM.nextInt(900_000));
        byte[] nonceBytes = new byte[12];
        RANDOM.nextBytes(nonceBytes);
        String nonce = B64_ENC.encodeToString(nonceBytes);
        long exp = Instant.now().getEpochSecond() + CHALLENGE_TTL_SECONDS;
        String otpMac = hmacBase64("pre-reg-otp:" + email + ":" + otp + ":" + nonce);

        String payload = PURPOSE_CHALLENGE + "|" + email + "|" + exp + "|" + nonce + "|" + otpMac;
        String challengeToken = sign(payload);

        if (emailService != null) {
            emailService.sendEmailVerificationOtp(email, otp);
        }

        return new SendOtpResult(challengeToken, CHALLENGE_TTL_SECONDS);
    }

    public VerifyOtpResult verifyOtp(String rawEmail, String rawCode, String challengeToken) {
        String email = normalizeEmail(rawEmail);
        String code = rawCode == null ? "" : rawCode.trim();
        if (!code.matches("^\\d{6}$")) {
            throw new BadRequestException("Enter a valid 6-digit verification code");
        }

        String[] parts = verifyAndSplit(challengeToken, PURPOSE_CHALLENGE, 5);
        String tokenEmail = parts[1];
        long exp = parseEpoch(parts[2]);
        String nonce = parts[3];
        String expectedOtpMac = parts[4];

        long now = Instant.now().getEpochSecond();
        if (now > exp) {
            failedAttempts.remove(nonce);
            throw new BadRequestException("Verification code has expired. Please request a new code.");
        }
        if (!tokenEmail.equals(email)) {
            throw new BadRequestException("Email address does not match the verification challenge.");
        }

        pruneIfNeeded(now);
        ChallengeAttempts tracker = failedAttempts.computeIfAbsent(nonce, k -> new ChallengeAttempts(exp));
        if (tracker.count.get() >= MAX_ATTEMPTS_PER_CHALLENGE) {
            throw new BadRequestException("Too many incorrect attempts. Please request a new code.");
        }

        String actualOtpMac = hmacBase64("pre-reg-otp:" + email + ":" + code + ":" + nonce);
        if (!constantTimeEquals(expectedOtpMac, actualOtpMac)) {
            int attempts = tracker.count.incrementAndGet();
            if (attempts >= MAX_ATTEMPTS_PER_CHALLENGE) {
                throw new BadRequestException("Too many incorrect attempts. Please request a new code.");
            }
            throw new BadRequestException("Incorrect verification code. Please try again.");
        }

        failedAttempts.remove(nonce);
        long proofExp = now + PROOF_TTL_SECONDS;
        String proofPayload = PURPOSE_VERIFIED + "|" + email + "|" + proofExp;
        String proofToken = sign(proofPayload);

        return new VerifyOtpResult(true, proofToken, PROOF_TTL_SECONDS);
    }

    public void assertValidProof(String rawEmail, String proofToken) {
        if (proofToken == null || proofToken.isBlank()) {
            throw new BadRequestException("Please verify your email address before creating your workspace.");
        }
        String email = normalizeEmail(rawEmail);
        String[] parts = verifyAndSplit(proofToken, PURPOSE_VERIFIED, 3);
        String proofEmail = parts[1];
        long exp = parseEpoch(parts[2]);

        if (Instant.now().getEpochSecond() > exp) {
            throw new BadRequestException("Email verification expired. Please verify your email again.");
        }
        if (!proofEmail.equals(email)) {
            throw new BadRequestException("Verified email does not match the email provided.");
        }
    }

    private String sign(String payload) {
        String encodedPayload = B64_ENC.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String signature = hmacBase64(encodedPayload);
        return encodedPayload + "." + signature;
    }

    private String[] verifyAndSplit(String token, String expectedPurpose, int expectedParts) {
        if (token == null || token.isBlank()) {
            throw new BadRequestException("Missing verification token. Please request a new code.");
        }
        int dot = token.indexOf('.');
        if (dot <= 0 || dot >= token.length() - 1) {
            throw new BadRequestException("Invalid verification token. Please request a new code.");
        }
        String encodedPayload = token.substring(0, dot);
        String providedSig = token.substring(dot + 1);
        String expectedSig = hmacBase64(encodedPayload);
        if (!constantTimeEquals(expectedSig, providedSig)) {
            throw new BadRequestException("Invalid verification token. Please request a new code.");
        }
        String decoded;
        try {
            decoded = new String(B64_DEC.decode(encodedPayload), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid verification token. Please request a new code.");
        }
        String[] parts = decoded.split("\\|", -1);
        if (parts.length != expectedParts || !expectedPurpose.equals(parts[0])) {
            throw new BadRequestException("Invalid verification token. Please request a new code.");
        }
        return parts;
    }

    private String hmacBase64(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(secretKey, HMAC_ALG));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return B64_ENC.encodeToString(raw);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", ex);
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
            a.getBytes(StandardCharsets.UTF_8),
            b.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static long parseEpoch(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Invalid verification token expiration.");
        }
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private void pruneIfNeeded(long now) {
        if (failedAttempts.size() >= MAX_TRACKED_CHALLENGES) {
            failedAttempts.entrySet().removeIf(e -> e.getValue().expiresAtEpoch < now);
        }
    }

    private static final class ChallengeAttempts {
        final long expiresAtEpoch;
        final AtomicInteger count = new AtomicInteger(0);

        ChallengeAttempts(long expiresAtEpoch) {
            this.expiresAtEpoch = expiresAtEpoch;
        }
    }

    public record SendOtpResult(String challengeToken, long expiresInSeconds) {}
    public record VerifyOtpResult(boolean verified, String emailVerificationProof, long expiresInSeconds) {}
}
