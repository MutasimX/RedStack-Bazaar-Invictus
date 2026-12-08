package com.RedStack.Bazaar.dto;

import java.util.List;
import java.util.UUID;

public class ScanResponse {

    private UUID scanId;
    private List<Integer> boxes;
    private int unitsAdded;
    private int stockNow;
    private String scannedBy;
}
