package com.nexerp.platform.module.repository;

import com.nexerp.platform.module.entity.ErpModule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ErpModuleRepository extends JpaRepository<ErpModule, String> {
    List<ErpModule> findAllByOrderBySortOrderAsc();
}
