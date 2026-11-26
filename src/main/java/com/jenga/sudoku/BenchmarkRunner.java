package com.jenga.sudoku;

import java.util.Arrays;
import java.util.function.Supplier;

final class BenchmarkRunner {
    record Sample(double min, double max, double mean, double median, double deviation) {
        static Sample of(long[] nanos) {
            Arrays.sort(nanos);
            int length = nanos.length;
            double mean = Arrays.stream(nanos).average().orElseThrow();
            double variance = Arrays.stream(nanos).mapToDouble(n -> (n - mean) * (n - mean))
                    .average().orElseThrow();
            double median = (nanos[(length - 1) / 2] + nanos[length / 2]) / 2.0;
            return new Sample(nanos[0] / 1e6, nanos[length - 1] / 1e6, mean / 1e6,
                    median / 1e6, Math.sqrt(variance) / 1e6);
        }
    }

    record Report(Sample backtracking, Sample dlx, Sample setup, Sample search) {}

    static Report run(int[] puzzle, int repeats) {
        long[] backtracking = new long[repeats];
        long[] dlx = new long[repeats];
        long[] setup = new long[repeats];
        long[] search = new long[repeats];
        collect(BackTracking::new, puzzle, backtracking, null, null);
        collect(DancingLinksSolver::new, puzzle, dlx, setup, search);
        return new Report(Sample.of(backtracking), Sample.of(dlx), Sample.of(setup), Sample.of(search));
    }

    private static void collect(Supplier<SudokuSolver> solver, int[] puzzle, long[] total,
                                long[] setup, long[] search) {
        for (int i = 0; i < 3; i++) solver.get().solve(puzzle, null);
        for (int i = 0; i < total.length; i++) {
            var stats = solver.get().solve(puzzle, null).stats();
            total[i] = stats.computeNanos();
            if (setup != null) {
                setup[i] = stats.setupNanos();
                search[i] = total[i] - setup[i];
            }
        }
    }
}
