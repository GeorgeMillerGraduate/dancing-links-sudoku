package com.jenga.sudoku;

import java.util.function.Consumer;

/** Row-major recursion, testing digits in ascending order. */
final class BackTracking implements SudokuSolver {
    @Override
    public Result solve(int[] clues, Consumer<Event> listener) {
        int[] board = Puzzle.copyValidated(clues);
        Trace trace = new Trace(listener);
        return trace.finish(search(board, 0, 0, trace), board);
    }

    private boolean search(int[] board, int cell, int depth, Trace trace) {
        trace.enter(depth);
        while (cell < 81 && board[cell] != 0) cell++;
        if (cell == 81) return true;

        for (int digit = 1; digit <= 9; digit++) {
            trace.attempts++;
            trace.emit(Action.EXAMINE, cell, digit);
            if (!Puzzle.allows(board, cell, digit)) {
                trace.rejected++;
                trace.emit(Action.REJECT, cell, digit);
                continue;
            }
            board[cell] = digit;
            trace.placed++;
            trace.emit(Action.PLACE, cell, digit);
            if (search(board, cell + 1, depth + 1, trace)) return true;
            board[cell] = 0;
            trace.removed++;
            trace.emit(Action.REMOVE, cell, digit);
        }
        return false;
    }
}
