package com.jenga.sudoku;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

public final class SudokuWindow extends Application {
    private static final String TITLE = "Sudoku — The Algorithmic Duel";
    private static final String[] NAMES = {"Recursive Backtracking", "Algorithm X — Dancing Links"};
    private static final String[] ENGINES = {"Backtracking", "Algorithm X"};
    private static final int[] DELAYS = {500, 200, 50, 10, 1, 0};
    private static final String ASSETS = "/com/jenga/sudoku/images/";
    private final SolverController controller = new SolverController();
    private final SudokuBoardView[] boards = {new SudokuBoardView(), new SudokuBoardView()};
    private final Label[] metrics = {new Label(), new Label()};
    private final Label[] operations = {new Label(), new Label()};
    private final ImageView[] laurels = new ImageView[2];
    private final Button solve = button("Solve Both", "play", "Solve the puzzle on both boards");
    private final Button pause = button("Pause", "pause", "Pause or resume both visualisations");
    private final Button step = button("Step", "step", "While paused, advance each unfinished board by one visible event");
    private final Button stop = button("Stop", "stop", "Cancel the current race or benchmark");
    private final Button restart = button("Restart", "restart", "Restore the starting clues and run both solvers again");
    private final Button reset = button("Reset", "reset", "Clear every clue and cancel current work");
    private final Button bench = button("Benchmark", "benchmark", "Run a sequential unanimated benchmark");
    private final MenuButton load = new MenuButton("Load Puzzle", glyph("load"));
    private final Slider speed = new Slider(0, 5, 3);
    private final CheckBox detailed = new CheckBox("Detailed");
    private final Label status = new Label();
    private final Button results = new Button("Results");
    private int[] puzzle = Puzzle.parse(Puzzle.PRESETS.get(Puzzle.DEFAULT));
    private String puzzleName = Puzzle.DEFAULT;
    private int selected = -1;
    private SolverController.Lane[] lanes = {};
    private boolean running;
    private boolean paused;
    private long visualClock;
    private long lastFrame;
    private Task<BenchmarkRunner.Report> benchmark;
    private ResultsDialog report;
    private Stage stage;
    private BorderPane root;

    @Override
    public void start(Stage window) {
        stage = window;
        root = new BorderPane();
        root.getStyleClass().add("instrument");
        root.heightProperty().addListener((property, oldHeight, height) -> {
            root.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("short"), height.doubleValue() < 460);
            root.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("large"), height.doubleValue() > 1240);
        });
        root.setTop(header());
        root.setCenter(new BoardsLayout());
        root.setBottom(footer());
        Scene scene = new Scene(root, 1280, 720);
        scene.getStylesheets().add(getClass().getResource("duel.css").toExternalForm());
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::key);
        stage.setTitle(TITLE);
        stage.getIcons().add(image("icon.png"));
        stage.setScene(scene);
        stage.setMinWidth(620);
        stage.setMinHeight(325);
        stage.setFullScreenExitHint("");
        stage.setMaximized(true);
        showPuzzle();
        stage.show();
        root.requestFocus();

        new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (running && !paused) {
                    if (lastFrame != 0) visualClock += now - lastFrame;
                    lastFrame = now;
                    advance(false, now);
                }
                for (SudokuBoardView board : boards) board.redraw(now);
            }
        }.start();
    }

    private HBox header() {
        ImageView banner = artwork("banner.png", 64, 37);
        banner.fitHeightProperty().bind(javafx.beans.binding.Bindings.when(root.heightProperty().lessThan(460))
                .then(27).otherwise(37));
        Label title = new Label(TITLE);
        title.getStyleClass().add("title");
        Label subtitle = new Label("Recursive Backtracking versus Knuth's Dancing Links");
        subtitle.getStyleClass().add("subtitle");
        VBox titles = new VBox(0, title, subtitle);
        titles.setAlignment(Pos.CENTER_LEFT);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox box = new HBox(10, banner, titles, spacer, artwork("ornament.png", 86, 22));
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("masthead");
        return box;
    }

    private VBox footer() {
        var items = new java.util.ArrayList<MenuItem>();
        Puzzle.PRESETS.forEach((name, data) -> {
            MenuItem item = new MenuItem(name);
            item.setOnAction(event -> load(name, Puzzle.parse(data)));
            items.add(item);
        });
        MenuItem importFile = new MenuItem("Import text file…");
        importFile.setOnAction(event -> importPuzzle());
        MenuItem paste = new MenuItem("Paste puzzle…");
        paste.setOnAction(event -> {
            TextInputDialog dialog = new TextInputDialog();
            dialog.initOwner(stage);
            dialog.setTitle("Paste puzzle");
            dialog.setHeaderText("Enter 81 digits or dots. Use 0 or . for blanks.");
            dialog.setOnHidden(hidden -> {
                String data = dialog.getResult();
                if (data != null) acceptImport(data, "Custom • Pasted");
            });
            dialog.show();
        });
        load.getItems().addAll(items);
        load.getItems().addAll(new SeparatorMenuItem(), importFile, paste);
        solve.getStyleClass().add("primary");
        solve.setGraphic(glyph("play-light"));
        solve.setOnAction(event -> startRace());
        restart.setOnAction(event -> startRace());
        pause.setOnAction(event -> {
            paused = !paused;
            lastFrame = 0;
            for (int i = 0; i < lanes.length; i++) if (lanes[i].outcome == null) showMetrics(i);
            status.setText(paused ? "Race paused" : "Race in progress");
            updateControls();
        });
        step.setOnAction(event -> advance(true, System.nanoTime()));
        stop.setOnAction(event -> {
            cancel();
            showPuzzle();
            status.setText("Stopped · starting clues restored");
        });
        reset.setOnAction(event -> load("Custom • Blank", new int[81]));
        bench.setOnAction(event -> startBenchmark());
        results.setOnAction(event -> {
            if (report != null) report.show(stage);
        });
        load.setTooltip(new Tooltip("Load a preset, import a text file, or paste a puzzle"));
        load.setAccessibleText("Load puzzle");
        Button full = new Button("F11");
        full.setAccessibleText("Toggle full screen");
        full.setTooltip(new Tooltip("Toggle full screen · F11"));
        full.setOnAction(event -> stage.setFullScreen(!stage.isFullScreen()));
        speed.setSnapToTicks(true);
        speed.setMajorTickUnit(1);
        speed.setMinorTickCount(0);
        speed.setBlockIncrement(1);
        speed.setMinWidth(44);
        speed.setPrefWidth(102);
        speed.setMaxWidth(133);
        speed.setAccessibleText("Animation delay");
        Label rate = new Label();
        rate.setMinWidth(66);
        Runnable setRate = () -> {
            int delay = delay();
            rate.setText(delay == 0 ? "Instant" : delay + " ms");
            speed.setTooltip(new Tooltip("Delay per event · " + rate.getText()));
            for (var lane : lanes) lane.nextTick = visualClock;
        };
        speed.valueProperty().addListener((property, old, value) -> setRate.run());
        setRate.run();
        detailed.setTooltip(new Tooltip("Show examined and rejected candidates"));
        detailed.setAccessibleText("Detailed animation");
        detailed.setOnAction(event -> root.requestFocus());

        List<ButtonBase> compact = List.of(solve, pause, step, stop, restart, reset, bench, load);
        HBox controls = new HBox(5, solve, pause, step, stop, restart, reset, load, bench,
                new Separator(javafx.geometry.Orientation.VERTICAL), detailed, speed, rate, full);
        controls.setAlignment(Pos.CENTER);
        controls.getStyleClass().add("controls");
        Runnable adapt = () -> {
            double width = root.getWidth();
            for (ButtonBase button : compact) {
                button.setContentDisplay(width < 905 ? ContentDisplay.GRAPHIC_ONLY : ContentDisplay.LEFT);
            }
            detailed.setText(width < 690 ? "" : "Detailed");
        };
        root.widthProperty().addListener((property, old, value) -> adapt.run());

        results.getStyleClass().add("quiet");
        results.managedProperty().bind(results.visibleProperty());
        results.setVisible(false);
        status.setMaxWidth(Double.MAX_VALUE);
        status.getStyleClass().add("status");
        HBox.setHgrow(status, Priority.ALWAYS);
        HBox line = new HBox(8, status, results);
        line.setAlignment(Pos.CENTER_LEFT);
        line.getStyleClass().add("status-line");
        VBox footer = new VBox(line, controls);
        footer.getStyleClass().add("footer");
        return footer;
    }

    private final class BoardsLayout extends Region {
        private final VBox[] panels = new VBox[2];
        private final HBox[] headings = new HBox[2];
        private final VBox[] stats = new VBox[2];

        BoardsLayout() {
            for (int i = 0; i < 2; i++) {
                final int index = i;
                Label name = new Label(NAMES[i]);
                name.getStyleClass().add("lane-title");
                laurels[i] = artwork("laurel.png", 27, 20);
                laurels[i].setVisible(false);
                ImageView mark = artwork(i == 0 ? "backtracking.png" : "algorithm-x.png", 34, 21);
                mark.fitHeightProperty().bind(javafx.beans.binding.Bindings.when(root.heightProperty().lessThan(460))
                        .then(15).otherwise(21));
                laurels[i].fitHeightProperty().bind(mark.fitHeightProperty());
                mark.setAccessibleText(NAMES[i] + " scientific engraving");
                headings[i] = new HBox(6, mark, name, laurels[i]);
                headings[i].setAlignment(Pos.CENTER);
                metrics[i].getStyleClass().add("metrics");
                operations[i].getStyleClass().add("metrics");
                operations[i].setTooltip(new Tooltip("Trials are candidate assignments. + means placed and − means removed. "
                        + "Each removal is a backtrack."));
                stats[i] = new VBox(0, metrics[i], operations[i]);
                stats[i].setAlignment(Pos.CENTER);
                stats[i].getStyleClass().add("readout");
                panels[i] = new VBox(2, headings[i], boards[i], stats[i]);
                panels[i].setAlignment(Pos.TOP_CENTER);
                boards[i].setAccessibleText(NAMES[i] + " Sudoku board");
                boards[i].setOnMousePressed(event -> {
                    root.requestFocus();
                    if (busy()) return;
                    selected = boards[index].cellAt(event.getX(), event.getY());
                    for (var board : boards) board.select(selected);
                });
                getChildren().add(panels[i]);
            }
        }

        @Override
        protected void layoutChildren() {
            double gap = Math.clamp(getWidth() * .014, 9, 34);
            double laneWidth = (getWidth() - gap - 12) / 2;
            double overhead = Math.max(headings[0].prefHeight(laneWidth) + stats[0].prefHeight(laneWidth),
                    headings[1].prefHeight(laneWidth) + stats[1].prefHeight(laneWidth)) + 5;
            double side = Math.max(0, Math.floor(Math.min(laneWidth, getHeight() - overhead)));
            double panelWidth = Math.min(laneWidth, Math.max(side, 360));
            double start = (getWidth() - panelWidth * 2 - gap) / 2;
            for (int i = 0; i < 2; i++) {
                boards[i].setPrefSize(side, side);
                boards[i].setMaxSize(side, side);
                double left = snapPositionX(start + i * (panelWidth + gap));
                panels[i].resizeRelocate(left, 1, panelWidth, side + overhead);
            }
        }
    }

    private void key(KeyEvent event) {
        if (event.getCode() == KeyCode.F11) {
            stage.setFullScreen(!stage.isFullScreen());
            event.consume();
            return;
        }
        if (event.getCode() == KeyCode.ESCAPE && stage.isFullScreen()) {
            stage.setFullScreen(false);
            event.consume();
            return;
        }
        if (busy() || (root.getScene().getFocusOwner() instanceof Control)) return;
        int cell = Math.max(0, selected);
        int next = switch (event.getCode()) {
            case LEFT -> cell / 9 * 9 + Math.max(0, cell % 9 - 1);
            case RIGHT -> cell / 9 * 9 + Math.min(8, cell % 9 + 1);
            case UP -> Math.max(0, cell / 9 - 1) * 9 + cell % 9;
            case DOWN -> Math.min(8, cell / 9 + 1) * 9 + cell % 9;
            default -> -1;
        };
        if (next >= 0) {
            selected = selected < 0 ? 0 : next;
            for (var board : boards) board.select(selected);
            event.consume();
            return;
        }
        String text = event.getText();
        boolean erase = event.getCode() == KeyCode.BACK_SPACE || event.getCode() == KeyCode.DELETE;
        if (selected >= 0 && (erase || (text != null && text.matches("[0-9]")))) {
            puzzle[selected] = erase ? 0 : text.charAt(0) - '0';
            puzzleName = "Custom • Edited";
            showPuzzle();
            event.consume();
        }
    }

    private void load(String name, int[] board) {
        cancel();
        puzzle = board;
        puzzleName = name;
        selected = -1;
        showPuzzle();
        root.requestFocus();
    }

    private void importPuzzle() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Import Sudoku puzzle");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text puzzles", "*.txt", "*.sdk", "*.sudoku"));
        var file = chooser.showOpenDialog(stage);
        if (file == null) return;
        try {
            acceptImport(Files.readString(file.toPath()), "Custom • " + file.getName());
        } catch (IOException exception) {
            status.setText("Could not read the puzzle file: " + exception.getMessage());
        }
    }

    private void acceptImport(String data, String name) {
        try {
            int[] board = Puzzle.parse(data);
            Puzzle.copyValidated(board);
            load(name, board);
        } catch (IllegalArgumentException exception) {
            status.setText(exception.getMessage());
        }
    }

    private void showPuzzle() {
        lanes = new SolverController.Lane[0];
        for (int i = 0; i < 2; i++) {
            boards[i].load(puzzle, selected);
            laurels[i].setVisible(false);
            showMetrics(i);
        }
        report = null;
        results.setVisible(false);
        status.setText(puzzleName + "  ·  Select a cell and type 1–9. Use 0 to clear.");
        validate();
        updateControls();
    }

    private boolean validate() {
        try {
            Puzzle.copyValidated(puzzle);
            return true;
        } catch (IllegalArgumentException exception) {
            status.setText(exception.getMessage());
            return false;
        }
    }

    private void startRace() {
        if (benchmark != null || !validate()) return;
        cancel();
        selected = -1;
        showPuzzle();
        lanes = controller.start(puzzle.clone());
        running = true;
        visualClock = lastFrame = 0;
        for (int i = 0; i < lanes.length; i++) showMetrics(i);
        status.setText("Race in progress");
        updateControls();
    }

    private int delay() {
        return DELAYS[(int) Math.round(speed.getValue())];
    }

    private void advance(boolean singleStep, long now) {
        for (var lane : lanes) {
            if (lane.failure != null) {
                String failure = lane.failure.getMessage();
                cancel();
                showPuzzle();
                status.setText("Solver error: " + failure);
                return;
            }
        }

        long delayNanos = delay() * 1_000_000L;
        boolean allDone = true;
        for (int i = 0; i < lanes.length; i++) {
            var lane = lanes[i];
            if (lane.outcome != null) continue;
            int budget = 3000;
            while (budget-- > 0 && (singleStep || lane.nextTick <= visualClock)) {
                var event = lane.events.poll();
                if (event == null) {
                    lane.nextTick = visualClock;
                    break;
                }
                lane.stats = event.stats();
                if (!detailed.isSelected()
                        && (event.action() == SudokuSolver.Action.EXAMINE
                        || event.action() == SudokuSolver.Action.REJECT)) continue;
                boards[i].apply(event, now);
                if (event.action() == SudokuSolver.Action.SOLVED
                        || event.action() == SudokuSolver.Action.UNSOLVABLE) {
                    lane.outcome = event.action();
                    break;
                }
                lane.nextTick += delayNanos;
                if (singleStep) {
                    lane.nextTick = visualClock + delayNanos;
                    break;
                }
            }
            lane.visualNanos = visualClock;
            showMetrics(i);
            allDone &= lane.outcome != null;
        }
        if (allDone) finishRace();
    }

    private void finishRace() {
        running = paused = false;
        updateControls();
        var a = lanes[0];
        var b = lanes[1];
        long left = a.stats.computeNanos();
        long right = b.stats.computeNanos();
        String decision = comparison(left, right);
        if (speedRatio(left, right) >= 1.005) {
            int winner = left < right ? 0 : 1;
            boards[winner].award();
            laurels[winner].setVisible(true);
        }
        status.setText((a.outcome == SudokuSolver.Action.UNSOLVABLE ? "No solution  ·  " : "")
                + decision + "  ·  Animation shown separately");
        report = new ResultsDialog("Race results", decision,
                List.of("Metric", ENGINES[0], ENGINES[1]),
                List.of(
                    List.of("Outcome", outcome(a), outcome(b)),
                    List.of("Computation", millis(left), millis(right)),
                    List.of("Visualisation", seconds(a.visualNanos), seconds(b.visualNanos)),
                    List.of("Candidate assignments", Long.toString(a.stats.attempts()),
                            Long.toString(b.stats.attempts())),
                    List.of("Backtracks", Long.toString(a.stats.removed()), Long.toString(b.stats.removed())),
                    List.of("Matrix setup", "—", millis(b.stats.setupNanos())),
                    List.of("Search", millis(left), millis(right - b.stats.setupNanos()))),
                "Race computation excludes event dispatch and queue waits. Benchmark mode runs both solvers "
                        + "sequentially without tracing.");
        results.setVisible(true);
    }

    private static String outcome(SolverController.Lane lane) {
        return lane.outcome == SudokuSolver.Action.SOLVED ? "Solved" : "Unsolvable";
    }

    private void showMetrics(int index) {
        var lane = lanes.length == 0 ? null : lanes[index];
        var s = lane == null ? null : lane.stats;
        String state = lane == null ? "Ready" : lane.outcome == SudokuSolver.Action.SOLVED ? "Solved"
                : lane.outcome != null ? "Unsolvable" : paused ? "Paused" : "Searching";
        String time = s == null ? "0.000 ms compute   ·   0.00 s visual"
                : millis(s.computeNanos()) + " compute   ·   " + seconds(lane.visualNanos) + " visual";
        metrics[index].setText(state + "   ·   " + boards[index].filled() + "/81 cells   ·   " + time);

        long calls = s == null ? 0 : s.calls();
        long attempts = s == null ? 0 : s.attempts();
        long placed = s == null ? 0 : s.placed();
        long removed = s == null ? 0 : s.removed();
        int depth = s == null ? 0 : s.depth();
        String search = calls + " calls  ·  " + attempts + " trials  ·  Depth " + depth
                + "  ·  +" + placed + " / −" + removed;
        String extra = index == 0
                ? attempts + " checks  ·  " + (s == null ? 0 : s.rejected()) + " rejected  ·  "
                    + removed + " backtracks"
                : (s == null ? "0 / 0 covers / uncovers  ·  Active —  ·  Setup —"
                    : s.covers() + " / " + s.uncovers() + " covers / uncovers  ·  Active "
                    + s.active() + "  ·  Setup " + millis(s.setupNanos()));
        operations[index].setText(search + "\n" + extra);
    }

    private void startBenchmark() {
        if (busy() || !validate()) return;
        ChoiceDialog<Integer> repeats = new ChoiceDialog<>(10, 1, 10, 100, 1000);
        repeats.initOwner(stage);
        repeats.setTitle("Benchmark");
        repeats.setHeaderText("How many measured runs per solver?");
        repeats.setContentText("Runs");
        repeats.setOnHidden(event -> {
            Integer result = repeats.getResult();
            if (result != null) benchmark(result);
        });
        repeats.show();
    }

    private void benchmark(int repeats) {
        int[] sample = puzzle.clone();
        Task<BenchmarkRunner.Report> task = new Task<>() {
            @Override
            protected BenchmarkRunner.Report call() {
                return BenchmarkRunner.run(sample, repeats);
            }
        };
        benchmark = task;
        status.setText("Benchmark running  ·  " + repeats + " measured runs per solver");
        results.setVisible(false);
        updateControls();
        task.setOnSucceeded(event -> {
            if (benchmark != task) return;
            benchmark = null;
            var measurements = task.getValue();
            String result = comparison(measurements.backtracking().median(), measurements.dlx().median());
            report = new ResultsDialog("Benchmark results", result,
                    List.of("Timing (ms)", "Min", "Max", "Mean", "Median", "SD"),
                    List.of(
                            sample("Backtracking", measurements.backtracking()),
                            sample("Algorithm X · total", measurements.dlx()),
                            sample("Matrix setup", measurements.setup()),
                            sample("Algorithm X · search", measurements.search())),
                    repeats + " measured runs per solver, following three warm-up runs. Relative speed uses "
                            + "the median and compares Backtracking with the full Algorithm X time.");
            results.setVisible(true);
            status.setText("Benchmark complete  ·  " + result);
            updateControls();
            report.show(stage);
        });
        task.setOnFailed(event -> {
            if (benchmark != task) return;
            benchmark = null;
            status.setText("Benchmark error: " + task.getException().getMessage());
            updateControls();
        });
        Thread.ofVirtual().name("sudoku-benchmark").start(task);
    }

    private static List<String> sample(String name, BenchmarkRunner.Sample sample) {
        return List.of(name, decimal(sample.min()), decimal(sample.max()), decimal(sample.mean()),
                decimal(sample.median()), decimal(sample.deviation()));
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.4f", value);
    }

    private void updateControls() {
        solve.setDisable(busy());
        pause.setDisable(!running);
        pause.setText(paused ? "Resume" : "Pause");
        pause.setGraphic(glyph(paused ? "play" : "pause"));
        pause.setAccessibleText(paused ? "Resume" : "Pause");
        step.setDisable(!paused);
        stop.setDisable(!busy());
        restart.setDisable(benchmark != null);
        bench.setDisable(busy());
    }

    private boolean busy() {
        return running || benchmark != null;
    }

    private void cancel() {
        controller.cancel();
        running = paused = false;
        if (benchmark != null) {
            benchmark.cancel(true);
            benchmark = null;
        }
    }

    @Override
    public void stop() {
        cancel();
        controller.close();
    }

    private static String comparison(double a, double b) {
        double ratio = speedRatio(a, b);
        if (ratio < 1.005) return "Measured computation times were within 0.5%";
        return String.format(Locale.ROOT, "%s was %.2f× faster",
                a < b ? ENGINES[0] : ENGINES[1], ratio);
    }

    private static double speedRatio(double a, double b) {
        return a == b ? 1 : Math.max(a, b) / Math.min(a, b);
    }

    private static String millis(long nanos) {
        return String.format(Locale.ROOT, "%.3f ms", nanos / 1e6);
    }

    private static String seconds(long nanos) {
        return String.format(Locale.ROOT, "%.2f s", nanos / 1e9);
    }

    private static Button button(String label, String icon, String tip) {
        Button button = new Button(label, glyph(icon));
        button.setAccessibleText(label);
        button.setTooltip(new Tooltip(tip));
        return button;
    }

    private static Node glyph(String name) {
        ImageView mark = artwork(name + ".png", 13, 13);
        StackPane icon = new StackPane(mark);
        icon.setPrefSize(14, 14);
        return icon;
    }

    private static Image image(String name) {
        return new Image(SudokuWindow.class.getResource(ASSETS + name).toExternalForm());
    }

    private static ImageView artwork(String name, double width, double height) {
        ImageView view = new ImageView(image(name));
        view.setFitWidth(width);
        view.setFitHeight(height);
        view.setPreserveRatio(true);
        return view;
    }
}
