
package com.RedStack.Bazaar.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public class ScanRequest {

    @NotNull
    private UUID productId;

    @NotBlank
    private String sequence;

    public ScanRequest() {
    }

    public ScanRequest(UUID productId, String sequence) {
        this.productId = productId;
        this.sequence = sequence;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public String getSequence() {
        return sequence;
    }

    public void setSequence(String sequence) {
        this.sequence = sequence;
    }
}
