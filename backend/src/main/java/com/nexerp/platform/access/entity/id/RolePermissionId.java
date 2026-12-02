
package com.nexerp.platform.access.entity.id;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class RolePermissionId implements Serializable {

    @Column(name = "tenant_id")
    private UUID tenantId;

    @Column(name = "role_id")
    private UUID roleId;

    @Column(name = "permission_id")
    private UUID permissionId;

    protected RolePermissionId() {
    }

    public RolePermissionId(
        UUID tenantId,
        UUID roleId,
        UUID permissionId
    ) {
        this.tenantId = tenantId;
        this.roleId = roleId;
        this.permissionId = permissionId;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getRoleId() {
        return roleId;
    }

    public UUID getPermissionId() {
        return permissionId;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) return true;
        if (!(object instanceof RolePermissionId that)) return false;

        return Objects.equals(tenantId, that.tenantId)
                && Objects.equals(roleId, that.roleId)
                && Objects.equals(permissionId, that.permissionId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(tenantId, roleId, permissionId);
    }
}
