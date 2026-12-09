package com.RedStack.Bazaar.config;

import com.RedStack.Bazaar.scanner.BarcodeSequenceDecoder;
import com.RedStack.Bazaar.scanner.SequenceDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SequenceDecoderConfig {

    @Bean
    public SequenceDecoder sequenceDecoder() {
        return new BarcodeSequenceDecoder();
    }
}