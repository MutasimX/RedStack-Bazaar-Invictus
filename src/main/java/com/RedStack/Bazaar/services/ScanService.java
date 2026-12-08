package com.RedStack.Bazaar.services;

import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;

@Service
public class ScanService {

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

            // Read how many readings this box has
            int numberOfReadings = 0;

            while (position < input.length()) {
                char letter = input.charAt(position);
                numberOfReadings += getValue(letter);
                position++;

                if (letter != 'z') {
                    break;
                }
            }

            // Add the readings together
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
}