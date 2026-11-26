package com.jenga.sudoku;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

final class Puzzle {
    static final String DEFAULT = "Easy • Classic";
    static final Map<String, String> PRESETS = new LinkedHashMap<>();

    static {
        PRESETS.put(DEFAULT, "530070000600195000098000060800060003400803001700020006060000280000419005000080079");
        PRESETS.put("Medium • Crossroads", "003020600900305001001806400008102900700000008006708200002609500800203009005010300");
        PRESETS.put("Hard • Grid 6", "100920000524010000000000070050008102000000000402700090060000000000030945000071006");
        PRESETS.put("Expert • AI Escargot", "100007090030020008009600500005300900010080002600004000300000010040000007007000300");
        PRESETS.put("Extreme • Inkala", "800000000003600000070090200050007000000045700000100030001000068008500010090000400");
        PRESETS.put("Custom • Blank", "0".repeat(81));
    }

    static int[] parse(String input) {
        String digits = input.replaceAll("\\s", "").replace('.', '0');
        if (!digits.matches("[0-9]{81}")) {
            throw new IllegalArgumentException("Enter 81 digits or dots. Use 0 or . for blanks.");
        }
        return digits.chars().map(ch -> ch - '0').toArray();
    }

    static int[] copyValidated(int[] cells) {
        if (cells.length != 81 || Arrays.stream(cells).anyMatch(n -> n < 0 || n > 9)) {
            throw new IllegalArgumentException("A puzzle requires 81 values between 0 and 9.");
        }
        var board = new SudokuBoard();
        for (int i = 0; i < 81; i++) board.addNumber(i % 9, i / 9, cells[i]);
        if (!board.boardCheck(SudokuBoard.CheckMode.LEGAL)) {
            throw new IllegalArgumentException("Resolve the highlighted duplicate clues first.");
        }
        return cells.clone();
    }

    static boolean allows(int[] cells, int cell, int digit) {
        int row = cell / 9;
        int col = cell % 9;
        int box = row / 3 * 27 + col / 3 * 3;
        for (int i = 0; i < 9; i++) {
            if (match(cells, cell, row * 9 + i, digit)
                    || match(cells, cell, i * 9 + col, digit)
                    || match(cells, cell, box + i / 3 * 9 + i % 3, digit)) return false;
        }
        return true;
    }

    private static boolean match(int[] cells, int cell, int peer, int digit) {
        return cell != peer && cells[peer] == digit;
    }
}
