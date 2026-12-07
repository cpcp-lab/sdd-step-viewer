# CLAUDE.md

Guidelines for working on STEP Viewer, drawn from how the project has been run so far.

## Project

A Java viewer for the STEP solids of the OrlaMechCAD-Nano dataset, developed as an exercise in specification-driven development and object-oriented design. The requirements are in `docs/requirements.md`. The design documents are `docs/static-structure*.md` and `docs/dynamic-process.md`.

## Language

Code, comments, Javadoc, documents, task notes, and commit messages are in English.

## Git

- The user commits. Do not commit or push; when a stage is done, give a commit message draft instead.
- Commit messages: a subject in the imperative that names the added function (e.g. "Add mouse rotation of the view to any direction"), then a short bullet list of the changes.
- List the new files that need `git add`.

## Workflow: one stage per task note

Work proceeds in stages. Each stage has a task note `.steering/YYYY-MM-DD-N_<slug>.md`. Follow the sections of the earlier notes:

1. Goal
2. Scope (in scope and out of scope)
3. Design (principle, algorithms, tolerances, the classes to add or change in a table)
4. Tests (unit tests and the visual check)
5. Done criteria (check boxes)
6. Result: 6.1 Implementation, 6.2 Changes from the plan, 6.3 Visual check

The order of work:

1. **Discussion.** When the user asks for an analysis or an estimate, answer without changing any code.
2. **Task note.** Write the note first, and revise it with the user. Do not implement until the user asks for it.
3. **Implementation and tests.** Implement as the note says.
   - Whatever differs from the note goes into §6.2, with the reason.
   - A change the user asked for is marked "at the user's request".
   - If a test reveals a real defect, fix its cause; do not weaken the test to make it pass. A limitation that is accepted is stated in §6.2, with figures, and the test allows only that limitation.
4. **Visual check.** The user does it, with `ui.VisualCheckMain` and a CSV file `.steering/<note>-vcheck.csv`. Afterwards, summarize the CSV in §6.3 (table by part, and the findings), and tick the done criteria.
5. **Documents.** Keep `README.md` and `docs/static-structure*.md` in step with the code at the end of each stage. When a document and the code disagree, fix the document to match the code, unless the code is wrong.

## Code

- Java compiled with `--release 8`, in the classic style of NFR-1. No lambdas, streams, `var`, try-with-resources, diamond operator, or switch on strings. Use anonymous classes, and Java 2D / Swing for the UI.
- Packages and their dependencies (NFR-3.4):
  - `geom`: value types.
  - `step.p21`: the Part 21 reader.
  - `step.model`: the STEP entities.
  - `step.build`: records to entities.
  - `render`: tessellation, projection, hidden lines; no AWT.
  - `dataset`: the dataset's metadata; no other project package.
  - `ui`: Swing.
- Polymorphism instead of type tests (NFR-3.2). Behavior that depends on the geometry type goes into the class hierarchy (e.g. `Surface.intersect`), not into `instanceof` chains.
- Value classes are immutable.
- Every public class and method has Javadoc.
- Tolerances are named and explained, and derived from the model (e.g. its diagonal, or the tessellation's sag), not fixed numbers.

## Tests

- JUnit 4. Run `mvn clean test`; a plain `mvn test` can leave stale reports.
- Report the number of tests. Also say whether the dataset tests ran or were skipped: they are skipped with `Assume` if the dataset is not in `OrlaMechCAD-Nano/`, or in `-Ddataset.dir`.
- Conformance with the dataset (its cameras, renderings, and drawings) is the criterion of the tests. Properties that the dataset cannot check are tested with synthetic solids and random directions with a fixed seed.
- The synthetic solids are in `src/test/resources/step/`. They are written in the compact style, with comments. Scripts that generate them stay in the scratchpad.

## Licensing

- The code, documents, and tests are under the MIT License (`LICENSE`, copyright "Daisuke Ishii").
- The dataset is under CC BY-NC 4.0, and is not part of the repository. Do not copy dataset content into tracked files: STEP excerpts, metadata, images, or renderings of its parts. Examples in documents and tests, and screenshots (e.g. `screenshot.png`, of `block-hole.step`), use synthetic files.

## Scratch work

- Debugging programs, offscreen snapshots, and generators go into the session's scratchpad, not into the repository.
