
package com.nexerp.platform.access.entity;

import com.nexerp.platform.access.entity.id.RolePermissionId;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "role_permissions")
public class RolePermission {

    @EmbeddedId
    private RolePermissionId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumns({
        @JoinColumn(
            name = "tenant_id",
            referencedColumnName = "tenant_id",
            insertable = false,
            updatable = false
        ),
        @JoinColumn(
            name = "role_id",
            referencedColumnName = "id",
            insertable = false,
            updatable = false
        )
    })
    private Role role;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "permission_id",
        referencedColumnName = "id",
        insertable = false,
        updatable = false
    )
    private Permission permission;

    @CreationTimestamp
    @Column(name = "assigned_at", nullable = false, updatable = false)
    private OffsetDateTime assignedAt;

    protected RolePermission() {
    }

    public RolePermission(Role role, Permission permission) {
        this.id = new RolePermissionId(
            role.getTenant().getId(),
            role.getId(),
            permission.getId()
        );

        this.role = role;
        this.permission = permission;
    }

    public RolePermissionId getId() {
        return id;
    }

    public Role getRole() {
        return role;
    }

    public Permission getPermission() {
        return permission;
    }

    public OffsetDateTime getAssignedAt() {
        return assignedAt;
    }
}
