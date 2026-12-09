package com.RedStack.Bazaar.scanner;

import java.util.List;
import java.util.ArrayList;

public class BarcodeSequenceDecoder implements SequenceDecoder {

    @Override
    public List<Integer> decode(String input) {

        if (input == null) {
            throw new IllegalArgumentException("Input cannot be null");
        }

        if (!input.matches("[a-z_]*")) {
            throw new IllegalArgumentException(
                    "Input can only contain lowercase letters and underscores"
            );
        }

        List<Integer> boxes = new ArrayList<>();

        int[] position = {0};

        while (position[0] < input.length()) {

            int numberOfReadings = readNumber(input, position);

            int total = 0;

            for (int i = 0; i < numberOfReadings; i++) {

                if (position[0] >= input.length()) {
                    break;
                }

                total += readNumber(input, position);
            }

            boxes.add(total);
        }

        return boxes;
    }

    private int getValue(char character) {

        if (character == '_') {
            return 0;
        }

        return character - 'a' + 1;
    }


    private int readNumber(String input, int[] position) {

        int number = 0;

        while (position[0] < input.length()) {

            char character = input.charAt(position[0]);

            number += getValue(character);

            position[0]++;

            if (character != 'z') {
                break;
            }
        }

        return number;
    }
}