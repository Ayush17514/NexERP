package com.nexerp.common.sequence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class DocumentSequenceId implements Serializable {

    @Column(name = "tenant_id")
    private UUID tenantId;

    @Column(name = "doc_type", length = 30)
    private String docType;

    @Column(name = "year")
    private int year;

    protected DocumentSequenceId() {}

    public DocumentSequenceId(UUID tenantId, String docType, int year) {
        this.tenantId = tenantId;
        this.docType = docType;
        this.year = year;
    }

    public UUID getTenantId() { return tenantId; }
    public String getDocType() { return docType; }
    public int getYear() { return year; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DocumentSequenceId that)) return false;
        return year == that.year
            && Objects.equals(tenantId, that.tenantId)
            && Objects.equals(docType, that.docType);
    }

    @Override
    public int hashCode() {
        return Objects.hash(tenantId, docType, year);
    }
}
