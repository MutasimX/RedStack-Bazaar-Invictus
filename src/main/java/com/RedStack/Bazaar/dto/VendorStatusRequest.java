package com.RedStack.Bazaar.dto;

import com.RedStack.Bazaar.enums.VendorStatus;
import jakarta.validation.constraints.NotNull;

public record VendorStatusRequest(@NotNull VendorStatus status) {
}
