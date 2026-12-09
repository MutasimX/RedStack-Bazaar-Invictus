
package com.RedStack.Bazaar.dto;

import java.util.List;
import java.util.UUID;

public class ScanResponse {

    private UUID scanId;
    private List<Integer> boxes;
    private int unitsAdded;
    private int stockNow;
    private String scannedBy;

    public ScanResponse(UUID scanId, List<Integer> boxes,
                        int unitsAdded, int stockNow, String scannedBy) {
        this.scanId = scanId;
        this.boxes = boxes;
        this.unitsAdded = unitsAdded;
        this.stockNow = stockNow;
        this.scannedBy = scannedBy;
    }





    public UUID getScanId() {
        return scanId;
    }

    public List<Integer> getBoxes() {
        return boxes;
    }

    public int getUnitsAdded() {
        return unitsAdded;
    }

    public int getStockNow() {
        return stockNow;
    }

    public String getScannedBy() {
        return scannedBy;
    }
}
