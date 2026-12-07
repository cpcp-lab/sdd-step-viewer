# STEP 3D Object Viewer

<img src="screenshot.png" alt="Screenshot" width="600" />

## Overview

STEP Viewer is a 3D object viewer written in Java, built as an exercise in specification-driven development and object-oriented design. 
Its class design follows the STEP standard (ISO 10303), and puts inheritance, polymorphism, and design patterns into practice.

The viewer reads the STEP solids (AP214 B-rep) of the [OrlaMechCAD-Nano](https://huggingface.co/datasets/OrlaLabs/OrlaMechCAD-Nano) dataset. 
It shows their projections from several viewpoints, including the FRONT, TOP, RIGHT, and ISOMETRIC views. 
It also shows the solid's composition (faces, edges, vertices), its depth arrangement, and where elements overlap in a view. The projections are expected to match the 2D drawings (DXF) of the dataset.

The viewer is written in classic Java (around J2SE 5.0) with AWT/Swing.

## File structure

```
.
├── LICENSE                MIT License
├── README.md
├── docs/                  Documents
│   ├── requirements.md            Requirements
│   ├── static-structure.md        Classes for STEP data and their overview
│   ├── static-structure-p21.md    Classes of step.p21 (Part 21 reader)
│   ├── static-structure-model.md  Classes of step.model (STEP entities)
│   └── dynamic-process.md         How a STEP file is loaded into the model
├── pom.xml                Maven build
├── src/
│   ├── main/java/         Source code
│   │   ├── geom/            Mathematical value types (Vec3, Frame3)
│   │   ├── step/
│   │   │   ├── p21/         Part 21 syntax layer (reading STEP files)
│   │   │   ├── model/       STEP entity classes
│   │   │   └── build/       Conversion from records to entities
│   │   ├── render/          Edge tessellation and projection
│   │   ├── dataset/         Reading the dataset's metadata (view cameras)
│   │   └── ui/              Swing viewer (entry point: ui.ViewerMain)
│   ├── test/java/         Test code (same package structure)
│   └── test/resources/    Synthetic STEP solids for the tests
└── OrlaMechCAD-Nano/      Dataset (placed here separately)
```

The packages under `src/main/java/` are described in `docs/static-structure.md` (with the details of `step.p21` and `step.model` in `docs/static-structure-p21.md` and `docs/static-structure-model.md`).

## Build and test

The project is built with Maven, and it needs JDK 8 or later (the code is compiled with `--release 8`).

```sh
mvn compile   # compile
mvn test      # run the tests (JUnit 4)
```

The dataset tests read `OrlaMechCAD-Nano/` in the project root. To use another location, run them with `mvn test -Ddataset.dir=<path>`. If the dataset is missing, those tests are skipped.

## Running the viewer

After `mvn compile`, start the viewer with the `java` command and the path of a STEP file:

```sh
java -cp target/classes ui.ViewerMain OrlaMechCAD-Nano/parts/part_2478c3bd693ffcf584533590/geometry.step
```

The window shows the edges of the solid as a wireframe (lines, circles, ellipses, and B-splines), together with the silhouette lines of its cylindrical faces (their outlines in the current view), with a button for each view (isometric, and from ±X, ±Y, ±Z). Dragging the mouse over the wireframe turns the solid to any direction; the label at the top left then shows the direction toward the viewer, and a view button brings back a fixed view. For a solid whose hidden lines take long to compute (the chain sprocket), all lines are drawn solid while the mouse is dragged, and the hidden lines come back when it is released. Visible lines are drawn thick and solid, and hidden lines thin and dashed, lighter when two or more faces are in front of them; the check box **Hidden lines** (Alt+H) shows or hides them, and **Occluder counts** (Alt+C) writes beside each piece of line, in small blue figures, the number of faces in front of it. Both are on when the window opens. Faces whose surface is not yet supported hide nothing. Warnings about unsupported entity types are printed to standard error, and edges whose curve type is not yet supported are drawn as dashed orange segments.

To write the seven views as PNG images instead of opening a window, add `--export <dir>`. The images include the hidden lines.

## Visual check

`ui.VisualCheckMain` shows the viewer's wireframe of each part and view on the left, and a reference on the right, and records a pass or fail for each pair in a CSV file. The tool bar above the reference shows the dataset's rendering of any of the seven views, or the part's drawing sheet with its solid and dashed lines (Alt+D); each page starts with the rendering of its own view, whose button is in bold. **Sheet at full size** (Alt+S) opens the sheet in a window of its own:

```sh
java -cp target/classes ui.VisualCheckMain OrlaMechCAD-Nano/parts .steering/2026-12-07-0_hidden-lines-vcheck.csv \
    part_2478c3bd693ffcf584533590 part_53ddd4a1319a133667aa98c9 part_cf58dd1f28d8664f96c4e1ff
```

The wireframe is drawn with the camera that the dataset recorded for the view's rendering (`views/index.json`), so it shows the part in the same direction, at the same scale and position as that image. The CSV file keeps the columns `dx_mm,dy_mm,dz_mm,rz_deg` of the adjustments recorded by earlier versions of the tool, which had sliders to move the wireframe over the image; new results get zeros there. Without part ids, all 14 parts are listed. Each click on **Pass** or **Fail** (Alt+P / Alt+F) saves the result with its comment and moves to the next pair. After the last pair, the tool shows the totals and closes. Started again with the same CSV file, it shows the earlier results and resumes at the first pair without one.

## License

The source code, documents, and test files of this repository are licensed under the [MIT License](LICENSE). The STEP files in `src/test/resources/step/` are synthetic, written for the tests.

The OrlaMechCAD-Nano dataset is not part of this repository, and is not covered by its license. It is licensed under [Creative Commons Attribution-NonCommercial 4.0 International](https://creativecommons.org/licenses/by-nc/4.0/) by OrlaLabs: obtain it from [Hugging Face](https://huggingface.co/datasets/OrlaLabs/OrlaMechCAD-Nano), and follow its terms when you use it. Images exported from it with `--export` are adapted material of the dataset, and fall under its license.
