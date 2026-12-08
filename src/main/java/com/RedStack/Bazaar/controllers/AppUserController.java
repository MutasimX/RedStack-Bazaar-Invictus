package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.dto.AppUserResponse;
import com.RedStack.Bazaar.dto.RegistrationRequest;
import com.RedStack.Bazaar.dto.RoleUpdateRequest;
import com.RedStack.Bazaar.services.AppUserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.UUID;

@RestController
public class AppUserController {

    private final AppUserService users;

    public AppUserController(AppUserService users) {
        this.users = users;
    }

    @PostMapping("/api/auth/register")
    public ResponseEntity<AppUserResponse> register(@Valid @RequestBody RegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(users.register(request));
    }

    @GetMapping("/api/me")
    public ResponseEntity<AppUserResponse> getCurrentUser(Principal principal) {
        return ResponseEntity.ok(users.getCurrentUser(principal.getName()));
    }

    @PatchMapping("/api/admin/users/{userId}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AppUserResponse> updateRole(
            @PathVariable UUID userId, @Valid @RequestBody RoleUpdateRequest request) {
        return ResponseEntity.ok(users.updateRole(userId, request.role()));
    }
}
