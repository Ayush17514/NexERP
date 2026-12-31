package com.nexerp.platform.billing.repository;

import com.nexerp.platform.billing.entity.TrialConsumption;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrialConsumptionRepository extends JpaRepository<TrialConsumption, String> {
}
