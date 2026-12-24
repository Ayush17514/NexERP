package com.nexerp.common.sequence;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.UUID;

@Service
public class DocumentSequenceService {

    private final DocumentSequenceRepository sequenceRepository;

    public DocumentSequenceService(DocumentSequenceRepository sequenceRepository) {
        this.sequenceRepository = sequenceRepository;
    }

    @Transactional
    public String nextNumber(UUID tenantId, String docType) {
        int year = Year.now().getValue();
        String normalizedType = docType.trim().toUpperCase();
        DocumentSequenceId id = new DocumentSequenceId(tenantId, normalizedType, year);

        DocumentSequence sequence = sequenceRepository
            .findForUpdate(tenantId, normalizedType, year)
            .orElseGet(() -> sequenceRepository.save(new DocumentSequence(id, 1L)));

        long current = sequence.getNextNumber();
        sequence.setNextNumber(current + 1);
        sequenceRepository.save(sequence);

        return String.format("%s-%d-%04d", normalizedType, year, current);
    }
}
