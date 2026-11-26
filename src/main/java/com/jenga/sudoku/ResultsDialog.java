package com.jenga.sudoku;

import java.util.List;
import javafx.geometry.HPos;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

record ResultsDialog(String title, String summary, List<String> columns,
                     List<List<String>> rows, String note) {

    void show(Stage owner) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(title);
        dialog.setHeaderText(title);
        dialog.getDialogPane().getStylesheets().add(
                ResultsDialog.class.getResource("duel.css").toExternalForm());

        GridPane table = new GridPane();
        table.setHgap(11);
        table.setVgap(5);
        table.getStyleClass().add("result-table");
        for (int column = 0; column < columns.size(); column++) {
            Label label = new Label(columns.get(column));
            label.getStyleClass().add("result-column");
            add(table, label, column, 0);
        }
        for (int row = 0; row < rows.size(); row++) {
            List<String> values = rows.get(row);
            for (int column = 0; column < values.size(); column++) {
                add(table, new Label(values.get(column)), column, row + 1);
            }
        }

        Label headline = new Label(summary);
        headline.getStyleClass().add("result-headline");
        Label footnote = new Label(note);
        footnote.setWrapText(true);
        footnote.setMaxWidth(490);
        footnote.getStyleClass().add("result-note");
        dialog.getDialogPane().setContent(new VBox(12, headline, table, footnote));
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.show();
    }

    private static void add(GridPane table, Label label, int column, int row) {
        GridPane.setHalignment(label, column == 0 ? HPos.LEFT : HPos.RIGHT);
        table.add(label, column, row);
    }
}
