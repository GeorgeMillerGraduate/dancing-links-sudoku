# Sudoku — The Algorithmic Duel

*Recursive Backtracking versus Knuth's Dancing Links*

A native JavaFX visualisation based on George Miller's Jenga-Code Sudoku Solver. Both boards share a starting puzzle and then play out independent searches.

## Run from Apache NetBeans

1. Extract the archive. Open the folder containing `pom.xml` with **File → Open Project**.
2. Select JDK 21 for the project and Maven. The project resolves JavaFX 21.0.6 through Maven.
3. Use **Run Project**. The included NetBeans action runs `javafx:run`.

From a terminal in the same folder:

```sh
mvn clean javafx:run
mvn test
```

## Edit and race

- Click a cell on either board and type **1–9**. Move with the arrow keys. Use **0**, **Delete** or **Backspace** to clear a cell. Both boards reflect edits and highlight conflicts immediately.
- **Load Puzzle** offers five presets, a blank board and options to paste or import a text file. Use 81 digits or dots in row-major order. Whitespace is ignored, and `0` or `.` represents a blank.
- **Solve Both** begins a concurrent race. **Pause** freezes both visualisations, **Step** advances each unfinished board by one visible event and **Resume** continues playback.
- **Stop** cancels the run and restores its clues. **Restart** restores the clues and starts another run. **Reset** clears the puzzle.
- Change the slider during playback to choose 500, 200, 50, 10, 1 or 0 ms per visible event. **Detailed** includes candidate examinations and rejections. With **Instant**, events are applied in batches. Start with a fast setting for the harder presets.
- Press **F11** to enter or leave full screen, or **Escape** to leave full screen. The window launches maximised.

Charcoal numbers are clues, blue numbers are solver assignments, and amber, green and burgundy indicate examination, acceptance and rejection or removal. A green-tinted board is solved. The laurel and animated border mark the measured computation winner after both visualisations finish.

## How the two solvers work

**Recursive Backtracking** takes the first empty cell in row-major order and tries digits 1 to 9. It tests each digit against the row, column and box, follows legal assignments recursively, and removes assignments when a branch fails.

**Algorithm X** models 729 possible assignments against 324 constraints. Each candidate satisfies four constraints, giving 2,916 linked data nodes. After covering the clues, the solver chooses the active constraint with the fewest available rows. Selecting a row covers its other constraints. On a failed branch, the solver uncovers those constraints in reverse order. The remaining active count reaches zero when every constraint is satisfied.

## Measuring performance

The readouts show counts for the events displayed so far. Each removed assignment counts as a backtrack. Backtracking attempts include digits that fail the legality check. Algorithm X attempts count candidate rows selected from the reduced matrix. Those counts measure different work.

Visualisation time includes playback but excludes deliberate pauses. Race computation time measures instrumented search with event dispatch and queue waits subtracted. System scheduling can still affect those timings. **Results** opens the side-by-side race summary.

**Benchmark** runs each solver sequentially, without animation or event tracing. Select 1, 10, 100 or 1,000 timed runs per solver. Each solver gets three warm-up runs. The results report minimum, maximum, mean, median and population standard deviation. The relative speed compares medians, including matrix construction and clue processing in the Algorithm X total.

## Project contents

- `src/main/java/com/jenga/sudoku/` contains the original board model, the JavaFX application and the two solver implementations.
- `src/main/resources/com/jenga/sudoku/` contains the stylesheet and bespoke copperplate illustrations, parchment tile, controls and PNG/ICO icons. The original project icon is included as `legacy-icon.png`.
- `src/test/` contains automated solver, preset uniqueness, event replay and benchmark tests.
- `screenshots/` shows the application ready, during a race, after a race and with benchmark results.
