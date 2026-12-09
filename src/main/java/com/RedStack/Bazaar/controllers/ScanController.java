
package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.dto.ScanRequest;
import com.RedStack.Bazaar.dto.ScanResponse;
import com.RedStack.Bazaar.services.ScanService;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.UUID;

@RestController

@RequestMapping("/api/scanner")
public class ScanController {

    @Autowired
    private ScanService scanService;

    @GetMapping("/decode")
    public ResponseEntity<List<Integer>> decodeSequence(@RequestParam String input) {
        try {
            return ResponseEntity.ok(scanService.decode(input));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage()
            );
        }
    }


    @PostMapping("/decode")
    public ResponseEntity<ScanResponse> decodeScan(
            @Valid @RequestBody ScanRequest request) {

        List<Integer> boxes =
                scanService.decode(request.getSequence());

        ScanResponse response = new ScanResponse(
                UUID.randomUUID(),
                boxes,
                0,
                0,
                null
        );

        return ResponseEntity.ok(response);
    }
}
