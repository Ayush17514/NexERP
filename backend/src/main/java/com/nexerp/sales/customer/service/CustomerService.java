package com.nexerp.sales.customer.service;

import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.sales.customer.dto.CustomerRequest;
import com.nexerp.sales.customer.dto.CustomerResponse;
import com.nexerp.sales.customer.entity.Customer;
import com.nexerp.sales.customer.repository.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final TenantRepository tenantRepository;
    private final AuditService auditService;

    public CustomerService(
        CustomerRepository customerRepository,
        TenantRepository tenantRepository,
        AuditService auditService
    ) {
        this.customerRepository = customerRepository;
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> list(UUID tenantId) {
        return customerRepository.findAllByTenant_IdOrderByNameAsc(tenantId).stream()
            .map(CustomerResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(UUID tenantId, UUID customerId) {
        return CustomerResponse.from(requireCustomer(tenantId, customerId));
    }

    @Transactional
    public CustomerResponse create(UUID tenantId, UUID actorUserId, CustomerRequest request, String ipAddress) {
        String code = request.code().trim().toUpperCase();
        if (customerRepository.existsByTenant_IdAndCodeIgnoreCase(tenantId, code)) {
            throw new ConflictException("Customer code '" + code + "' already exists in this organization");
        }
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        Customer customer = customerRepository.save(new Customer(
            tenant, code, request.name().trim(),
            trimOrNull(request.email()), trimOrNull(request.phone()), trimOrNull(request.address())
        ));

        auditService.record(tenant, actorUserId, "CUSTOMER_CREATED", "CUSTOMER",
            customer.getId().toString(), "Created customer " + customer.getCode(), ipAddress);
        return CustomerResponse.from(customer);
    }

    @Transactional
    public CustomerResponse update(
        UUID tenantId, UUID actorUserId, UUID customerId, CustomerRequest request, String ipAddress
    ) {
        Customer customer = requireCustomer(tenantId, customerId);
        String code = request.code().trim().toUpperCase();
        if (customerRepository.existsByTenant_IdAndCodeIgnoreCaseAndIdNot(tenantId, code, customerId)) {
            throw new ConflictException("Customer code '" + code + "' already exists in this organization");
        }

        customer.setCode(code);
        customer.setName(request.name().trim());
        customer.setEmail(trimOrNull(request.email()));
        customer.setPhone(trimOrNull(request.phone()));
        customer.setAddress(trimOrNull(request.address()));
        if (request.status() != null) {
            customer.setStatus(request.status());
        }
        customer = customerRepository.save(customer);

        auditService.record(customer.getTenant(), actorUserId, "CUSTOMER_UPDATED", "CUSTOMER",
            customer.getId().toString(), "Updated customer " + customer.getCode(), ipAddress);
        return CustomerResponse.from(customer);
    }

    @Transactional
    public CustomerResponse deactivate(UUID tenantId, UUID actorUserId, UUID customerId, String ipAddress) {
        Customer customer = requireCustomer(tenantId, customerId);
        customer.setStatus(Customer.Status.INACTIVE);
        customer = customerRepository.save(customer);

        auditService.record(customer.getTenant(), actorUserId, "CUSTOMER_DEACTIVATED", "CUSTOMER",
            customer.getId().toString(), "Deactivated customer " + customer.getCode(), ipAddress);
        return CustomerResponse.from(customer);
    }

    private Customer requireCustomer(UUID tenantId, UUID customerId) {
        return customerRepository.findByTenant_IdAndId(tenantId, customerId)
            .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
    }

    private static String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }
}
