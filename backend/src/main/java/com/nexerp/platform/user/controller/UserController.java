package com.nexerp.platform.user.controller;

import com.nexerp.platform.security.AuthenticatedUser;
import com.nexerp.platform.user.dto.AssignUserRolesRequest;
import com.nexerp.platform.user.dto.CreateUserRequest;
import com.nexerp.platform.user.dto.UpdateUserRequest;
import com.nexerp.platform.user.dto.UserResponse;
import com.nexerp.platform.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_users.view')")
    public List<UserResponse> listUsers(
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return userService.listUsers(currentUser.tenantId());
    }

    @GetMapping("/{userId}")
    @PreAuthorize("hasAuthority('PERM_users.view')")
    public UserResponse getUser(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID userId
    ) {
        return userService.getUser(currentUser.tenantId(), userId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_users.create')")
    public ResponseEntity<UserResponse> createUser(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody CreateUserRequest request,
        HttpServletRequest httpRequest
    ) {
        UserResponse created = userService.createUser(
            currentUser.tenantId(),
            currentUser.userId(),
            request,
            httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{userId}")
    @PreAuthorize("hasAuthority('PERM_users.update')")
    public UserResponse updateUser(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID userId,
        @Valid @RequestBody UpdateUserRequest request,
        HttpServletRequest httpRequest
    ) {
        return userService.updateUser(
            currentUser.tenantId(),
            currentUser.userId(),
            userId,
            request,
            httpRequest.getRemoteAddr()
        );
    }

    @DeleteMapping("/{userId}")
    @PreAuthorize("hasAuthority('PERM_users.delete')")
    public UserResponse deactivateUser(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID userId,
        HttpServletRequest httpRequest
    ) {
        return userService.deactivateUser(
            currentUser.tenantId(),
            currentUser.userId(),
            userId,
            httpRequest.getRemoteAddr()
        );
    }

    @PutMapping("/{userId}/roles")
    @PreAuthorize("hasAuthority('PERM_roles.assign')")
    public UserResponse assignRoles(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID userId,
        @Valid @RequestBody AssignUserRolesRequest request,
        HttpServletRequest httpRequest
    ) {
        return userService.assignRoles(
            currentUser.tenantId(),
            currentUser.userId(),
            userId,
            request,
            httpRequest.getRemoteAddr()
        );
    }
}
