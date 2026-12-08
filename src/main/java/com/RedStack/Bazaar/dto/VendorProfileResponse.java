package com.RedStack.Bazaar.dto;

import com.RedStack.Bazaar.enums.VendorStatus;

import java.util.UUID;

public record VendorProfileResponse(UUID id, String shopName, VendorStatus status, UUID ownerId) {
}
