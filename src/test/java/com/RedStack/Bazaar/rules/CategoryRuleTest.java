package com.RedStack.Bazaar.rules;

import com.RedStack.Bazaar.models.Product;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class CategoryRuleTest {

    /** A rule violation must surface as HTTP 400. */
    private static void assertRejected(Executable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action);
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    private Product product() {
        Product p = new Product();
        p.setPrice(new BigDecimal("10"));
        return p;
    }

    @ParameterizedTest
    @ValueSource(strings = {"XS", "S", "M", "L", "XL", "XXL", "xl"})
    void clothesAcceptsValidSizes(String size) {
        Product p = product(); p.setSize(size);
        assertDoesNotThrow(() -> new ClothesRule().validate(p));
    }

    @ParameterizedTest
    @ValueSource(strings = {"XXXL", "", "  ", "42"})
    void clothesRejectsBadSizes(String size) {
        Product p = product(); p.setSize(size);
        assertRejected(() -> new ClothesRule().validate(p));
    }

    @Test void clothesRejectsNullSize() {
        assertRejected(() -> new ClothesRule().validate(product()));
    }

    @Test void electronicsBoundary() {
        Product p = product();
        p.setWarrantyMonths(1);
        assertDoesNotThrow(() -> new ElectronicsRule().validate(p));
        p.setWarrantyMonths(0);
        assertRejected(() -> new ElectronicsRule().validate(p));
        p.setWarrantyMonths(null);
        assertRejected(() -> new ElectronicsRule().validate(p));
    }

    @Test void furnitureMaterial() {
        Product p = product();
        p.setMaterial("Oak");
        assertDoesNotThrow(() -> new FurnitureRule().validate(p));
        p.setMaterial("   ");
        assertRejected(() -> new FurnitureRule().validate(p));
        p.setMaterial(null);
        assertRejected(() -> new FurnitureRule().validate(p));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 18})
    void toysAcceptsAgeBoundaries(int age) {
        Product p = product(); p.setMinAge(age);
        assertDoesNotThrow(() -> new ToysRule().validate(p));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 19})
    void toysRejectsOutOfRange(int age) {
        Product p = product(); p.setMinAge(age);
        assertRejected(() -> new ToysRule().validate(p));
    }

    @Test void priceMustBePositive() {
        Product p = product(); p.setMinAge(5); p.setPrice(BigDecimal.ZERO);
        assertRejected(() -> new ToysRule().validate(p));
    }

    @Test void fees() {
        BigDecimal line = new BigDecimal("100");
        assertEquals(0, new BigDecimal("2.00").compareTo(new ElectronicsRule().extraFee(line)));
        assertEquals(0, new BigDecimal("5").compareTo(new FurnitureRule().extraFee(line)));
        assertEquals(0, BigDecimal.ZERO.compareTo(new ClothesRule().extraFee(line)));
        assertEquals(0, BigDecimal.ZERO.compareTo(new ToysRule().extraFee(line)));
    }
}
