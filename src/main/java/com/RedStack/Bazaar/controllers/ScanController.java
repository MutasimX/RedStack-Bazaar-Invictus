package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.services.ScanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController

@RequestMapping("/api/scanner")
public class ScanController {


@Autowired
ScanService scanService;


    @GetMapping("/decode")
    public ResponseEntity<?>decodeScan(@RequestParam String input){

        List<Integer> getScanDecodedValue=scanService.decode(input);
        return ResponseEntity.ok(getScanDecodedValue);


    }


}
