# Static Structure

This document describes the classes that hold STEP data in the viewer, the classes that project and draw it, and what each class does. The functional requirements it covers are FR-1.1 to FR-1.5 and part of FR-2 in `requirements.md`, and the design goals are NFR-3.1 to NFR-3.4.

## 1. Overview

The STEP data is held in two layers, and each layer has its own package:

| Package | Layer | Contents |
| --- | --- | --- |
| `step.p21` | **Syntax** (ISO 10303-21) | An untyped image of the file. Each `#n = …` instance becomes a record that holds a type name and parameter values, and no geometric meaning. |
| `step.model` | **Semantics** (ISO 10303-42/43, AP214) | Typed entity classes whose inheritance follows the STEP EXPRESS schema, for example `Circle extends Conic extends Curve`. |
| `step.build` | Conversion | Turns the records of `step.p21` into entities of `step.model`. |
| `geom` | Mathematics | Value types for vectors, points, and frames (`Vec3`, `Frame3`). These are not STEP entities. |
| `render` | Projection | Turns the edges of a model into polylines, finds the silhouette lines of its faces for a viewing direction, and projects both onto the screen. It does not depend on AWT or Swing. |
| `dataset` | Dataset metadata | Reads the metadata of the OrlaMechCAD-Nano dataset that the viewer is checked against: the camera of each rendering (`views/index.json`). It does not depend on the other packages. |
| `ui` | User interface | The Swing window that draws the projected polylines, the entry point `ViewerMain`, and the tool for the visual check. |

```
geometry.step ──[Part21Reader]──▶ Part21File (records) ──[ModelBuilder + EntityFactory]──▶ StepModel (entities)
StepModel ──[EdgeTessellator, Silhouettes]──▶ Wireframe (polylines; silhouettes per direction) ──[Projection]──▶ WireframePanel (screen)
```

The two layers are kept separate for two reasons:

- The parser does not need to know which entity types exist.
- The model does not need to know the file syntax.

New entity types can therefore be added to the model without changing the parser.

## 2. Package `geom`: mathematical value types

These are small immutable value classes that represent coordinates in calculations. A `CartesianPoint` is a STEP entity (it has an id and a name); a `Vec3` is just a value.

| Class | Overview |
| --- | --- |
| `Vec3` | Immutable 3D vector or point (`x`, `y`, `z`). Methods: `add`, `sub`, `scale`, `negate`, `dot`, `cross`, `length`, `distance`, `normalize`. |
| `Frame3` | An orthonormal, right-handed frame: origin plus axes `x`, `y`, `z`. `Frame3.of(origin, axis, refDirection)` builds one the way `AXIS2_PLACEMENT_3D` does (the reference direction is projected onto the plane normal to the axis). `toGlobal` and `toLocal` convert between local and global coordinates. `Axis2Placement3D` produces one. |

A 2D vector type (`Vec2`) is not needed so far: the projection returns screen coordinates as `double[]` (section 6).

## 3. Package `step.p21`: syntax layer

`step.p21` reads a Part 21 file into a `Part21File`: the `Header` plus one untyped record per instance (`SimpleRecord` or `ComplexRecord`), whose parameters are `Parameter` objects. The main classes are `Part21Reader`, `Lexer`, `Part21File`, `InstanceRecord`, and `Parameter`.

The class diagram and the description of each class are in **[static-structure-p21.md](static-structure-p21.md)**.

## 4. Package `step.model`: entity classes

`step.model` holds the typed entity classes. Their inheritance follows the STEP EXPRESS schema under a Java root class `StepEntity`. There are two main branches:

- **geometry:** `CartesianPoint`, `Direction`, `Axis2Placement3D`, `Curve` (`Line`, `Circle`, B-splines, …), `Surface` (`Plane`, `CylindricalSurface`, …), and `ManifoldSolidBrep`;
- **topology:** `VertexPoint`, `EdgeCurve`, `OrientedEdge`, `EdgeLoop`, `FaceBound`, `AdvancedFace`, and `ClosedShell`. They form a Composite.

Operations over the model are added through `EntityVisitor`.

The class hierarchy and the description of each class are in **[static-structure-model.md](static-structure-model.md)**.

## 5. Package `step.build`: from records to entities

### 5.1 Classes

| Class | Overview |
| --- | --- |
| `ModelBuilder` | Builds a `StepModel` from a `Part21File`. It finds each `ADVANCED_BREP_SHAPE_REPRESENTATION` and builds the entities reachable from it. References are resolved on demand: `resolve(id, expected)` builds the referenced entity the first time and caches it. Forward references therefore need no special handling, and an instance that is shared (e.g. a vertex used by several edges) becomes one Java object. Builders call it through three helpers: `require` (the reference must not be skipped), `optional` (it may be skipped; the result is then `null`), and `resolveList` (skipped elements are left out). |
| `EntityFactory` | **Factory.** Maps a STEP type name (`"CIRCLE"`) to an `EntityBuilder`, through a registry `Map<String, EntityBuilder>`. `EntityFactory.standard()` returns a factory with the builders of all supported types. Complex instances are looked up by the sorted set of their type names (see 5.3). Unknown types go to the policy of FR-1.5. |
| `EntityBuilder` (interface) | `StepEntity build(InstanceRecord r, ModelBuilder ctx)`. There is one implementation per entity type, written as an anonymous inner class, in the classic style of NFR-1 (no lambdas). Each builder reads the parameters in the order of the STEP attributes, and calls `ctx.resolve(...)` for references. |
| `SkipPolicy` | Decides what happens to types that have no builder: skip silently (the pcurve-related types of FR-1.5, listed in `PCURVE_TYPES`), or skip and record a warning. Only instances that the builder reaches from the shape representation are checked. Product-structure instances are never reached and cause no warnings, and the `contextOfItems` reference is not followed. |
| `StepModel` | The result: the `ManifoldSolidBrep`(s), a map from id to entity, the `Header`, and the list of warnings. |
| `Part21Exception` / `ModelBuildException` | Errors in syntax, and errors in content (e.g. a reference to an instance that does not exist, or a parameter of the wrong kind). |

### 5.2 Skipped geometry

When an instance is skipped, `resolve` returns `null`. Where that is allowed depends on the attribute:

- **The curve of an edge and the surface of a face** are resolved with `optional`. An edge whose curve type is not supported is kept with a `null` curve, so that the topology stays complete and the edge can still be drawn as a straight placeholder between its vertices. A face is kept with a `null` surface in the same way.
- **A `SURFACE_CURVE` or `SEAM_CURVE`** whose 3D curve is skipped is skipped as well (its builder returns `null`), so the edge above it has no curve.
- **List elements** (faces of a shell, bounds of a face, edges of a loop) are resolved with `resolveList`, and skipped elements are left out.
- **Any other reference** (e.g. the point of a vertex, or the placement of a circle) is resolved with `require`. If it is skipped, building stops with `ModelBuildException`.

The warning for a skipped instance is recorded once, by `ModelBuilder` as `SkipPolicy.warns` decides, when the instance is first reached. For example, a file with one unsupported `ELLIPSE` gives exactly one warning, however many references lead to it.

### 5.3 Complex instances

The dataset contains three kinds of complex instance:

| Type names in the complex instance | Handling |
| --- | --- |
| `B_SPLINE_CURVE`, `B_SPLINE_CURVE_WITH_KNOTS`, `RATIONAL_B_SPLINE_CURVE`, … | Built as a `RationalBSplineCurveWithKnots`. The builder takes the control points and the degree from the `B_SPLINE_CURVE` part, the knots from the `B_SPLINE_CURVE_WITH_KNOTS` part, and the weights from the `RATIONAL_B_SPLINE_CURVE` part. |
| `GEOMETRIC_REPRESENTATION_CONTEXT`, `GLOBAL_UNIT_ASSIGNED_CONTEXT`, … and `…PARAMETRIC_REPRESENTATION_CONTEXT` | Skipped. The first is the 3D context (not modeled); the second belongs to pcurves. |
| `NAMED_UNIT`, `SI_UNIT`, `LENGTH_UNIT` / `PLANE_ANGLE_UNIT` / `SOLID_ANGLE_UNIT` | Skipped (units are assumed: mm and radian). |

## 6. Package `render`: from edges to the screen

| Class | Overview |
| --- | --- |
| `EdgeTessellator` | Turns an `EdgeCurve` into a `Polyline` over its parameter range (`EdgeCurve.parameterRange()`). A straight curve (`Curve.isStraight()`) gives one segment. A periodic curve gives 64 segments per full turn, and proportionally fewer for an arc (FR-2.4; the number is fixed for now). An edge without a supported curve gives a straight placeholder segment. The first and last points are the vertices themselves, so the polylines of adjacent edges meet exactly. |
| `Polyline` | The points of one edge, from its start to its end, and whether it is a placeholder; or a silhouette line of a face (`Polyline.silhouette`, with `getFace()` instead of `getEdge()`). |
| `Silhouettes` | The silhouette lines of the faces of a model: where a face turns away from the viewer, so that its outline shows although no edge lies there (the side of a cylinder). Prepared once per model: each face with a surface, and its boundary tessellated and mapped to the surface parameters (u, v). `lines(toViewer)` takes the candidate rulings from `Surface.silhouetteRulings` and trims each by the face, with the even-odd rule on the heights v where the boundary crosses it. A piece lying on a boundary edge (a straight edge or a seam on the ruling) is left out, since the edge is drawn there. The details are in `.steering/2026-12-06-2_silhouettes.md` §3. |
| `Wireframe` | The polylines of all distinct edges of a `StepModel` (found with `collect(EdgeCurve.class)`, so a shared edge is tessellated once), and its `Silhouettes`: `silhouettes(toViewer)` gives the silhouette lines for a direction. |
| `ViewDirection` (enum) | `ISOMETRIC`, `POS_X`, `NEG_X`, `POS_Y`, `NEG_Y`, `POS_Z`, `NEG_Z`. Each value gives the model directions that point right and up on the screen. The six axis views use the same screen axes as the dataset's renderings in `parts/<id>/views/`. The isometric view looks from (1, 1, 1) with z up; the dataset's isometric rendering is taken along each part's bounding-box axes instead, so the two differ. |
| `Projection` (interface) | Maps a point to pixel coordinates, with y pointing down, and gives the direction toward the viewer (`toViewer()`), for which the silhouettes are found. |
| `OrthographicProjection` | A `Projection` for a `ViewDirection`: it maps a point to view coordinates (u, v) along the view's right and up axes, then to pixels. `fit(...)` chooses the scale and center so that a set of points fills a given area. The viewer uses it. |
| `Adjustment` | A small rigid motion of the model: a rotation about the vertical line (parallel to z) through a pivot, then a translation along x, y, z. `after(projection, pivot)` gives a `Projection` that moves each point first (a decorator); its `toViewer()` is the base direction turned back by the rotation. The visual check uses it to line the wireframe up with the image by hand. |
| `CameraProjection` | A `Projection` given by a camera: a 4×4 view matrix, a 4×4 orthographic projection matrix, and an image size, as the dataset records them for each rendering. A wireframe drawn with it lies on the dataset image within one pixel. `placed(w, h)` gives the same projection for the image scaled to fit an area and centered in it. The visual check uses it. |

The views of `ViewDirection` are the views along the body frame of the STEP file. The FRONT / TOP / RIGHT views of the drawing sheet (FR-2.2) need the alignment of FR-2.5, which is not implemented yet.

## 7. Package `ui`: the window

| Class | Overview |
| --- | --- |
| `WireframePanel` | A `JPanel` that draws a `Wireframe` in one `ViewDirection`, scaled to fit: its edges, and its silhouette lines for the projection's direction, drawn like edges. Placeholder edges are drawn dashed in orange. If a `CameraProjection` is set, it draws with that camera instead, placed as `ImagePanel` places the image. |
| `ViewerMain` | The entry point: `java -cp target/classes ui.ViewerMain <geometry.step> [--export <dir>]`. It reads and builds the model, prints the warnings to standard error, and opens a window with one button per view. With `--export`, it writes one PNG per view instead, without opening a window. |
| `VisualCheckMain` | A tool for the visual check: `java -cp target/classes ui.VisualCheckMain <parts-dir> <result.csv> [part-id ...]`. For each part and view, it shows the dataset's rendering with the wireframe drawn over it, next to the rendering alone, and the user marks the pair pass or fail, with a comment. The image and its camera are found in `views/index.json` by the view's role (`isometric`, `positive_x`, …), and the wireframe is drawn with that camera, so it has the image's direction, scale, and position. After the last pair, the tool shows the totals and exits. If the two do not quite agree, four sliders move the model (an `Adjustment`: along x, y, z, and about the vertical line through the center of its bounding box), and the motion is recorded with the result. |
| `CheckLog` | The results of the visual check, saved as CSV (`part,view,result,comment,dx_mm,dy_mm,dz_mm,rz_deg`) after every change. Files with only the first four columns (the first version) are still read. When the tool is started again with the same file, it shows the earlier results and resumes at the first pair without one. |
| `ImagePanel` | A `JPanel` that shows an image scaled to fit, keeping its aspect ratio, optionally with a wireframe drawn over it with the image's camera. |

The package `dataset` has three classes: `Json`, a small JSON reader (the project has no library dependencies); `ViewIndex`, the records of one part's `views/index.json`; and `ViewRecord`, one rendering with its image file, view role, image size, and the two matrices.

## 8. Mapping to the design goals

| Goal | Where it is applied |
| --- | --- |
| Inheritance (NFR-3.1) | The `step.model` hierarchy follows the EXPRESS supertypes. Shared attributes live in the abstract classes: `position` in `Conic` / `ElementarySurface`, and the control points in `BSplineCurve`. |
| Polymorphism (NFR-3.2) | `Curve.evaluate` / `parameterOf` / `isStraight` / `isPeriodic`, `Surface.evaluate` / `normal` / `distanceTo` / `parameterOf` / `silhouetteRulings`, `Edge.start` / `end`, `Vertex.point`, `TopologicalRepresentationItem.children`, and `Parameter.asXxx`. Callers never test the concrete type: `EdgeTessellator`, for example, handles lines, circles, and wrapped curves without knowing their classes, and `Silhouettes` handles planes and cylinders alike. |
| Factory | `EntityFactory` and the `EntityBuilder` registry. |
| Composite | The topology tree, through `children()`, and `collect(type)` on top of it. |
| Visitor | `EntityVisitor` / `accept`. |
| Delegation / Decorator-like wrapping | `SurfaceCurve` forwards to its 3D curve. |
| Package separation (NFR-3.4) | Dependencies go in one direction only: `ui` → `render` → `step.build` → `step.p21` and `step.model`, and `step.model` → `geom`; `ui` also uses `dataset`, which uses no other package. `step.p21` and `step.model` do not depend on each other, and only `ui` uses AWT and Swing. |
