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
| `render` | Projection | Turns the edges of a model into polylines, finds the silhouette lines of its faces for a viewing direction, splits both into visible and hidden pieces, and projects them onto the screen. It does not depend on AWT or Swing. |
| `dataset` | Dataset metadata | Reads the metadata of the OrlaMechCAD-Nano dataset that the viewer is checked against: the camera of each rendering (`views/index.json`), and the drawing of each part (`source_context.json`). It does not depend on the other packages. |
| `ui` | User interface | The Swing window that draws the projected polylines, the entry point `ViewerMain`, and the tool for the visual check. |

```
geometry.step ──[Part21Reader]──▶ Part21File (records) ──[ModelBuilder + EntityFactory]──▶ StepModel (entities)
StepModel ──[EdgeTessellator, FaceDomain]──▶ Wireframe (polylines; per direction: silhouettes, and pieces from HiddenLines) ──[Projection]──▶ WireframePanel (screen)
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
| `SkipPolicy` | Decides what happens to types that have no builder: skip silently (the pcurve-related types of FR-1.5, listed in `PCURVE_TYPES`), or skip and record a warning. (An instance of a supported type whose values cannot make an entity, such as a B-spline whose knots do not fit its control points, is skipped with a warning by its builder, which returns `null`.) Only instances that the builder reaches from the shape representation are checked. Product-structure instances are never reached and cause no warnings, and the `contextOfItems` reference is not followed. |
| `StepModel` | The result: the `ManifoldSolidBrep`(s), a map from id to entity, the `Header`, and the list of warnings. |
| `Part21Exception` / `ModelBuildException` | Errors in syntax, and errors in content (e.g. a reference to an instance that does not exist, or a parameter of the wrong kind). |

### 5.2 Skipped geometry

When an instance is skipped, `resolve` returns `null`. Where that is allowed depends on the attribute:

- **The curve of an edge and the surface of a face** are resolved with `optional`. An edge whose curve type is not supported is kept with a `null` curve, so that the topology stays complete and the edge can still be drawn as a straight placeholder between its vertices. A face is kept with a `null` surface in the same way.
- **A `SURFACE_CURVE` or `SEAM_CURVE`** whose 3D curve is skipped is skipped as well (its builder returns `null`), so the edge above it has no curve.
- **List elements** (faces of a shell, bounds of a face, edges of a loop) are resolved with `resolveList`, and skipped elements are left out.
- **Any other reference** (e.g. the point of a vertex, or the placement of a circle) is resolved with `require`. If it is skipped, building stops with `ModelBuildException`.

The warning for a skipped instance is recorded once, by `ModelBuilder` as `SkipPolicy.warns` decides, when the instance is first reached. For example, a file with one unsupported `HYPERBOLA` gives exactly one warning, however many references lead to it.

### 5.3 Complex instances

The dataset contains three kinds of complex instance:

| Type names in the complex instance | Handling |
| --- | --- |
| `B_SPLINE_CURVE`, `B_SPLINE_CURVE_WITH_KNOTS`, `RATIONAL_B_SPLINE_CURVE`, … | Built as a `RationalBSplineCurveWithKnots`. The builder takes the control points and the degree from the `B_SPLINE_CURVE` part, the knots from the `B_SPLINE_CURVE_WITH_KNOTS` part, and the weights from the `RATIONAL_B_SPLINE_CURVE` part, and the name from the `REPRESENTATION_ITEM` part. Its key is that of the type names found in the dataset (`BOUNDED_CURVE`, `B_SPLINE_CURVE`, `B_SPLINE_CURVE_WITH_KNOTS`, `CURVE`, `GEOMETRIC_REPRESENTATION_ITEM`, `RATIONAL_B_SPLINE_CURVE`, `REPRESENTATION_ITEM`). |
| `GEOMETRIC_REPRESENTATION_CONTEXT`, `GLOBAL_UNIT_ASSIGNED_CONTEXT`, … and `…PARAMETRIC_REPRESENTATION_CONTEXT` | Skipped. The first is the 3D context (not modeled); the second belongs to pcurves. |
| `NAMED_UNIT`, `SI_UNIT`, `LENGTH_UNIT` / `PLANE_ANGLE_UNIT` / `SOLID_ANGLE_UNIT` | Skipped (units are assumed: mm and radian). |

## 6. Package `render`: from edges to the screen

| Class | Overview |
| --- | --- |
| `EdgeTessellator` | Turns an `EdgeCurve` into a `Polyline` over its parameter range (`EdgeCurve.parameterRange()`). A straight curve (`Curve.isStraight()`) gives one segment. A periodic curve (circle, ellipse) gives 64 segments per full turn, and proportionally fewer for an arc (FR-2.4; the number is fixed for now). Any other curve (a B-spline) is taken piece by piece between its `Curve.breaks()` (the knots): exactly at the breaks if it is piecewise straight (degree 1), or with max(2, ⌈64 / pieces⌉) equal steps per piece otherwise. An edge without a supported curve gives a straight placeholder segment. The first and last points are the vertices themselves, so the polylines of adjacent edges meet exactly. |
| `Polyline` | The points of one edge, from its start to its end, and whether it is a placeholder; or a silhouette line of a face (`Polyline.silhouette`, with `getFace()` instead of `getEdge()`). |
| `FaceDomain` | The boundary of one face with a surface, tessellated once and mapped to the surface parameters (u, v). `crossings(u)` gives the heights v where the boundary crosses a line of constant u (with a half-open rule, and u wrapped for a periodic surface), and `contains(q, tolerance)` whether a point of the surface lies on the face: within the tolerance of the boundary, or an odd number of crossings above it (the even-odd rule). It also gives the bounding box of the boundary, and the largest gap between a tessellated edge and its curve (`maxSag()`). `allOf(model, tessellator)` prepares all faces of a model. |
| `Silhouettes` | The silhouette lines of the faces of a model: where a face turns away from the viewer, so that its outline shows although no edge lies there (the side of a cylinder). It is prepared from the `FaceDomain`s of the model. `lines(toViewer)` takes the candidate rulings from `Surface.silhouetteRulings` and trims each by the face, with the even-odd rule on the heights v where the boundary crosses it. A piece lying on a boundary edge (a straight edge or a seam on the ruling) is left out, since the edge is drawn there. The details are in `.steering/2026-12-06-2_silhouettes.md` §3. |
| `HiddenLines` | Splits lines into visible and hidden pieces for a viewing direction (FR-3.2): `classify(lines, toViewer)`. Each line is cut where its projection crosses another line or meets the end of one, since only there can the number of faces in front of it change; then, for each piece, a ray from its middle (moved onto the edge's curve) toward the viewer is tested against every face, with `Surface.intersect` and `FaceDomain.contains`. One tolerance, a length, is used throughout: the larger of 1e-6 of the model's diagonal and twice the largest tessellation gap. Hits closer to each other along the ray than four tolerances count once, as one crossing through an edge shared by two faces. If the middle lies within the tolerance of a face's surface, the hit on that surface nearest to it is the point itself and does not count, however far along the ray an imprecise edge and a grazing ray put it. The details are in `.steering/2026-12-07-0_hidden-lines.md` §3, `.steering/2026-12-07-1_free-rotation.md` §6.2, and `.steering/2026-12-07-2_bspline-ellipse.md` §6.2. |
| `LinePiece` | A piece of a line in one view: its points, the line it comes from (`getLine()`, which gives the edge or the face), and its occluder count, the number of faces in front of it. `isVisible()` is a count of 0. |
| `Wireframe` | The polylines of all distinct edges of a `StepModel` (found with `collect(EdgeCurve.class)`, so a shared edge is tessellated once), its `Silhouettes`, and its `HiddenLines`: `silhouettes(toViewer)` gives the silhouette lines for a direction, `lines(toViewer)` the edges and silhouette lines unclassified, and `pieces(toViewer)` the pieces of the edges and silhouette lines, visible and hidden. The pieces of the last direction are kept, so that drawing the same view again does not compute them again. `center()` and `radius()` give the bounding box's center and half its diagonal. |
| `ViewAxes` | The screen axes of a view in any direction: `right` and `up`, orthonormal, in model coordinates; the viewer looks along `-(right × up)`. Immutable: `rotated(axis, angle)` (Rodrigues' formula) and `turned(h, v)` (the rotation of a mouse drag, which turns the solid with the mouse) return new axes, made orthonormal again. |
| `ViewDirection` (enum) | `ISOMETRIC`, `POS_X`, `NEG_X`, `POS_Y`, `NEG_Y`, `POS_Z`, `NEG_Z`: the fixed views, as constants of `ViewAxes` (`getAxes()`). Each value gives the model directions that point right and up on the screen. The six axis views use the same screen axes as the dataset's renderings in `parts/<id>/views/`. The isometric view looks from (1, 1, 1) with z up; the dataset's isometric rendering is taken along each part's bounding-box axes instead, so the two differ. |
| `Projection` (interface) | Maps a point to pixel coordinates, with y pointing down, and gives the direction toward the viewer (`toViewer()`), for which the silhouettes are found. |
| `OrthographicProjection` | A `Projection` for a `ViewAxes` (or a `ViewDirection`): it maps a point to view coordinates (u, v) along the view's right and up axes, then to pixels. `fit(...)` chooses the scale and center so that a set of points fills a given area; `fitSphere(...)` makes a sphere fill it, so that the scale does not depend on the direction. The viewer uses it. |
| `Adjustment` | A small rigid motion of the model: a rotation about the vertical line (parallel to z) through a pivot, then a translation along x, y, z. `after(projection, pivot)` gives a `Projection` that moves each point first (a decorator); its `toViewer()` is the base direction turned back by the rotation. The visual check used it to line the wireframe up with the image by hand (no longer: see `VisualCheckMain`); `WireframePanel` still accepts one. |
| `CameraProjection` | A `Projection` given by a camera: a 4×4 view matrix, a 4×4 orthographic projection matrix, and an image size, as the dataset records them for each rendering. A wireframe drawn with it lies on the dataset image within one pixel. `placed(w, h)` gives the same projection for the image scaled to fit an area and centered in it. `getAxes()` gives the camera's screen axes, the first two rows of the view matrix; the tests use it to check that a `ViewAxes` reproduces each rendering, including the dataset's isometric one. The visual check uses it. |

The views of `ViewDirection` are the views along the body frame of the STEP file. The FRONT / TOP / RIGHT views of the drawing sheet (FR-2.2) need the alignment of FR-2.5, which is not implemented yet.

## 7. Package `ui`: the window

| Class | Overview |
| --- | --- |
| `WireframePanel` | A `JPanel` that draws a `Wireframe` in one `ViewDirection`, or in any direction (`ViewAxes`) after a mouse drag has turned the solid, scaled so that the bounding sphere fits (`fitSphere`) and the solid keeps its size when the view changes; a turned view has the label `Free (x, y, z)` (the direction toward the viewer), and is reported to `ChangeListener`s. It draws the pieces of its edges and silhouette lines for the projection's direction, the visible ones thick and solid (2.4 px), the hidden ones thin and dashed (1.2 px), and lighter if two or more faces are in front. Hidden pieces are drawn first, so that one exactly behind a visible piece does not show; they can be hidden (`setHiddenLinesShown`). Beside the middle of each piece, its occluder count can be written in small figures (`setCountsShown`): on one side of visible pieces and on the other of hidden ones, so that a hidden piece behind a visible one does not put its figure on the same spot. Placeholder edges are drawn dashed in orange. If classifying the lines of the last view took longer than 50 ms (the chain sprocket), the lines are drawn unclassified, all solid, while the mouse is dragged, and classified again when it is released (`paintUnclassified`). If a `CameraProjection` is set, it draws with that camera instead, placed as `ImagePanel` places the image. |
| `ViewerMain` | The entry point: `java -cp target/classes ui.ViewerMain <geometry.step> [--export <dir>]`. It reads and builds the model, prints the warnings to standard error, and opens a window with one button per view (no button is selected after the view is turned with the mouse), and check boxes that show or hide the hidden lines and the occluder counts. With `--export`, it writes one PNG per view instead, with the hidden lines, without opening a window. |
| `VisualCheckMain` | A tool for the visual check: `java -cp target/classes ui.VisualCheckMain <parts-dir> <result.csv> [part-id ...]`. For each part and view, it shows the viewer's wireframe (a `WireframePanel`) next to a reference (an `ImagePanel`), and the user marks the pair pass or fail, with a comment. The wireframe is drawn with the camera of the dataset's rendering of the view, found in `views/index.json` by the view's role (`isometric`, `positive_x`, …), so it has the rendering's direction, scale, and position. A tool bar above the reference chooses the dataset's rendering of any of the seven views, or the part's drawing sheet; each page starts with the rendering of its own view, whose button is in bold, and a button opens the sheet at full size in a window of its own. A check box, on by default, writes the occluder counts beside the pieces. After the last pair, the tool shows the totals and exits. (Earlier versions drew the wireframe over the rendering, with sliders that moved the model by an `Adjustment`; the adjustments they recorded are kept in the CSV file.) |
| `CheckLog` | The results of the visual check, saved as CSV (`part,view,result,comment,dx_mm,dy_mm,dz_mm,rz_deg`) after every change. The adjustment columns hold the adjustments of the earlier versions of the tool, and 0 for new results. Files with only the first four columns (the first version) are still read. When the tool is started again with the same file, it shows the earlier results and resumes at the first pair without one. |
| `ImagePanel` | A `JPanel` that shows an image scaled to fit, keeping its aspect ratio and centered, as `CameraProjection.placed` places the image of a camera. |

The package `dataset` has four classes: `Json`, a small JSON reader (the project has no library dependencies); `ViewIndex`, the records of one part's `views/index.json`; `ViewRecord`, one rendering with its image file, view role, image size, and the two matrices; and `SourceContext`, the id of the part's drawing in `source_context.json`, from which it finds the preview of the drawing sheet (`drawings/<id>/views/view_001.png`).

## 8. Mapping to the design goals

| Goal | Where it is applied |
| --- | --- |
| Inheritance (NFR-3.1) | The `step.model` hierarchy follows the EXPRESS supertypes. Shared attributes live in the abstract classes: `position` in `Conic` / `ElementarySurface`, and the control points in `BSplineCurve`. |
| Polymorphism (NFR-3.2) | `Curve.evaluate` / `parameterOf` / `isStraight` / `isPeriodic` / `breaks` / `isPiecewiseStraight` / `parameterBounds`, `Surface.evaluate` / `normal` / `distanceTo` / `parameterOf` / `silhouetteRulings` / `intersect`, `Edge.start` / `end`, `Vertex.point`, `TopologicalRepresentationItem.children`, and `Parameter.asXxx`. Callers never test the concrete type: `EdgeTessellator`, for example, handles lines, circles, ellipses, B-splines, and wrapped curves without knowing their classes, and `Silhouettes` and `HiddenLines` handle planes and cylinders alike. |
| Factory | `EntityFactory` and the `EntityBuilder` registry. |
| Composite | The topology tree, through `children()`, and `collect(type)` on top of it. |
| Visitor | `EntityVisitor` / `accept`. |
| Delegation / Decorator-like wrapping | `SurfaceCurve` forwards to its 3D curve. |
| Package separation (NFR-3.4) | Dependencies go in one direction only: `ui` → `render` → `step.build` → `step.p21` and `step.model`, and `step.model` → `geom`; `ui` also uses `dataset`, which uses no other package. `step.p21` and `step.model` do not depend on each other, and only `ui` uses AWT and Swing. |
