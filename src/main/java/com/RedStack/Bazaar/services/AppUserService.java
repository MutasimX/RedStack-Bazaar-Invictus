package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.AppUserResponse;
import com.RedStack.Bazaar.dto.RegistrationRequest;
import com.RedStack.Bazaar.enums.AuthProvider;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
public class AppUserService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final VendorProfileService vendors;

    public AppUserService(AppUserRepository users, PasswordEncoder encoder, VendorProfileService vendors) {
        this.users = users;
        this.encoder = encoder;
        this.vendors = vendors;
    }

    @Transactional
    public AppUserResponse register(RegistrationRequest request) {
        Roles role = request.role();
        if (role != Roles.CUSTOMER && role != Roles.VENDOR) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration is only for customers and vendors");
        }
        if (role == Roles.VENDOR && (request.shopName() == null || request.shopName().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Shop name is required for vendors");
        }
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at most 72 bytes");
        }
        if (users.findByEmailIgnoreCase(request.email()).isPresent()) {
            throw duplicateEmail();
        }

        AppUser user = new AppUser(request.fullName().strip(), request.email(),
                encoder.encode(request.password()), role, AuthProvider.LOCAL, true);
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw duplicateEmail();
        }
        if (role == Roles.VENDOR) {
            vendors.createPendingShop(user, request.shopName());
        }
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public AppUserResponse getCurrentUser(String email) {
        AppUser user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        return toResponse(user);
    }

    @Transactional
    public AppUserResponse updateRole(UUID userId, Roles role) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        user.setRole(role);
        return toResponse(user);
    }

    private ResponseStatusException duplicateEmail() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
    }

    private AppUserResponse toResponse(AppUser user) {
        return new AppUserResponse(user.getId(), user.getFullName(), user.getEmail(),
                user.getRole(), user.getProvider(), user.isEnabled(), user.getCreatedAt());
    }
}
