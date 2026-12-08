package com.RedStack.Bazaar.repositories;

import com.RedStack.Bazaar.enums.VendorStatus;
import com.RedStack.Bazaar.models.VendorProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VendorProfileRepository extends JpaRepository<VendorProfile, UUID> {
    Optional<VendorProfile> findByOwner_Id(UUID ownerId);

    Optional<VendorProfile> findByOwner_IdAndStatus(UUID ownerId, VendorStatus status);
}
