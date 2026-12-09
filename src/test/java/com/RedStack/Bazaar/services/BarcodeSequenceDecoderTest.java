
package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.scanner.BarcodeSequenceDecoder;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BarcodeSequenceDecoderTest {

    private final BarcodeSequenceDecoder decoder =
            new BarcodeSequenceDecoder();

    @Test
    void testAa() {
        assertEquals(List.of(1), decoder.decode("aa"));
    }

    @Test
    void testAbbcc() {
        assertEquals(List.of(2, 6), decoder.decode("abbcc"));
    }

    @Test
    void testDzSequence() {
        assertEquals(List.of(28, 53, 1),
                decoder.decode("dz_a_aazzaaa"));
    }

    @Test
    void testUnderscore() {
        assertEquals(List.of(0), decoder.decode("a_"));
    }

    @Test
    void testAbcdSequence() {
        assertEquals(List.of(2, 7, 7),
                decoder.decode("abcdabcdab"));
    }

    @Test
    void testAbcdSequenceWithUnderscore() {
        assertEquals(List.of(2, 7, 7, 0),
                decoder.decode("abcdabcdab_"));
    }

    @Test
    void testLongZSequence() {
        assertEquals(List.of(34),
                decoder.decode("zdaaaaaaaabaaaaaaaabaaaaaaaabbaa"));
    }

    @Test
    void testRepeatedZSequence() {
        assertEquals(List.of(40, 1),
                decoder.decode("za_a_a_a_a_a_a_a_a_a_a_a_a_azaaa"));
    }

    @Test
    void testEmptyInput() {
        assertEquals(List.of(), decoder.decode(""));
    }

    @Test
    void testIncompleteBox() {
        assertEquals(List.of(2), decoder.decode("cb"));
    }

    @Test
    void testCapitalLetterRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> decoder.decode("aA"));
    }

    @Test
    void testDigitRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> decoder.decode("a1"));
    }

    @Test
    void testSymbolRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> decoder.decode("a!"));
    }
}
