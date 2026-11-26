package com.jenga.sudoku;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

final class SolverController implements AutoCloseable {
    static final class Lane {
        final ArrayBlockingQueue<SudokuSolver.Event> events = new ArrayBlockingQueue<>(2048);
        Future<?> worker;
        SudokuSolver.Statistics stats;
        SudokuSolver.Action outcome;
        long visualNanos;
        long nextTick;
        volatile RuntimeException failure;
    }

    private final ExecutorService workers = Executors.newFixedThreadPool(2, task -> {
        Thread thread = new Thread(task, "sudoku-solver");
        thread.setDaemon(true);
        return thread;
    });
    private Lane[] lanes = {};

    Lane[] start(int[] puzzle) {
        cancel();
        CountDownLatch ready = new CountDownLatch(2);
        lanes = new Lane[] { launch(new BackTracking(), puzzle, ready),
            launch(new DancingLinksSolver(), puzzle, ready) };
        return lanes;
    }

    private Lane launch(SudokuSolver solver, int[] puzzle, CountDownLatch ready) {
        Lane lane = new Lane();
        lane.worker = workers.submit(() -> {
            try {
                ready.countDown();
                ready.await();
                solver.solve(puzzle, event -> {
                    try {
                        lane.events.put(event);
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new CancellationException();
                    }
                });
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } catch (CancellationException exception) {
                // Discard the cancelled run.
            } catch (RuntimeException exception) {
                lane.failure = exception;
            }
        });
        return lane;
    }

    void cancel() {
        for (Lane lane : lanes) {
            lane.worker.cancel(true);
            lane.events.clear();
        }
        lanes = new Lane[0];
    }

    @Override
    public void close() {
        cancel();
        workers.shutdownNow();
    }
}
