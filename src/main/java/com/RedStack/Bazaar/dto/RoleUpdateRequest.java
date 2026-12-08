package com.RedStack.Bazaar.dto;

import com.RedStack.Bazaar.enums.Roles;
import jakarta.validation.constraints.NotNull;

public record RoleUpdateRequest(@NotNull Roles role) {
}
