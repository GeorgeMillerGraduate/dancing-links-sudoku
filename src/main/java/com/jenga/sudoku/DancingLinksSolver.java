package com.jenga.sudoku;

import java.util.function.Consumer;

/** Knuth's Algorithm X over a sparse, toroidally linked exact-cover matrix. */
final class DancingLinksSolver implements SudokuSolver {
    private static class Node {
        Node left = this, right = this, up = this, down = this;
        Column column;
        int candidate;
    }

    private static final class Column extends Node {
        int size;
    }

    private final Column root = new Column();

    @Override
    public Result solve(int[] clues, Consumer<Event> listener) {
        int[] board = Puzzle.copyValidated(clues);
        Trace trace = new Trace(listener);
        Node[] rows = buildMatrix();
        trace.active = 324;
        for (int cell = 0; cell < 81; cell++) {
            if (board[cell] == 0) continue;
            Node first = rows[cell * 9 + board[cell] - 1];
            Node node = first;
            do {
                cover(node.column, trace);
                node = node.right;
            } while (node != first);
        }
        trace.setup = System.nanoTime() - trace.started;
        return trace.finish(search(board, 0, trace), board);
    }

    private Node[] buildMatrix() {
        Column[] columns = new Column[324];
        root.left = root.right = root;
        for (int i = 0; i < columns.length; i++) {
            Column column = new Column();
            columns[i] = column;
            insertBefore(root, column);
        }

        Node[] rows = new Node[729];
        for (int cell = 0; cell < 81; cell++) {
            int row = cell / 9;
            int col = cell % 9;
            int box = (row / 3) * 3 + col / 3;
            for (int digit = 0; digit < 9; digit++) {
                int id = cell * 9 + digit;
                int[] constraints = {cell, 81 + 9 * row + digit,
                    162 + 9 * col + digit, 243 + 9 * box + digit};
                for (int constraint : constraints) {
                    Column header = columns[constraint];
                    Node node = new Node();
                    node.column = header;
                    node.candidate = id;
                    node.up = header.up;
                    node.down = header;
                    header.up.down = node;
                    header.up = node;
                    header.size++;
                    if (rows[id] == null) rows[id] = node;
                    else insertBefore(rows[id], node);
                }
            }
        }
        return rows;
    }

    private static void insertBefore(Node anchor, Node node) {
        node.left = anchor.left;
        node.right = anchor;
        anchor.left.right = node;
        anchor.left = node;
    }

    private boolean search(int[] board, int depth, Trace trace) {
        trace.enter(depth);
        if (root.right == root) return true;
        Column best = (Column) root.right;
        for (Node next = best.right; next != root && best.size > 0; next = next.right) {
            Column candidate = (Column) next;
            if (candidate.size < best.size) best = candidate;
        }
        if (best.size == 0) return false;

        cover(best, trace);
        for (Node row = best.down; row != best; row = row.down) {
            int cell = row.candidate / 9;
            int digit = row.candidate % 9 + 1;
            trace.attempts++;
            trace.emit(Action.EXAMINE, cell, digit);
            board[cell] = digit;
            for (Node node = row.right; node != row; node = node.right) cover(node.column, trace);
            trace.placed++;
            trace.emit(Action.PLACE, cell, digit);
            if (search(board, depth + 1, trace)) return true;
            for (Node node = row.left; node != row; node = node.left) uncover(node.column, trace);
            board[cell] = 0;
            trace.removed++;
            trace.emit(Action.REMOVE, cell, digit);
        }
        uncover(best, trace);
        return false;
    }

    private void cover(Column column, Trace trace) {
        column.right.left = column.left;
        column.left.right = column.right;
        for (Node row = column.down; row != column; row = row.down) {
            for (Node node = row.right; node != row; node = node.right) {
                node.down.up = node.up;
                node.up.down = node.down;
                node.column.size--;
            }
        }
        trace.covers++;
        trace.active--;
    }

    private void uncover(Column column, Trace trace) {
        for (Node row = column.up; row != column; row = row.up) {
            for (Node node = row.left; node != row; node = node.left) {
                node.column.size++;
                node.down.up = node;
                node.up.down = node;
            }
        }
        column.right.left = column;
        column.left.right = column;
        trace.uncovers++;
        trace.active++;
    }
}
