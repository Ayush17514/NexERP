package com.nexerp.platform.billing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Persistent hash-only ledger ensuring each canonical email address
 * can claim at most one 14-day free trial (FIN-06).
 */
@Entity
@Table(name = "trial_consumption_history")
public class TrialConsumption {

    @Id
    @Column(name = "email_hash", nullable = false, length = 64)
    private String emailHash;

    @CreationTimestamp
    @Column(name = "consumed_at", nullable = false, updatable = false)
    private OffsetDateTime consumedAt;

    protected TrialConsumption() {}

    public TrialConsumption(String emailHash) {
        this.emailHash = emailHash;
    }

    public String getEmailHash() { return emailHash; }
    public OffsetDateTime getConsumedAt() { return consumedAt; }

    /**
     * Canonicalizes email (lowercase, trims, strips +alias tag, removes Gmail dots)
     * and returns its SHA-256 hex digest.
     */
    public static String hashCanonicalEmail(String rawEmail) {
        String canonical = rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
        int at = canonical.indexOf('@');
        if (at > 0) {
            String local = canonical.substring(0, at);
            String domain = canonical.substring(at + 1);
            int plus = local.indexOf('+');
            if (plus > 0) {
                local = local.substring(0, plus);
            }
            if (domain.equals("gmail.com") || domain.equals("googlemail.com")) {
                local = local.replace(".", "");
                domain = "gmail.com";
            }
            canonical = local + "@" + domain;
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
