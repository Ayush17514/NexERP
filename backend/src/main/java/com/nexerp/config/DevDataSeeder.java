package com.nexerp.config;

import com.nexerp.accounting.dto.AccountingDtos.*;
import com.nexerp.accounting.entity.GlAccount;
import com.nexerp.accounting.service.AccountingService;
import com.nexerp.crm.entity.CrmLead;
import com.nexerp.crm.service.CrmService;
import com.nexerp.hr.entity.HrLeaveRequest;
import com.nexerp.hr.service.HrService;
import com.nexerp.inventory.catalog.dto.CreateProductRequest;
import com.nexerp.inventory.catalog.dto.ProductCategoryRequest;
import com.nexerp.inventory.catalog.dto.ProductCategoryResponse;
import com.nexerp.inventory.catalog.dto.ProductResponse;
import com.nexerp.inventory.catalog.service.ProductCategoryService;
import com.nexerp.inventory.catalog.service.ProductService;
import com.nexerp.inventory.stock.dto.StockMovementRequest;
import com.nexerp.inventory.stock.dto.StockTransferRequest;
import com.nexerp.inventory.stock.entity.StockMovement;
import com.nexerp.inventory.stock.service.StockService;
import com.nexerp.inventory.warehouse.dto.WarehouseRequest;
import com.nexerp.inventory.warehouse.dto.WarehouseResponse;
import com.nexerp.inventory.warehouse.service.WarehouseService;
import com.nexerp.platform.access.entity.Role;
import com.nexerp.platform.access.repository.RoleRepository;
import com.nexerp.platform.auth.dto.AuthResponse;
import com.nexerp.platform.tenant.dto.TenantRegistrationRequest;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.platform.tenant.service.TenantRegistrationService;
import com.nexerp.platform.user.dto.CreateUserRequest;
import com.nexerp.platform.user.service.UserService;
import com.nexerp.sales.customer.dto.CustomerRequest;
import com.nexerp.sales.customer.dto.CustomerResponse;
import com.nexerp.sales.customer.service.CustomerService;
import com.nexerp.sales.invoice.dto.GenerateInvoiceRequest;
import com.nexerp.sales.invoice.dto.InvoiceResponse;
import com.nexerp.sales.invoice.dto.RecordPaymentRequest;
import com.nexerp.sales.invoice.entity.Payment;
import com.nexerp.sales.invoice.service.InvoiceService;
import com.nexerp.sales.order.dto.CreateSalesOrderRequest;
import com.nexerp.sales.order.dto.SalesOrderResponse;
import com.nexerp.sales.order.service.SalesOrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Component
@Profile("dev")
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);
    private static final String DEMO_SLUG = "acme-corp";
    private static final String DEMO_PASSWORD = "Password@123";
    private static final String SEED_IP = "127.0.0.1";

    private final TenantRepository tenantRepository;
    private final TenantRegistrationService tenantRegistrationService;
    private final RoleRepository roleRepository;
    private final UserService userService;
    private final ProductCategoryService categoryService;
    private final ProductService productService;
    private final WarehouseService warehouseService;
    private final StockService stockService;
    private final CustomerService customerService;
    private final SalesOrderService salesOrderService;
    private final InvoiceService invoiceService;
    private final AccountingService accountingService;
    private final CrmService crmService;
    private final HrService hrService;

    public DevDataSeeder(
        TenantRepository tenantRepository,
        TenantRegistrationService tenantRegistrationService,
        RoleRepository roleRepository,
        UserService userService,
        ProductCategoryService categoryService,
        ProductService productService,
        WarehouseService warehouseService,
        StockService stockService,
        CustomerService customerService,
        SalesOrderService salesOrderService,
        InvoiceService invoiceService,
        AccountingService accountingService,
        CrmService crmService,
        HrService hrService
    ) {
        this.tenantRepository = tenantRepository;
        this.tenantRegistrationService = tenantRegistrationService;
        this.roleRepository = roleRepository;
        this.userService = userService;
        this.categoryService = categoryService;
        this.productService = productService;
        this.warehouseService = warehouseService;
        this.stockService = stockService;
        this.customerService = customerService;
        this.salesOrderService = salesOrderService;
        this.invoiceService = invoiceService;
        this.accountingService = accountingService;
        this.crmService = crmService;
        this.hrService = hrService;
    }

    @Override
    public void run(ApplicationArguments args) {
        var existingTenant = tenantRepository.findBySlug(DEMO_SLUG);
        if (existingTenant.isPresent()) {
            UUID tId = existingTenant.get().getId();
            seedWave2ModulesIfEmpty(tId, null);
            log.info("Demo tenant '{}' already exists — verified Accounting/CRM/HR seed data.", DEMO_SLUG);
            return;
        }

        log.info("Seeding NexERP demo organization '{}'...", DEMO_SLUG);

        // 1. Register demo organization + OWNER + default roles
        AuthResponse ownerAuth = tenantRegistrationService.register(
            new TenantRegistrationRequest(
                "Acme Corp",
                DEMO_SLUG,
                "Aarav",
                "Mehta",
                "owner@acme.local",
                DEMO_PASSWORD
            ),
            SEED_IP
        );
        UUID tenantId = ownerAuth.tenant().id();
        UUID ownerId = ownerAuth.user().id();

        // 2. Team users across default roles
        Role adminRole = roleRepository.findByTenant_IdAndNameIgnoreCase(tenantId, "ADMIN").orElseThrow();
        Role managerRole = roleRepository.findByTenant_IdAndNameIgnoreCase(tenantId, "MANAGER").orElseThrow();
        Role employeeRole = roleRepository.findByTenant_IdAndNameIgnoreCase(tenantId, "EMPLOYEE").orElseThrow();

        userService.createUser(tenantId, ownerId,
            new CreateUserRequest("Priya", "Nair", "admin@acme.local", DEMO_PASSWORD, List.of(adminRole.getId())), SEED_IP);
        userService.createUser(tenantId, ownerId,
            new CreateUserRequest("Rohan", "Verma", "manager@acme.local", DEMO_PASSWORD, List.of(managerRole.getId())), SEED_IP);
        userService.createUser(tenantId, ownerId,
            new CreateUserRequest("Sneha", "Patel", "employee@acme.local", DEMO_PASSWORD, List.of(employeeRole.getId())), SEED_IP);

        // 3. Product categories
        ProductCategoryResponse electronics = categoryService.create(tenantId, ownerId,
            new ProductCategoryRequest("Electronics", "Laptops, monitors, and IT hardware", null), SEED_IP);
        ProductCategoryResponse furniture = categoryService.create(tenantId, ownerId,
            new ProductCategoryRequest("Office Furniture", "Chairs, desks, and workspace gear", null), SEED_IP);
        ProductCategoryResponse packaging = categoryService.create(tenantId, ownerId,
            new ProductCategoryRequest("Packaging", "Shipping cartons and supplies", null), SEED_IP);

        // 4. Products
        ProductResponse laptop = productService.create(tenantId, ownerId,
            new CreateProductRequest(electronics.id(), "SKU-LAP-01", "ProBook 14 Laptop",
                "14-inch business ultrabook", "UNIT", new BigDecimal("1199.00"), new BigDecimal("10")), SEED_IP);
        ProductResponse monitor = productService.create(tenantId, ownerId,
            new CreateProductRequest(electronics.id(), "SKU-MON-02", "27\" 4K Monitor",
                "IPS UHD display with USB-C", "UNIT", new BigDecimal("399.00"), new BigDecimal("12")), SEED_IP);
        ProductResponse chair = productService.create(tenantId, ownerId,
            new CreateProductRequest(furniture.id(), "SKU-CHR-03", "Ergonomic Mesh Chair",
                "Adjustable lumbar office chair", "UNIT", new BigDecimal("249.00"), new BigDecimal("8")), SEED_IP);
        ProductResponse desk = productService.create(tenantId, ownerId,
            new CreateProductRequest(furniture.id(), "SKU-DSK-04", "Standing Desk Frame",
                "Dual-motor height adjustable frame", "UNIT", new BigDecimal("420.00"), new BigDecimal("6")), SEED_IP);
        ProductResponse boxes = productService.create(tenantId, ownerId,
            new CreateProductRequest(packaging.id(), "SKU-BOX-05", "Shipping Cartons (50pk)",
                "Heavy-duty corrugated boxes", "PACK", new BigDecimal("35.00"), new BigDecimal("25")), SEED_IP);

        // 5. Warehouses
        WarehouseResponse whMum = warehouseService.create(tenantId, ownerId,
            new WarehouseRequest("WH-MUM", "Mumbai Central", "Andheri East, Mumbai", null), SEED_IP);
        WarehouseResponse whDel = warehouseService.create(tenantId, ownerId,
            new WarehouseRequest("WH-DEL", "Delhi North Hub", "Okhla Phase III, New Delhi", null), SEED_IP);

        // 6. Initial inbound stock movements (some intentionally below reorder level for alerts)
        inbound(tenantId, ownerId, whMum.id(), laptop.id(), "28", "PO-1001", "Opening stock");
        inbound(tenantId, ownerId, whMum.id(), monitor.id(), "7", "PO-1002", "Opening stock (low)");
        inbound(tenantId, ownerId, whMum.id(), chair.id(), "18", "PO-1003", "Opening stock");
        inbound(tenantId, ownerId, whMum.id(), desk.id(), "3", "PO-1004", "Opening stock (low)");
        inbound(tenantId, ownerId, whMum.id(), boxes.id(), "60", "PO-1005", "Opening stock");

        inbound(tenantId, ownerId, whDel.id(), laptop.id(), "12", "PO-1006", "Opening stock");
        inbound(tenantId, ownerId, whDel.id(), monitor.id(), "15", "PO-1007", "Opening stock");
        inbound(tenantId, ownerId, whDel.id(), boxes.id(), "20", "PO-1008", "Opening stock (low)");

        // 7. Inter-warehouse transfer
        stockService.transferStock(tenantId, ownerId,
            new StockTransferRequest(whMum.id(), whDel.id(), laptop.id(), new BigDecimal("4"), "North region rebalance"),
            SEED_IP);

        // 8. Customers
        CustomerResponse globalRetail = customerService.create(tenantId, ownerId,
            new CustomerRequest("CUST-001", "Global Retail Ltd", "procurement@globalretail.local", "+91-98200-11111", "Mumbai", null), SEED_IP);
        CustomerResponse apexSolutions = customerService.create(tenantId, ownerId,
            new CustomerRequest("CUST-002", "Apex Solutions", "billing@apexsolutions.local", "+91-98111-22222", "Gurugram", null), SEED_IP);
        CustomerResponse vertexInteriors = customerService.create(tenantId, ownerId,
            new CustomerRequest("CUST-003", "Vertex Interiors", "orders@vertexinteriors.local", "+91-98450-33333", "Bengaluru", null), SEED_IP);

        // 9. Sales Orders & Invoices covering every workflow state
        // Order 1: Approved -> Invoiced -> PAID
        SalesOrderResponse so1 = salesOrderService.create(tenantId, ownerId,
            new CreateSalesOrderRequest(globalRetail.id(), whMum.id(), BigDecimal.ZERO, new BigDecimal("18"), "Q4 laptop refresh",
                List.of(new CreateSalesOrderRequest.OrderItemRequest(laptop.id(), new BigDecimal("3"), null))), SEED_IP);
        salesOrderService.submitForApproval(tenantId, ownerId, so1.id(), SEED_IP);
        salesOrderService.approve(tenantId, ownerId, so1.id(), SEED_IP);
        InvoiceResponse inv1 = invoiceService.generateFromOrder(tenantId, ownerId, so1.id(),
            new GenerateInvoiceRequest(LocalDate.now().plusDays(15)), SEED_IP);
        invoiceService.recordPayment(tenantId, ownerId, inv1.id(),
            new RecordPaymentRequest(inv1.totalAmount(), Payment.PaymentMethod.BANK_TRANSFER, "UTR-900412", "Settled in full"), SEED_IP);

        // Order 2: Approved -> Invoiced -> PARTIALLY_PAID
        SalesOrderResponse so2 = salesOrderService.create(tenantId, ownerId,
            new CreateSalesOrderRequest(apexSolutions.id(), whDel.id(), new BigDecimal("50"), new BigDecimal("18"), "Monitor bundle",
                List.of(new CreateSalesOrderRequest.OrderItemRequest(monitor.id(), new BigDecimal("5"), null))), SEED_IP);
        salesOrderService.submitForApproval(tenantId, ownerId, so2.id(), SEED_IP);
        salesOrderService.approve(tenantId, ownerId, so2.id(), SEED_IP);
        InvoiceResponse inv2 = invoiceService.generateFromOrder(tenantId, ownerId, so2.id(),
            new GenerateInvoiceRequest(LocalDate.now().plusDays(30)), SEED_IP);
        invoiceService.recordPayment(tenantId, ownerId, inv2.id(),
            new RecordPaymentRequest(new BigDecimal("1000.00"), Payment.PaymentMethod.UPI, "UPI-774123", "50% advance"), SEED_IP);

        // Order 3: Approved (stock reserved, ready for invoicing)
        SalesOrderResponse so3 = salesOrderService.create(tenantId, ownerId,
            new CreateSalesOrderRequest(vertexInteriors.id(), whMum.id(), BigDecimal.ZERO, new BigDecimal("12"), "Studio seating order",
                List.of(new CreateSalesOrderRequest.OrderItemRequest(chair.id(), new BigDecimal("6"), null))), SEED_IP);
        salesOrderService.submitForApproval(tenantId, ownerId, so3.id(), SEED_IP);
        salesOrderService.approve(tenantId, ownerId, so3.id(), SEED_IP);

        // Order 4: Pending approval (ready to approve in UI)
        SalesOrderResponse so4 = salesOrderService.create(tenantId, ownerId,
            new CreateSalesOrderRequest(globalRetail.id(), whMum.id(), BigDecimal.ZERO, BigDecimal.ZERO, "Packaging restock",
                List.of(new CreateSalesOrderRequest.OrderItemRequest(boxes.id(), new BigDecimal("10"), null))), SEED_IP);
        salesOrderService.submitForApproval(tenantId, ownerId, so4.id(), SEED_IP);

        // Order 5: Draft
        salesOrderService.create(tenantId, ownerId,
            new CreateSalesOrderRequest(apexSolutions.id(), whDel.id(), BigDecimal.ZERO, BigDecimal.ZERO, "Upcoming laptop order",
                List.of(new CreateSalesOrderRequest.OrderItemRequest(laptop.id(), new BigDecimal("2"), null))), SEED_IP);

        seedWave2ModulesIfEmpty(tenantId, ownerId);

        log.info("Demo seed complete! Login with slug='{}', email='owner@acme.local', password='{}'.", DEMO_SLUG, DEMO_PASSWORD);
    }

    private void seedWave2ModulesIfEmpty(UUID tenantId, UUID ownerId) {
        // Seed Accounting CoA + sample balanced journals if empty
        if (accountingService.listAccounts(tenantId).isEmpty()) {
            List<AccountResponse> coa = accountingService.seedDefaultAccounts(tenantId, ownerId, SEED_IP);
            UUID cashId = findAccountId(coa, "1000");
            UUID arId = findAccountId(coa, "1200");
            UUID equityId = findAccountId(coa, "3000");
            UUID revId = findAccountId(coa, "4000");
            UUID opexId = findAccountId(coa, "5100");
            if (cashId != null && equityId != null) {
                accountingService.createAndPostJournalEntry(tenantId, ownerId, new CreateJournalRequest(
                    LocalDate.now().minusDays(20), "Initial owner capital injection", "OPENING", "CAP-01",
                    List.of(
                        new JournalLineRequest(cashId, new BigDecimal("50000.00"), BigDecimal.ZERO, "Opening cash"),
                        new JournalLineRequest(equityId, BigDecimal.ZERO, new BigDecimal("50000.00"), "Owner equity")
                    )
                ), SEED_IP);
            }
            if (arId != null && revId != null) {
                accountingService.createAndPostJournalEntry(tenantId, ownerId, new CreateJournalRequest(
                    LocalDate.now().minusDays(7), "Enterprise hardware supply contract", "INVOICE", "INV-SEED-1",
                    List.of(
                        new JournalLineRequest(arId, new BigDecimal("18400.00"), BigDecimal.ZERO, "Accounts receivable"),
                        new JournalLineRequest(revId, BigDecimal.ZERO, new BigDecimal("18400.00"), "Hardware sales")
                    )
                ), SEED_IP);
            }
            if (opexId != null && cashId != null) {
                accountingService.createAndPostJournalEntry(tenantId, ownerId, new CreateJournalRequest(
                    LocalDate.now().minusDays(3), "Monthly warehouse lease & utilities", "EXPENSE", "EXP-01",
                    List.of(
                        new JournalLineRequest(opexId, new BigDecimal("4200.00"), BigDecimal.ZERO, "Lease payment"),
                        new JournalLineRequest(cashId, BigDecimal.ZERO, new BigDecimal("4200.00"), "Bank outflow")
                    )
                ), SEED_IP);
            }
        }

        // Seed CRM pipeline leads if empty
        if (crmService.getPipeline(tenantId).totalLeads() == 0) {
            var l1 = crmService.createLead(tenantId, ownerId, new CrmService.CreateLeadRequest(
                "Regional Laptop Fleet Upgrade", "Vikram Desai", "Horizon Corp", "vikram@horizon.example", null,
                new BigDecimal("24500.00"), "Referral", "Q1 rollout across 3 offices"), SEED_IP);
            crmService.updateStage(tenantId, ownerId, l1.id(), CrmLead.Stage.PROPOSAL, SEED_IP);

            var l2 = crmService.createLead(tenantId, ownerId, new CrmService.CreateLeadRequest(
                "Warehouse Ergonomic Seating", "Meera Kulkarni", "Studio North", "meera@studionorth.example", null,
                new BigDecimal("9800.00"), "Website", "80 mesh chairs"), SEED_IP);
            crmService.updateStage(tenantId, ownerId, l2.id(), CrmLead.Stage.QUALIFIED, SEED_IP);

            var l3 = crmService.createLead(tenantId, ownerId, new CrmService.CreateLeadRequest(
                "Annual Packaging Supply Contract", "Kabir Malhotra", "FastShip India", "kabir@fastship.example", null,
                new BigDecimal("15200.00"), "Outbound", "Closed multi-quarter deal"), SEED_IP);
            crmService.updateStage(tenantId, ownerId, l3.id(), CrmLead.Stage.WON, SEED_IP);

            crmService.createLead(tenantId, ownerId, new CrmService.CreateLeadRequest(
                "4K Monitor Bulk Inquiry", "Neha Joshi", "PixelWorks", "neha@pixelworks.example", null,
                new BigDecimal("6400.00"), "Inbound", "Awaiting specs confirmation"), SEED_IP);
        }

        // Seed HR employees & leave requests if empty
        if (hrService.listEmployees(tenantId).isEmpty()) {
            var e1 = hrService.createEmployee(tenantId, ownerId, new HrService.CreateEmployeeRequest(
                "EMP-001", "Aarav Mehta", "owner@acme.local", "Executive", "Managing Director", LocalDate.now().minusYears(2)), SEED_IP);
            var e2 = hrService.createEmployee(tenantId, ownerId, new HrService.CreateEmployeeRequest(
                "EMP-002", "Priya Nair", "admin@acme.local", "Operations", "Head of Operations", LocalDate.now().minusMonths(18)), SEED_IP);
            var e3 = hrService.createEmployee(tenantId, ownerId, new HrService.CreateEmployeeRequest(
                "EMP-003", "Rohan Verma", "manager@acme.local", "Supply Chain", "Warehouse Manager", LocalDate.now().minusMonths(10)), SEED_IP);
            hrService.createEmployee(tenantId, ownerId, new HrService.CreateEmployeeRequest(
                "EMP-004", "Sneha Patel", "employee@acme.local", "Sales", "Account Executive", LocalDate.now().minusMonths(5)), SEED_IP);

            var lv1 = hrService.createLeave(tenantId, ownerId, new HrService.CreateLeaveRequest(
                e3.id(), HrLeaveRequest.LeaveType.ANNUAL, LocalDate.now().plusDays(7), LocalDate.now().plusDays(10), "Family trip"), SEED_IP);
            hrService.reviewLeave(tenantId, ownerId, lv1.id(), true, SEED_IP);

            hrService.createLeave(tenantId, ownerId, new HrService.CreateLeaveRequest(
                e2.id(), HrLeaveRequest.LeaveType.CASUAL, LocalDate.now().plusDays(14), LocalDate.now().plusDays(15), "Personal errand"), SEED_IP);
        }
    }

    private static UUID findAccountId(List<AccountResponse> coa, String code) {
        return coa.stream()
            .filter(a -> code.equals(a.code()))
            .map(AccountResponse::id)
            .findFirst()
            .orElse(null);
    }

    private void inbound(UUID tenantId, UUID actorId, UUID warehouseId, UUID productId, String qty, String refId, String notes) {
        stockService.recordMovement(
            tenantId,
            actorId,
            new StockMovementRequest(
                warehouseId, productId, StockMovement.MovementType.INBOUND,
                new BigDecimal(qty), "PURCHASE_ORDER", refId, notes
            ),
            SEED_IP
        );
    }
}
