package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.VendorProfileResponse;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.enums.VendorStatus;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.VendorProfile;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.repositories.VendorProfileRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class VendorProfileService {

    private final AppUserRepository users;
    private final VendorProfileRepository vendors;

    public VendorProfileService(AppUserRepository users, VendorProfileRepository vendors) {
        this.users = users;
        this.vendors = vendors;
    }

    @Transactional
    public VendorProfileResponse createShop(String email, String shopName) {
        AppUser owner = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found"));
        return createPendingShop(owner, shopName);
    }

    @Transactional
    public VendorProfileResponse createPendingShop(AppUser owner, String shopName) {
        if (owner.getRole() != Roles.VENDOR || !owner.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only active vendors can create a shop");
        }
        if (vendors.findByOwner_Id(owner.getId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This vendor already has a shop");
        }

        try {
            return toResponse(vendors.saveAndFlush(new VendorProfile(shopName.strip(), owner)));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This vendor already has a shop", exception);
        }
    }

    @Transactional(readOnly = true)
    public VendorProfileResponse getMyShop(String email) {
        AppUser owner = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found"));
        return vendors.findByOwner_Id(owner.getId())
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This vendor has no shop yet"));
    }

    // Every shop (pending ones too), so the admin can pick one to approve or block
    @Transactional(readOnly = true)
    public List<VendorProfileResponse> listShops() {
        return vendors.findAll(Sort.by("shopName")).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public VendorProfileResponse updateStatus(UUID vendorId, VendorStatus status) {
        if (status != VendorStatus.APPROVED && status != VendorStatus.BLOCKED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be APPROVED or BLOCKED");
        }

        VendorProfile vendor = vendors.findById(vendorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor shop not found"));
        vendor.setStatus(status);
        return toResponse(vendor);
    }

    @Transactional(readOnly = true)
    public VendorProfile requireApprovedVendor(UUID ownerId) {
        return vendors.findByOwner_IdAndStatus(ownerId, VendorStatus.APPROVED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "An approved vendor shop is required"));
    }

    private VendorProfileResponse toResponse(VendorProfile vendor) {
        return new VendorProfileResponse(vendor.getId(), vendor.getShopName(),
                vendor.getStatus(), vendor.getOwner().getId());
    }
}
