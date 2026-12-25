package com.nexerp.common.idempotency;

import com.nexerp.common.exception.ConflictException;
import com.nexerp.platform.tenant.entity.Tenant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
public class IdempotencyService {

    private final IdempotencyKeyRepository repository;

    public IdempotencyService(IdempotencyKeyRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Optional<IdempotencyKey> findExisting(UUID tenantId, String keyValue) {
        if (keyValue == null || keyValue.isBlank()) {
            return Optional.empty();
        }
        return repository.findByTenant_IdAndKeyValue(tenantId, keyValue.trim());
    }

    @Transactional
    public void recordOrRejectDuplicate(Tenant tenant, String keyValue, String endpoint, int status, String resourceId) {
        if (keyValue == null || keyValue.isBlank()) {
            return;
        }
        String normalized = keyValue.trim();
        if (repository.findByTenant_IdAndKeyValue(tenant.getId(), normalized).isPresent()) {
            throw new ConflictException("Duplicate request detected for Idempotency-Key '" + normalized + "'");
        }
        repository.save(new IdempotencyKey(tenant, normalized, endpoint, status, resourceId));
    }
}
