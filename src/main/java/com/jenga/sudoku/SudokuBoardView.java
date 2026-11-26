package com.jenga.sudoku;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

final class SudokuBoardView extends Region {
    private final Canvas canvas = new Canvas();
    private int[] values = new int[81];
    private int[] clues = new int[81];
    private int selection = -1;
    private int active = -1;
    private SudokuSolver.Action action;
    private int preview;
    private long highlightedAt;
    private boolean solved;
    private boolean winner;
    private boolean dirty = true;

    SudokuBoardView() {
        getChildren().add(canvas);
        setMinSize(0, 0);
        setAccessibleText("Sudoku board");
    }

    void load(int[] puzzle, int selected) {
        values = puzzle.clone();
        clues = puzzle.clone();
        selection = selected;
        active = -1;
        solved = winner = false;
        dirty = true;
    }

    void select(int selected) {
        selection = selected;
        dirty = true;
    }

    int cellAt(double x, double y) {
        int col = (int) (9 * (x - canvas.getLayoutX()) / canvas.getWidth());
        int row = (int) (9 * (y - canvas.getLayoutY()) / canvas.getHeight());
        return Math.clamp(row, 0, 8) * 9 + Math.clamp(col, 0, 8);
    }

    int filled() {
        int count = 0;
        for (int value : values) if (value != 0) count++;
        return count;
    }

    void apply(SudokuSolver.Event event, long now) {
        active = event.cell();
        action = event.action();
        preview = event.digit();
        highlightedAt = now;
        if (action == SudokuSolver.Action.PLACE) values[active] = preview;
        if (action == SudokuSolver.Action.REMOVE) values[active] = 0;
        solved = action == SudokuSolver.Action.SOLVED;
        dirty = true;
    }

    void award() {
        winner = true;
        dirty = true;
    }

    @Override
    protected void layoutChildren() {
        double side = Math.floor(Math.min(getWidth(), getHeight()));
        canvas.setWidth(side);
        canvas.setHeight(side);
        canvas.relocate(Math.floor((getWidth() - side) / 2), 0);
        dirty = true;
        redraw(System.nanoTime());
    }

    void redraw(long now) {
        double age = Math.max(0, (now - highlightedAt) / 1e9);
        if (!dirty && !winner && (active < 0 || age > 0.24)) return;
        dirty = false;
        double side = canvas.getWidth();
        if (side < 1) return;
        double step = side / 9;
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setFill(Color.web(solved ? "#ecf1dd" : "#fff9e9"));
        g.fillRect(0, 0, side, side);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        Font given = Font.font("Serif", FontWeight.BOLD, step * .55);
        Font trial = Font.font("Serif", FontWeight.NORMAL, step * .55);

        for (int i = 0; i < 81; i++) {
            double x = i % 9 * step;
            double y = i / 9 * step;
            if ((i / 27 + i % 9 / 3) % 2 == 1) {
                g.setFill(Color.web(solved ? "#e4ecd4" : "#f5ead1"));
                g.fillRect(x, y, step, step);
            }
            boolean conflict = clues[i] != 0 && !Puzzle.allows(clues, i, clues[i]);
            if (selection == i || conflict) {
                g.setFill(Color.web(conflict ? "#e7a8a4" : "#e8d092"));
                g.fillRect(x, y, step, step);
            }
            if (active == i) {
                String color = switch (action) {
                    case PLACE -> "#80b18a";
                    case REMOVE, REJECT -> "#cb777c";
                    default -> "#e5b465";
                };
                g.setFill(Color.web(color, .42 + .5 * Math.max(0, 1 - age / .22)));
                g.fillRect(x, y, step, step);
            }
            int digit = values[i] == 0 && i == active ? preview : values[i];
            if (digit != 0) {
                g.setFill(Color.web(conflict ? "#702d34" : clues[i] != 0 ? "#26251e" : "#254e6b"));
                g.setFont(clues[i] != 0 ? given : trial);
                g.fillText(Integer.toString(digit), x + step / 2, y + step * .51);
            }
        }

        for (int i = 1; i < 9; i++) {
            g.setStroke(Color.web(i % 3 == 0 ? "#825233" : "#97907b"));
            g.setLineWidth(Math.max(1, step * (i % 3 == 0 ? .047 : .013)));
            g.strokeLine(i * step, 0, i * step, side);
            g.strokeLine(0, i * step, side, i * step);
        }
        double border = Math.max(2, step * .055);
        double pulse = (1 + Math.sin(now / 360_000_000.0)) / 2;
        g.setStroke(winner ? Color.web("#627742").interpolate(Color.web("#c29b41"), pulse)
                : Color.web("#765037"));
        g.setLineWidth(winner ? border * 1.55 : border);
        double inset = g.getLineWidth() / 2;
        g.strokeRect(inset, inset, side - 2 * inset, side - 2 * inset);
    }
}
