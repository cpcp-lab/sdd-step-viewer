# STEP Viewer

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
│   │   ├── geom/            Mathematical value types (Vec3, …)
│   │   └── step/
│   │       ├── p21/         Part 21 syntax layer (reading STEP files)
│   │       ├── model/       STEP entity classes
│   │       └── build/       Conversion from records to entities
│   └── test/java/         Test code (same package structure)
└── OrlaMechCAD-Nano/      Dataset (placed here separately)
```

The packages under `src/main/java/` are planned in `docs/static-structure.md` (with the details of `step.p21` and `step.model` in `docs/static-structure-p21.md` and `docs/static-structure-model.md`).

## Build and test

The project is built with Maven, and it needs JDK 8 or later (the code is compiled with `--release 8`).

```sh
mvn compile   # compile
mvn test      # run the tests (JUnit 4)
```

The dataset tests read `OrlaMechCAD-Nano/` in the project root. To use another location, run them with `mvn test -Ddataset.dir=<path>`.
