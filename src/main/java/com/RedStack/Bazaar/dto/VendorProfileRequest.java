package com.RedStack.Bazaar.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VendorProfileRequest(@NotBlank @Size(max = 100) String shopName) {
}
