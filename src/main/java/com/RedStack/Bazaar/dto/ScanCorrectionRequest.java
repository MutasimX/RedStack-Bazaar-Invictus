package com.RedStack.Bazaar.dto;

import jakarta.validation.constraints.NotBlank;

public record ScanCorrectionRequest(

        @NotBlank(message = "Sequence cannot be empty")
        String sequence

) {
}