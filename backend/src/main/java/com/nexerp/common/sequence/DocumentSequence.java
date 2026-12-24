package com.nexerp.common.sequence;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "document_sequences")
public class DocumentSequence {

    @EmbeddedId
    private DocumentSequenceId id;

    @Column(name = "next_number", nullable = false)
    private long nextNumber = 1;

    protected DocumentSequence() {}

    public DocumentSequence(DocumentSequenceId id, long nextNumber) {
        this.id = id;
        this.nextNumber = nextNumber;
    }

    public DocumentSequenceId getId() { return id; }
    public long getNextNumber() { return nextNumber; }
    public void setNextNumber(long nextNumber) { this.nextNumber = nextNumber; }
}
