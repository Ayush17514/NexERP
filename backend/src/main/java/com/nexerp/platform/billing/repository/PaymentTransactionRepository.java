package com.nexerp.platform.billing.repository;

import com.nexerp.platform.billing.entity.PaymentTransaction;
import com.nexerp.platform.billing.entity.TenantSubscription.Provider;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PaymentTransaction t WHERE t.provider = :provider AND t.externalOrderId = :orderId")
    Optional<PaymentTransaction> findForUpdateByProviderAndOrderId(
        @Param("provider") Provider provider,
        @Param("orderId") String orderId
    );
}
