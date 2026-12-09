
package com.RedStack.Bazaar.services;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ScanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void decodeShouldWorkWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/scanner/decode")
                        .param("input", "abbcc"))
                .andExpect(status().isOk())
                .andExpect(content().json("[2,6]"));
    }

    @Test
    void decodeShouldReturnBadRequestForCapitalLetters() throws Exception {
        mockMvc.perform(get("/api/scanner/decode")
                        .param("input", "aA"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void decodeShouldReturnEmptyArrayForEmptyInput() throws Exception {
        mockMvc.perform(get("/api/scanner/decode")
                        .param("input", ""))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }
}
