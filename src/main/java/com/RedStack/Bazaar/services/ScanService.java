
package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.ScanRequest;
import com.RedStack.Bazaar.dto.ScanResponse;
import com.RedStack.Bazaar.dto.ScanHistoryResponse;
import com.RedStack.Bazaar.dto.ScanCorrectionRequest;

import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.models.ScanRecord;

import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.repositories.ProductRepository;
import com.RedStack.Bazaar.repositories.ScanRecordRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ScanService {

    private final ProductRepository productRepository;
    private final AppUserRepository appUserRepository;
    private final ScanRecordRepository scanRecordRepository;

    public ScanService(
            ProductRepository productRepository,
            AppUserRepository appUserRepository,
            ScanRecordRepository scanRecordRepository) {

        this.productRepository = productRepository;
        this.appUserRepository = appUserRepository;
        this.scanRecordRepository = scanRecordRepository;
    }

    // Convert a character into its number
    private int getValue(char letter) {

        if (letter == '_') {
            return 0;
        }

        return letter - 'a' + 1;
    }

    // Decode the barcode
    public List<Integer> decode(String input) {

        List<Integer> boxes = new ArrayList<>();

        int position = 0;

        while (position < input.length()) {

            int numberOfReadings = 0;

            while (position < input.length()) {
                char letter = input.charAt(position);
                numberOfReadings += getValue(letter);
                position++;

                if (letter != 'z') {
                    break;
                }
            }

            int total = 0;

            for (int i = 0; i < numberOfReadings; i++) {

                int reading = 0;

                while (position < input.length()) {
                    char letter = input.charAt(position);
                    reading += getValue(letter);
                    position++;

                    if (letter != 'z') {
                        break;
                    }
                }

                total += reading;
            }

            boxes.add(total);
        }

        return boxes;
    }

    // Calculate the total units from the decoded boxes
    private int calculateUnits(List<Integer> boxes) {

        int total = 0;

        for (int box : boxes) {
            total += box;
        }

        return total;
    }

    // Validate barcode characters
    private void validateSequence(String sequence) {

        if (sequence == null || sequence.isBlank()
                || !sequence.matches("[a-z_]+")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid barcode sequence"
            );
        }
    }

    // Receive a delivery and update inventory
    @Transactional
    public ScanResponse receiveDelivery(
            ScanRequest request,
            String operatorEmail,
            String sourceIp) {

        UUID productId = request.getProductId();
        String sequence = request.getSequence();

        validateSequence(sequence);

        Product product = productRepository
                .findByIdWithOptimisticLock(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        AppUser operator = appUserRepository
                .findByEmailIgnoreCase(operatorEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Authenticated operator not found"
                ));

        List<Integer> boxes = decode(sequence);

        int unitsAdded = calculateUnits(boxes);

        product.increaseStock(unitsAdded);

        ScanRecord scanRecord = new ScanRecord();

        scanRecord.setTimestamp(LocalDateTime.now());
        scanRecord.setSourceIp(sourceIp);
        scanRecord.setInput(sequence);
        scanRecord.setOutput(boxes.toString());
        scanRecord.setProduct(product);
        scanRecord.setScannedBy(operator);

        ScanRecord savedScan = scanRecordRepository.save(scanRecord);

        return new ScanResponse(
                savedScan.getId(),
                boxes,
                unitsAdded,
                product.getStock(),
                operator.getEmail()
        );
    }

    // Get all scan history
    @Transactional(readOnly = true)
    public List<ScanHistoryResponse> getAllScans() {

        return scanRecordRepository.findAll()
                .stream()
                .map(this::convertToHistoryResponse)
                .toList();
    }

    // Get one scan by ID
    @Transactional(readOnly = true)
    public ScanHistoryResponse getScanById(UUID id) {

        ScanRecord scan = scanRecordRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Scan record not found"
                ));

        return convertToHistoryResponse(scan);
    }

    // Convert ScanRecord into ScanHistoryResponse
    private ScanHistoryResponse convertToHistoryResponse(ScanRecord scan) {

        return new ScanHistoryResponse(
                scan.getId(),
                scan.getTimestamp(),
                scan.getSourceIp(),
                scan.getInput(),
                scan.getOutput(),
                scan.getProduct().getId(),
                scan.getProduct().getName(),
                scan.getScannedBy().getId(),
                scan.getScannedBy().getEmail()
        );
    }

    // Correct a scan and adjust stock by the difference
    @Transactional
    public ScanHistoryResponse correctScan(
            UUID id,
            ScanCorrectionRequest request) {

        ScanRecord scan = scanRecordRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Scan record not found"
                ));

        String correctedSequence = request.sequence();

        validateSequence(correctedSequence);

        List<Integer> oldBoxes = decode(scan.getInput());
        List<Integer> correctedBoxes = decode(correctedSequence);

        int oldUnits = calculateUnits(oldBoxes);
        int correctedUnits = calculateUnits(correctedBoxes);

        int difference = correctedUnits - oldUnits;

        Product product = scan.getProduct();

        if (difference > 0) {
            product.increaseStock(difference);
        } else if (difference < 0) {
            product.reduceStock(-difference);
        }

        scan.setInput(correctedSequence);
        scan.setOutput(correctedBoxes.toString());

        ScanRecord updatedScan = scanRecordRepository.save(scan);

        return convertToHistoryResponse(updatedScan);
    }

    // Delete all scan history records
    @Transactional
    public void deleteAllScans() {

        // This deletes history records only.
        // It does not reverse previous inventory changes.
        scanRecordRepository.deleteAll();
    }
}
