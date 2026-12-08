package com.RedStack.Bazaar.dto;

import com.RedStack.Bazaar.enums.AuthProvider;
import com.RedStack.Bazaar.enums.Roles;

import java.time.LocalDateTime;
import java.util.UUID;

public record AppUserResponse(UUID id, String fullName, String email, Roles role,
                              AuthProvider provider, boolean enabled, LocalDateTime createdAt) {
}
