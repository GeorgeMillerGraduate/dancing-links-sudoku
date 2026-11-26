package com.jenga.sudoku;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SolversTest {
    private final List<SudokuSolver> solvers = List.of(new BackTracking(), new DancingLinksSolver());

    @Test
    void presetsAreUniqueAndBothSolversAgree() {
        Puzzle.PRESETS.forEach((name, text) -> {
            if (name.startsWith("Custom")) return;
            int[] puzzle = Puzzle.parse(text);
            assertEquals(1, countSolutions(puzzle.clone(), 2), name);
            int[] baseline = null;
            for (SudokuSolver solver : solvers) {
                int[] solution = checkedSolution(solver, puzzle);
                if (baseline != null) assertArrayEquals(baseline, solution, name);
                baseline = solution;
            }
        });
    }

    @Test
    void emptyMultipleAndCompletedInputs() {
        int[] blank = new int[81];
        int[] complete = checkedSolution(new BackTracking(), blank);
        int[] ambiguous = complete.clone();
        for (int i = 0; i < 81; i++) {
            if (ambiguous[i] <= 2) ambiguous[i] = 0;
        }
        assertEquals(2, countSolutions(ambiguous.clone(), 2));
        for (SudokuSolver solver : solvers) {
            checkedSolution(solver, blank);
            checkedSolution(solver, ambiguous);
            var result = solver.solve(complete, null);
            assertTrue(result.solved());
            assertArrayEquals(complete, result.board());
            assertEquals(0, result.stats().placed());
        }
    }

    @Test
    void contradictoryAndUnsolvableInputs() {
        int[] contradictory = Puzzle.parse("55" + "0".repeat(79));
        int[] unsolvable = Puzzle.parse(
                "531070000600195000098000060800060003400803001700020006060000280000419005000080079");
        assertEquals(0, countSolutions(unsolvable.clone(), 2));
        for (SudokuSolver solver : solvers) {
            assertThrows(IllegalArgumentException.class, () -> solver.solve(contradictory, null));
            var result = solver.solve(unsolvable, null);
            assertFalse(result.solved());
            assertArrayEquals(unsolvable, result.board());
        }
    }

    @Test
    void placementAndRemovalEventsReconstructTheSolution() {
        int[] puzzle = Puzzle.parse(Puzzle.PRESETS.get(Puzzle.DEFAULT));
        for (SudokuSolver solver : solvers) {
            int[] replay = puzzle.clone();
            var result = solver.solve(puzzle, event -> {
                switch (event.action()) {
                    case PLACE -> {
                        assertEquals(0, replay[event.cell()]);
                        assertTrue(Puzzle.allows(replay, event.cell(), event.digit()));
                        replay[event.cell()] = event.digit();
                    }
                    case REMOVE -> {
                        assertEquals(event.digit(), replay[event.cell()]);
                        replay[event.cell()] = 0;
                    }
                    default -> {}
                }
            });
            assertTrue(result.solved());
            assertArrayEquals(result.board(), replay);
        }
    }

    @Test
    void benchmarkReturnsSequentialTimings() {
        var report = BenchmarkRunner.run(Puzzle.parse(Puzzle.PRESETS.get(Puzzle.DEFAULT)), 10);
        for (var sample : List.of(report.backtracking(), report.dlx(), report.setup(), report.search())) {
            assertTrue(sample.min() >= 0);
            assertTrue(sample.min() <= sample.median());
            assertTrue(sample.median() <= sample.max());
            assertTrue(sample.deviation() >= 0);
        }
    }

    private static int[] checkedSolution(SudokuSolver solver, int[] puzzle) {
        int[] original = puzzle.clone();
        var result = solver.solve(puzzle, null);
        assertTrue(result.solved());
        assertArrayEquals(original, puzzle);
        var model = new SudokuBoard();
        for (int i = 0; i < 81; i++) {
            if (original[i] != 0) assertEquals(original[i], result.board()[i]);
            model.addNumber(i % 9, i / 9, result.board()[i]);
        }
        assertTrue(model.boardCheck(SudokuBoard.CheckMode.SOLVED));
        return result.board();
    }

    /** Independent bounded count using MRV solely to validate the fixtures. */
    private static int countSolutions(int[] board, int limit) {
        int bestCell = -1;
        int bestMask = 0;
        int bestSize = 10;
        for (int cell = 0; cell < 81; cell++) {
            if (board[cell] != 0) continue;
            int mask = 0;
            for (int digit = 1; digit <= 9; digit++) {
                if (Puzzle.allows(board, cell, digit)) mask |= 1 << digit;
            }
            int size = Integer.bitCount(mask);
            if (size == 0) return 0;
            if (size < bestSize) {
                bestSize = size;
                bestCell = cell;
                bestMask = mask;
            }
        }
        if (bestCell == -1) return 1;
        int count = 0;
        for (int digit = 1; digit <= 9 && count < limit; digit++) {
            if ((bestMask & (1 << digit)) == 0) continue;
            board[bestCell] = digit;
            count += countSolutions(board, limit - count);
        }
        board[bestCell] = 0;
        return count;
    }
}
