package com.nexerp.platform.module.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ForbiddenException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.billing.repository.TenantSubscriptionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import com.nexerp.platform.module.dto.ModuleDtos.*;
import com.nexerp.platform.module.entity.ErpModule;
import com.nexerp.platform.module.entity.TenantModule;
import com.nexerp.platform.module.repository.ErpModuleRepository;
import com.nexerp.platform.module.repository.TenantModuleRepository;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ModuleSubscriptionService {

    public static final String PLATFORM_CODE = "PLATFORM";

    private final ErpModuleRepository erpModuleRepository;
    private final TenantModuleRepository tenantModuleRepository;
    private final TenantRepository tenantRepository;
    private final AuditService auditService;
    private final TenantSubscriptionRepository tenantSubscriptionRepository;

    @Autowired
    public ModuleSubscriptionService(
        ErpModuleRepository erpModuleRepository,
        TenantModuleRepository tenantModuleRepository,
        TenantRepository tenantRepository,
        AuditService auditService,
        TenantSubscriptionRepository tenantSubscriptionRepository
    ) {
        this.erpModuleRepository = erpModuleRepository;
        this.tenantModuleRepository = tenantModuleRepository;
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
        this.tenantSubscriptionRepository = tenantSubscriptionRepository;
    }

    public ModuleSubscriptionService(
        ErpModuleRepository erpModuleRepository,
        TenantModuleRepository tenantModuleRepository,
        TenantRepository tenantRepository,
        AuditService auditService
    ) {
        this(erpModuleRepository, tenantModuleRepository, tenantRepository, auditService, null);
    }

    @Transactional(readOnly = true)
    public List<ModuleCatalogItem> listCatalog() {
        return erpModuleRepository.findAllByOrderBySortOrderAsc().stream()
            .map(ModuleCatalogItem::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<String> getActiveModuleCodes(UUID tenantId) {
        return tenantModuleRepository.findActiveModuleCodes(tenantId);
    }

    @Transactional(readOnly = true)
    public TenantSubscriptionSummary getSubscriptionSummary(UUID tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        List<ErpModule> catalog = erpModuleRepository.findAllByOrderBySortOrderAsc();
        Set<String> activeCodes = new HashSet<>(tenantModuleRepository.findActiveModuleCodes(tenantId));

        BigDecimal total = BigDecimal.ZERO;
        int activeCount = 0;
        List<TenantModuleItem> items = new ArrayList<>();
        for (ErpModule mod : catalog) {
            boolean enabled = mod.isCore() || activeCodes.contains(mod.getCode());
            if (enabled) {
                activeCount++;
                total = total.add(mod.getMonthlyPrice());
            }
            items.add(new TenantModuleItem(
                mod.getCode(), mod.getName(), mod.getDescription(),
                mod.getMonthlyPrice(), mod.isCore(), mod.getRequiresModule(), enabled
            ));
        }

        return new TenantSubscriptionSummary(tenant.getCurrency(), total, activeCount, items);
    }

    @Transactional
    public List<String> provisionModules(Tenant tenant, List<String> requestedCodes) {
        List<ErpModule> catalog = erpModuleRepository.findAllByOrderBySortOrderAsc();
        Map<String, ErpModule> byCode = catalog.stream()
            .collect(Collectors.toMap(ErpModule::getCode, m -> m));

        Set<String> resolved = new LinkedHashSet<>();
        resolved.add(PLATFORM_CODE);

        if (requestedCodes == null || requestedCodes.isEmpty()) {
            // Fail-closed: omitting selectedModules only provisions free core PLATFORM (no free mass-enable)
            resolved.add(PLATFORM_CODE);
        } else {
            for (String raw : requestedCodes) {
                String code = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
                ErpModule mod = byCode.get(code);
                if (mod == null) {
                    throw new BadRequestException("Unknown module code: " + raw);
                }
                addWithDependencies(mod, byCode, resolved);
            }
        }

        for (String code : resolved) {
            ErpModule mod = byCode.get(code);
            if (mod != null && tenantModuleRepository.findByTenant_IdAndModuleCode(tenant.getId(), code).isEmpty()) {
                tenantModuleRepository.save(new TenantModule(tenant, code, mod.getMonthlyPrice()));
            }
        }
        return new ArrayList<>(resolved);
    }

    @Transactional
    public TenantSubscriptionSummary toggleModule(
        UUID tenantId,
        UUID actorUserId,
        String moduleCode,
        boolean enabled,
        String ipAddress
    ) {
        String code = moduleCode.trim().toUpperCase(Locale.ROOT);
        ErpModule module = erpModuleRepository.findById(code)
            .orElseThrow(() -> new ResourceNotFoundException("Module not found: " + code));

        if (!enabled && module.isCore()) {
            throw new BadRequestException("Core module '" + module.getName() + "' cannot be disabled");
        }

        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        if (enabled) {
            // Automatically resolve prerequisite modules first, then validate ALL of them (HIGH-10)
            List<ErpModule> catalog = erpModuleRepository.findAllByOrderBySortOrderAsc();
            Map<String, ErpModule> byCode = catalog.stream()
                .collect(Collectors.toMap(ErpModule::getCode, m -> m));
            Set<String> toEnable = new LinkedHashSet<>();
            addWithDependencies(module, byCode, toEnable);

            if (tenantSubscriptionRepository != null) {
                var subOpt = tenantSubscriptionRepository.findByTenant_Id(tenantId);
                for (String c : toEnable) {
                    ErpModule target = byCode.get(c);
                    if (target == null || target.isCore() || target.getMonthlyPrice().compareTo(BigDecimal.ZERO) <= 0) {
                        continue;
                    }
                    boolean entitled = subOpt
                        .map(sub -> sub.isEntitled(OffsetDateTime.now()))
                        .orElse(false);
                    if (!entitled) {
                        throw new ForbiddenException(
                            "An active subscription or valid trial is required to enable paid module '" + target.getName() + "'."
                        );
                    }
                    // Close FIN-02 / HIGH-10 free-ride loophole for both requested module AND prerequisites
                    var sub = subOpt.get();
                    boolean isAlreadyActivePaid = sub.getStatus() == com.nexerp.platform.billing.entity.TenantSubscription.Status.ACTIVE
                        && sub.getCurrentPeriodEnd() != null
                        && sub.getCurrentPeriodEnd().isAfter(OffsetDateTime.now());
                    boolean alreadyActive = tenantModuleRepository.findByTenant_IdAndModuleCode(tenantId, c)
                        .map(tm -> tm.getStatus() == TenantModule.Status.ACTIVE)
                        .orElse(false);
                    if (isAlreadyActivePaid && !alreadyActive) {
                        throw new ForbiddenException(
                            "Your plan is already paid for the current cycle. Mid-cycle paid module additions ('"
                                + target.getName() + "') require an upgrade payment first."
                        );
                    }
                }
            }
            for (String c : toEnable) {
                enableSingle(tenant, byCode.get(c));
            }
            auditService.record(tenant, actorUserId, "MODULE_ENABLED", "ERP_MODULE", code,
                "Enabled module " + code + " ($" + module.getMonthlyPrice() + "/mo)", ipAddress);
        } else {
            // Block disabling if another active module depends on this one
            Set<String> active = new HashSet<>(tenantModuleRepository.findActiveModuleCodes(tenantId));
            List<String> dependents = erpModuleRepository.findAllByOrderBySortOrderAsc().stream()
                .filter(m -> code.equals(m.getRequiresModule()) && active.contains(m.getCode()))
                .map(ErpModule::getName)
                .toList();
            if (!dependents.isEmpty()) {
                throw new BadRequestException(
                    "Disable dependent module(s) first: " + String.join(", ", dependents)
                );
            }
            tenantModuleRepository.findByTenant_IdAndModuleCode(tenantId, code).ifPresent(tm -> {
                tm.setStatus(TenantModule.Status.DISABLED);
                tm.setDisabledAt(OffsetDateTime.now());
                tenantModuleRepository.save(tm);
            });
            auditService.record(tenant, actorUserId, "MODULE_DISABLED", "ERP_MODULE", code,
                "Disabled module " + code, ipAddress);
        }

        return getSubscriptionSummary(tenantId);
    }

    /**
     * Resolves the requested module plus any inactive prerequisite modules
     * that must be paid for during a mid-cycle upgrade.
     */
    @Transactional(readOnly = true)
    public List<ErpModule> resolveInactiveUpgradeModules(UUID tenantId, String moduleCode) {
        return resolveInactiveUpgradeModules(tenantId, List.of(moduleCode == null ? "" : moduleCode));
    }

    /**
     * Resolves multiple requested modules plus any inactive prerequisite modules
     * into a deduplicated list for a single combined upgrade payment.
     */
    @Transactional(readOnly = true)
    public List<ErpModule> resolveInactiveUpgradeModules(UUID tenantId, List<String> moduleCodes) {
        if (moduleCodes == null || moduleCodes.isEmpty()) {
            throw new BadRequestException("Select at least one module to upgrade.");
        }
        List<ErpModule> catalog = erpModuleRepository.findAllByOrderBySortOrderAsc();
        Map<String, ErpModule> byCode = catalog.stream()
            .collect(Collectors.toMap(ErpModule::getCode, m -> m));
        Set<String> needed = new LinkedHashSet<>();
        for (String raw : moduleCodes) {
            String code = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
            ErpModule module = byCode.get(code);
            if (module == null) {
                throw new ResourceNotFoundException("Module not found: " + code);
            }
            if (!module.isCore()) {
                addWithDependencies(module, byCode, needed);
            }
        }

        Set<String> active = new HashSet<>(tenantModuleRepository.findActiveModuleCodes(tenantId));
        List<ErpModule> toPay = new ArrayList<>();
        for (String c : needed) {
            ErpModule m = byCode.get(c);
            if (m != null && !m.isCore() && !active.contains(c)) {
                toPay.add(m);
            }
        }
        return toPay;
    }

    /**
     * Activates an exact list of modules after a verified Razorpay upgrade payment.
     */
    @Transactional
    public void enableModulesAfterUpgradePayment(UUID tenantId, List<String> moduleCodes) {
        if (moduleCodes == null || moduleCodes.isEmpty()) {
            return;
        }
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        List<ErpModule> catalog = erpModuleRepository.findAllByOrderBySortOrderAsc();
        Map<String, ErpModule> byCode = catalog.stream()
            .collect(Collectors.toMap(ErpModule::getCode, m -> m));
        for (String raw : moduleCodes) {
            String code = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
            ErpModule mod = byCode.get(code);
            if (mod != null && !mod.isCore()) {
                enableSingle(tenant, mod);
            }
        }
    }

    private void enableSingle(Tenant tenant, ErpModule module) {
        TenantModule tm = tenantModuleRepository
            .findByTenant_IdAndModuleCode(tenant.getId(), module.getCode())
            .orElseGet(() -> new TenantModule(tenant, module.getCode(), module.getMonthlyPrice()));
        tm.setStatus(TenantModule.Status.ACTIVE);
        tm.setDisabledAt(null);
        tm.setMonthlyPriceSnapshot(module.getMonthlyPrice());
        tenantModuleRepository.save(tm);
    }

    private void addWithDependencies(ErpModule mod, Map<String, ErpModule> byCode, Set<String> target) {
        if (mod.getRequiresModule() != null) {
            ErpModule parent = byCode.get(mod.getRequiresModule());
            if (parent != null && !target.contains(parent.getCode())) {
                addWithDependencies(parent, byCode, target);
            }
        }
        target.add(mod.getCode());
    }
}
