package com.jenga.sudoku;

import java.util.concurrent.CancellationException;
import java.util.function.Consumer;

interface SudokuSolver {
    enum Action { EXAMINE, REJECT, PLACE, REMOVE, SOLVED, UNSOLVABLE }

    record Statistics(long calls, long attempts, long placed, long removed, int depth,
                      long rejected, long covers, long uncovers, int active,
                      long setupNanos, long computeNanos) {}

    record Event(Action action, int cell, int digit, Statistics stats) {}

    record Result(boolean solved, int[] board, Statistics stats) {}

    Result solve(int[] clues, Consumer<Event> listener);

    static void checkCancelled() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
    }

    final class Trace {
        private final Consumer<Event> listener;
        final long started = System.nanoTime();
        private long dispatchNanos;
        long calls, attempts, placed, removed, rejected, covers, uncovers, setup;
        int depth, active;

        Trace(Consumer<Event> listener) {
            this.listener = listener;
        }

        void enter(int level) {
            checkCancelled();
            calls++;
            depth = Math.max(depth, level);
        }

        Statistics snapshot(long now) {
            return new Statistics(calls, attempts, placed, removed, depth, rejected, covers,
                    uncovers, active, setup, now - started - dispatchNanos);
        }

        void emit(Action action, int cell, int digit) {
            if (listener == null) return;
            long before = System.nanoTime();
            listener.accept(new Event(action, cell, digit, snapshot(before)));
            dispatchNanos += System.nanoTime() - before;
        }

        Result finish(boolean solved, int[] board) {
            var stats = snapshot(System.nanoTime());
            if (listener != null) {
                listener.accept(new Event(solved ? Action.SOLVED : Action.UNSOLVABLE, -1, 0, stats));
            }
            return new Result(solved, board, stats);
        }
    }
}
