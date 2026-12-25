package com.nexerp.platform.access.service;

import java.util.List;

public enum DefaultRoleType {
    OWNER(
        "OWNER",
        "Organization owner with full access to all modules and administration",
        List.of("*")
    ),
    ADMIN(
        "ADMIN",
        "Administrator with access to user, role, audit, and ERP operations",
        List.of(
            "users.view", "users.create", "users.update", "users.delete",
            "roles.view", "roles.create", "roles.update", "roles.delete", "roles.assign",
            "audit.view",
            "inventory.view", "inventory.create", "inventory.update", "inventory.delete",
            "warehouses.view", "warehouses.create", "warehouses.update", "warehouses.delete",
            "sales.view", "sales.create", "sales.update", "sales.cancel", "sales.approve",
            "invoices.view", "invoices.create", "invoices.void",
            "procurement.view", "procurement.create", "procurement.update",
            "procurement.approve", "procurement.receive", "procurement.cancel",
            "accounting.view", "accounting.create", "accounting.post",
            "crm.view", "crm.manage",
            "hr.view", "hr.manage",
            "automation.view", "automation.manage"
        )
    ),
    MANAGER(
        "MANAGER",
        "Department manager overseeing inventory, sales, and invoices",
        List.of(
            "users.view",
            "roles.view",
            "inventory.view", "inventory.create", "inventory.update", "inventory.delete",
            "warehouses.view",
            "sales.view", "sales.create", "sales.update", "sales.cancel", "sales.approve",
            "invoices.view", "invoices.create"
        )
    ),
    EMPLOYEE(
        "EMPLOYEE",
        "Standard employee with day-to-day operational access",
        List.of(
            "inventory.view",
            "warehouses.view",
            "sales.view", "sales.create",
            "invoices.view"
        )
    );

    private final String roleName;
    private final String description;
    private final List<String> permissionCodes;

    DefaultRoleType(String roleName, String description, List<String> permissionCodes) {
        this.roleName = roleName;
        this.description = description;
        this.permissionCodes = permissionCodes;
    }

    public String getRoleName() {
        return roleName;
    }

    public String getDescription() {
        return description;
    }

    public List<String> getPermissionCodes() {
        return permissionCodes;
    }

    public boolean grantsAllPermissions() {
        return permissionCodes.size() == 1 && "*".equals(permissionCodes.get(0));
    }
}
