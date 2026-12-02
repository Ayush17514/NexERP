
package com.nexerp.platform.access.entity;

import com.nexerp.platform.access.entity.id.UserRoleId;
import com.nexerp.platform.user.entity.User;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "user_roles")
public class UserRole {

    @EmbeddedId
    private UserRoleId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumns({
        @JoinColumn(
            name = "tenant_id",
            referencedColumnName = "tenant_id",
            insertable = false,
            updatable = false
        ),
        @JoinColumn(
            name = "user_id",
            referencedColumnName = "id",
            insertable = false,
            updatable = false
        )
    })
    private User user;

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

    @CreationTimestamp
    @Column(name = "assigned_at", nullable = false, updatable = false)
    private OffsetDateTime assignedAt;

    protected UserRole() {
    }

    public UserRole(User user, Role role) {
        if (!user.getTenant().getId().equals(role.getTenant().getId())) {
            throw new IllegalArgumentException(
                "User and role must belong to the same tenant"
            );
        }

        this.id = new UserRoleId(
            user.getTenant().getId(),
            user.getId(),
            role.getId()
        );

        this.user = user;
        this.role = role;
    }

    public UserRoleId getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Role getRole() {
        return role;
    }

    public OffsetDateTime getAssignedAt() {
        return assignedAt;
    }
}
