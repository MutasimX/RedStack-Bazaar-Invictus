
package com.RedStack.Bazaar.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record ScanHistoryResponse(
        UUID id,
        LocalDateTime timestamp,
        String sourceIp,
        String input,
        String output,
        UUID productId,
        String productName,
        UUID scannedById,
        String scannedBy
) {
}
