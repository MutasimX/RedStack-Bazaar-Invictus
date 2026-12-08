package com.RedStack.Bazaar.dto;

import com.RedStack.Bazaar.enums.Roles;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegistrationRequest(
        @NotBlank @Size(max = 255) String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank String password,
        @NotNull Roles role,
        @Size(max = 100) String shopName) {
}
