package com.RedStack.Bazaar.models;

import com.RedStack.Bazaar.enums.VendorStatus;
import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "vendor_profiles")
public class VendorProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String shopName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VendorStatus status;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, unique = true)
    private AppUser owner;

    protected VendorProfile() {
    }

    public VendorProfile(String shopName, AppUser owner) {
        this.shopName = shopName;
        this.owner = owner;
        this.status = VendorStatus.PENDING;
    }

    public UUID getId() {
        return id;
    }

    public String getShopName() {
        return shopName;
    }

    public VendorStatus getStatus() {
        return status;
    }

    public AppUser getOwner() {
        return owner;
    }

    public void setStatus(VendorStatus status) {
        this.status = status;
    }
}
