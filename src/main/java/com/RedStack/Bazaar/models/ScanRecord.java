
package com.RedStack.Bazaar.models;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
public class ScanRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private LocalDateTime timestamp;

    private String sourceIp;

    @Column(columnDefinition = "TEXT")
    private String input;

    // Stores decoded box totals as a comma-separated list.
    // Example: [12, 5, 30]
    @Column(columnDefinition = "TEXT")
    private String output;

    @ManyToOne(fetch = FetchType.LAZY)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    private AppUser scannedBy;




}
