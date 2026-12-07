# Task: B-spline and ellipse edges

Until now, an edge whose curve is a B-spline or an ellipse has no `Curve` in the model, and is drawn as a straight dashed placeholder in orange. In the dataset, 225 of the 877 edges are such placeholders: 171 non-rational B-splines, 52 rational B-splines, and 2 ellipses, in 8 of the 14 parts. This stage adds these curves, so that every edge of the dataset is drawn along its true curve, and takes part in the face boundaries, the silhouettes, and the hidden lines.

References:

- `docs/requirements.md`: FR-1.2 (complex instances), FR-1.3 (curves), FR-2.4, NFR-3.1, NFR-3.2.
- `docs/static-structure-model.md` §3 (the planned classes `Ellipse`, `BSplineCurve`, `BSplineCurveWithKnots`, and `RationalBSplineCurveWithKnots`).
- `.steering/2026-12-05-0_survey.md` §4.1 (the curves of the dataset).
- `.steering/2026-12-07-0_hidden-lines.md` §3.3 and §6.2 (the middle of a piece moved onto the curve).

## 1. Goal

- Build `ELLIPSE`, `B_SPLINE_CURVE_WITH_KNOTS`, and the rational B-spline complex instance into `Curve` objects, with `evaluate` and `parameterOf`.
- Tessellate them along their true shape: a B-spline of degree 1 exactly, and the others closely enough that the tolerance of the hidden lines does not grow much.
- No placeholder is left in any of the 14 parts, and every new edge lies on its vertices and on the supported surfaces of its faces (the criterion of the tests, §4.1).
- The parts with these curves look like the dataset's renderings and drawings in the visual check (§4.3).

## 2. Scope

In scope:

- The curves found in the edges of the dataset (`.steering/2026-12-05-0_survey.md` §4.1, checked again for this note):

  | Curve | Edges | Parts | Degree (edges) | Knots |
  | --- | -: | -: | --- | --- |
  | `B_SPLINE_CURVE_WITH_KNOTS` | 171 | 7 | 1 (70), 3 (84), 5 (11), 8 (6) | clamped (end multiplicity degree + 1) |
  | Rational B-spline (complex instance) | 52 | 1 (chain sprocket) | 2 | clamped, `PIECEWISE_BEZIER_KNOTS` |
  | `ELLIPSE` | 2 | 1 (notched mounting plate) | — | — |

  None of the B-spline edges is closed (all have two distinct vertices), and all have `same_sense` true. The `curve_form`, `closed_curve`, and `self_intersect` attributes are read but not used.
- The same curves wrapped in `SURFACE_CURVE` / `SEAM_CURVE`, which delegate to them already.
- Both senses of an edge (`same_sense` false), and unclamped knot vectors, which the dataset does not have, are handled by the general algorithms below; they are covered by unit tests only.

Out of scope:

- B-spline curves in the pcurves (2D, in the faces' parameter space). They are still skipped silently (FR-1.5).
- Conical and toroidal surfaces. Their faces still hide nothing and have no silhouettes. Many B-spline edges bound such faces; these edges are drawn, and classified by the faces that are supported (next stage: cones).
- Periodic or closed B-splines (`closed_curve` true with an edge from a vertex to itself). If one occurs, the edge is drawn over the curve's range from start to end, like an open one.
- `B_SPLINE_CURVE` with other knot forms (`BEZIER_CURVE`, `UNIFORM_CURVE`, `QUASI_UNIFORM_CURVE`): not in the dataset. They stay unsupported and skipped with a warning.
- Adapting the tessellation to the screen (a finer step when zoomed in).

## 3. Design

### 3.1 Classes

As planned in `docs/static-structure-model.md` §3:

| Class | STEP entity | Change |
| --- | --- | --- |
| `step.model.Ellipse` (new) | `ELLIPSE` | Extends `Conic`. C(t) = c + a cos t · x + b sin t · y. `parameterOf(p)`: with (x, y) the local coordinates of p, t = atan2(y / b, x / a), in [0, 2π). Periodic, like `Circle`. |
| `step.model.BSplineCurve` (new, abstract) | `B_SPLINE_CURVE` | Holds the degree, the control points (`CartesianPoint`), and the three other attributes. |
| `step.model.BSplineCurveWithKnots` (new) | `B_SPLINE_CURVE_WITH_KNOTS` | Holds the knots and their multiplicities, and the knot spec. Expands them into the knot vector U. `evaluate` uses de Boor's algorithm (§3.2); `parameterOf` searches the closest point (§3.3). The parameter range is [u_p, u_{m−p}] (m + 1 knots, degree p). |
| `step.model.RationalBSplineCurveWithKnots` (new) | complex instance with `RATIONAL_B_SPLINE_CURVE` | Adds the weights. Evaluates in homogeneous coordinates (w x, w y, w z, w) and divides by w. |
| `step.model.Curve` | — | New: `double[] breaks()`, the parameters where the curve's pieces meet (the distinct inner knots of a B-spline; none by default), and `boolean isPiecewiseStraight()` (a B-spline of degree 1; also true for a straight curve). |
| `step.build.EntityFactory` | — | Registers `ELLIPSE`, `B_SPLINE_CURVE_WITH_KNOTS`, and the key of the complex instance (`B_SPLINE_CURVE+B_SPLINE_CURVE_WITH_KNOTS+BOUNDED_CURVE+…+RATIONAL_B_SPLINE_CURVE+REPRESENTATION_ITEM`, the sorted type names, as `ComplexRecord.key()` gives them). The builder of the complex instance reads its parts with `ComplexRecord.part(typeName)`. |
| `step.build.SkipPolicy` | — | These types are no longer skipped. A B-spline that is malformed (fewer than p + 1 control points, knot multiplicities that do not sum to n + p + 2, decreasing knots, or weights that are not positive) is reported with a `ModelBuildException`, and the edge keeps no curve (placeholder), as for any unbuildable entity. |
| `render.EdgeTessellator` | — | Tessellates by pieces (§3.4). |
| `ui.WireframePanel` | — | Only if the measurement of §3.5 asks for it: leaves the hidden-line classification out while the mouse is dragged. |

`EdgeCurve.parameterRange()` needs no change: for a curve that is not periodic, it already takes the parameters of the two vertices, in the edge's sense.

### 3.2 Evaluation

De Boor's algorithm, with the knot vector U = (u_0, …, u_m) expanded from the multiplicities, and the n + 1 control points P_0 … P_n (m = n + p + 1):

1. Find the span k with u_k ≤ t < u_{k+1}, for t in [u_p, u_{m−p}); at t = u_{m−p}, take the last non-empty span. A t outside the range is clamped to it.
2. Start from d_j = P_{j+k−p}, j = 0 … p, and apply p rounds of the affine combinations of de Boor's algorithm.

For a rational curve, the same algorithm runs on the homogeneous points (w_i P_i, w_i), and the result is divided by its weight.

The degrees in the dataset are at most 8, so the cost is small (about p² / 2 combinations per point).

### 3.3 Closest point (`parameterOf`)

`parameterOf(p)` returns the parameter of the point of the curve closest to p. It is used for the two vertices of each edge (`EdgeCurve.parameterRange()`), once per edge when the model is built, and by tests.

1. Sample each non-empty knot span at 8 equal steps, and take the sample nearest to p.
2. Refine it by golden-section search of the distance on the two steps around it, down to 1e-12 of the parameter range.
3. If p is within 1e-9 of the diagonal of the control points' bounding box from an end of the curve, return that end exactly, so that a vertex at the end of a clamped curve gets the end of the range.

Golden-section search needs no derivatives; Newton's method would converge faster but needs the curve's derivative, which no other code uses. The distance is unimodal near a point that lies on the curve, which is the only case that matters (the vertices lie on their curves; §4.1 checks it).

### 3.4 Tessellation

`EdgeTessellator` now takes a curve by pieces, between the breaks of the curve (`breaks()`) that lie inside the edge's parameter range:

| Curve | Points |
| --- | --- |
| Straight (`isStraight()`) | The two vertices, as now. |
| Periodic (circle, ellipse) | `segmentsPerTurn` per full turn, as now. An ellipse is sampled at equal steps of t, which is fine for the two in the dataset (a/b about 1.1). |
| Piecewise straight (B-spline of degree 1) | The vertices and the breaks: the polyline is the curve itself. |
| Other curves (B-splines of degree 2 or more) | Each piece is split into equal parameter steps, max(2, ⌈`segmentsPerTurn` / pieces⌉) of them, so that a curve has at least `segmentsPerTurn` segments, and each piece at least 2. |

The first and last points are still the edge's vertices.

The tolerance of the hidden lines is twice the largest gap between a tessellated edge and its curve (`FaceDomain.maxSag()`, estimated from the turning angles). A coarse B-spline tessellation could raise it for the whole model. The tolerance of each part before and after this stage is measured and recorded in §6; if one grows by more than a factor of 2, the step of §3.4 is refined (e.g. by the turning angle) before the stage is closed.

### 3.5 Speed of the hidden lines

`HiddenLines` moves the middle of each piece onto the edge's curve, as `curve.evaluate(curve.parameterOf(m))` (`2026-12-07-0_hidden-lines.md` §6.2). This stays as it is: for a B-spline, `parameterOf` is the search of §3.3, which then runs once for every piece of a B-spline edge in every view.

Its cost is estimated at about 8 evaluations per knot span and 60 steps of the golden-section search, i.e. a few hundred evaluations of de Boor's algorithm per piece. The chain sprocket, with 137 B-spline edges, may take noticeably longer per direction than the 9.9 ms of the slowest part so far (`2026-12-07-1_free-rotation.md` §6.1).

So the time per direction is measured (`DatasetHiddenLinesTest`, §4.1), and:

- if the slowest part stays under about 50 ms per direction, nothing more is done;
- otherwise, the fallback of `2026-12-07-1_free-rotation.md` §3.5 is implemented: while the mouse is dragged, `WireframePanel` draws the lines without classifying them (every edge and silhouette line drawn as visible, without counts), and it classifies them again when the mouse is released. The fixed views and the export are not affected.

A faster alternative, not chosen for now, is to keep the curve parameter of each point of a polyline, and to interpolate the parameter of a piece's middle instead of searching it. It changes `Polyline` and `HiddenLines`, and can be taken up later if the fallback is not enough.

## 4. Tests

### 4.1 Unit tests

The tests against the dataset are the criterion; the others check the algorithms where the dataset does not reach (§2).

- `EllipseTest`: `evaluate` at 0, π/2, π; `parameterOf` of evaluated points gives t back; the period is 2π.
- `BSplineCurveWithKnotsTest`:
  - The knot vector is expanded from the multiplicities, and the range is [u_p, u_{m−p}].
  - A clamped curve starts at its first control point and ends at its last.
  - A curve of degree 1 is the polyline of its control points, reached at the knots.
  - A cubic Bézier curve (one span, knots (0, 0, 0, 0, 1, 1, 1, 1)) agrees with the Bernstein form within 1e-12.
  - An unclamped curve is evaluated over [u_p, u_{m−p}].
  - `parameterOf(evaluate(t))` gives t back within 1e-9 for random t, including the two ends.
  - `breaks()` gives the distinct inner knots.
  - Malformed data is rejected (§3.1).
- `RationalBSplineCurveWithKnotsTest`: the full circle of `Part21ReaderTest` (#30: degree 2, 9 control points, weights 1 and √2 / 2) lies on its circle within 1e-12 at 100 parameters, and passes through its control points of weight 1.
- `SyntheticBuildTest`: the three entity types are built, also from a `SURFACE_CURVE`, and a malformed B-spline gives a placeholder edge and a warning.
- `EdgeTessellatorTest`: a degree-1 B-spline gives exactly its control points; a cubic gives at least `segmentsPerTurn` segments, with its first and last points at the vertices.
- `HiddenLinesTest`: all earlier tests pass unchanged.
- New synthetic solids (§4.2), with `SyntheticConsistencyTest`, and in `HiddenLinesTest`:
  - `cylinder-nurbs.step` gives the same visible and hidden pieces as `cylinder.step` from the directions of the earlier tests: its circles are written as rational B-splines.
  - `slanted-cylinder.step` from +X: the ellipse is split at the two silhouette lines into a visible half and a hidden half, as the circles of `cylinder.step` are.
- Dataset tests (the criterion):
  - `BasicModelConsistencyTest` (extended to all 14 parts, with the checks of `ModelConsistency`): in the 14 parts, no edge is a placeholder; every edge's curve passes through its two vertices within 1e-6 of the part's diagonal; and every point of each new edge's polyline lies on each adjacent face's surface, if it is a plane or a cylinder, within the hidden lines' tolerance.
  - `CameraAlignmentTest` still passes: the bounding box of the wireframe agrees with the rendering within one pixel. Placeholders did not change it; the true curves must not either.
  - `DatasetHiddenLinesTest` still passes, in the seven views and in random directions, within the time limits. The slowest direction of each part is compared with `2026-12-07-1_free-rotation.md` §6.1, and decides on the fallback of §3.5.
  - The hidden lines' tolerance of each part, before and after (§3.4), is printed and recorded.

### 4.2 New synthetic solids

Both are written by hand in the compact style, with comments, and generated from a script in the scratchpad if that is easier:

- `cylinder-nurbs.step`: `cylinder.step` (radius 5, height 10, on the Z axis) with its two circles written as rational B-splines of degree 2 (9 control points, weights 1 and √2 / 2, knots (0, 0, 0, ¼, ¼, ½, ½, ¾, ¾, 1, 1, 1)) in a complex instance, as in the sprocket.
- `slanted-cylinder.step`: a cylinder of radius 5 on the Z axis, cut at the bottom by z = 0 and at the top by the plane z = 10 + x / 2. The top face is a plane bounded by an ellipse with semi-axes 5 √(1 + ¼) and 5. The side face is bounded by the circle and the ellipse. The ellipse is the intersection of a cylinder and an inclined plane, as in the notched mounting plate.

### 4.3 Visual check

Four parts with B-spline or ellipse edges, 28 pairs, with `VisualCheckMain`, in a new CSV file:

| Part | Edges with the new curves | Faces |
| --- | --- | --- |
| Notched mounting plate | 2 ellipses | plane and cylinder only |
| Ribbed mounting plate | 8 B-splines | plane and cylinder only |
| Chain sprocket | 85 B-splines and 52 rational B-splines | also 4 cones |
| Slotted stepped shaft | 17 B-splines | also 5 cones |

A pair passes if:

- no orange placeholder is left, and the edges with the new curves follow the outlines of the dataset's rendering of the view;
- in the two plates, whose faces are all supported, the solid and dashed lines agree with the drawing sheet, as in `2026-12-07-0_hidden-lines.md` §4.3;
- in the sprocket and the shaft, the edges are judged, and the hidden lines only where no cone takes part (cones hide nothing yet; §2).

The sprocket's drawing uses other layer names and its sheet is A2 (`2026-12-05-0_survey.md`); it is compared by eye like the others.

## 5. Done criteria

- [x] The classes of §3.1 are implemented, with Javadoc.
- [x] The tests of §4.1 pass, with all earlier tests, and the dataset tests ran on the dataset (not skipped). (207 tests; §6.1.)
- [x] No placeholder is left in the 14 parts.
- [x] The tolerances before and after are recorded (§3.4). (Unchanged; §6.1.)
- [x] The visual check of §4.3 is done, and the result is recorded in §6. (21 of 28 pairs pass; the 7 failures are 1 fixed and re-checked, and 6 due to cones, which §2 leaves out; §6.3.)
- [x] `docs/static-structure.md`, `docs/static-structure-model.md` (the implemented classes), and `README.md` are updated.

## 6. Result

### 6.1 Implementation (2026-12-07)

- **Classes:** `Ellipse`, `BSplineCurve`, `BSplineCurveWithKnots`, and `RationalBSplineCurveWithKnots` are new. `Curve`, `SurfaceCurve`, `EdgeCurve`, `EntityFactory`, `EdgeTessellator`, `Wireframe`, and `WireframePanel` were changed (§3.1, §6.2).
- **Tests:** `mvn clean test` runs 207 tests, which all pass, none skipped (209 after the fixes of §6.2: one test for the closest-point search, and one for the self hit). There are 31 new tests:
  - 5 in `EllipseTest`, 11 in `BSplineCurveWithKnotsTest`, and 5 in `RationalBSplineCurveWithKnotsTest`;
  - 1 in `SurfaceCurveTest`, 4 in `SyntheticBuildTest`, 2 in `EdgeTessellatorTest`, and 2 in `HiddenLinesTest`;
  - 1 in `BasicModelConsistencyTest`.

  The new synthetic solids `cylinder-nurbs.step` and `slanted-cylinder.step` also pass `SyntheticConsistencyTest`.
- **Placeholders:** none is left in the 14 parts (225 before). In all of them, the vertices of every edge lie on its curve, and every edge lies on the planes and cylinders of its faces within the hidden lines' tolerance, at 17 points per edge (`BasicModelConsistencyTest.everyEdgeHasACurveOnItsFaces`).
- **Tolerances (§3.4):** the hidden lines' tolerance of each of the 14 parts is the same as before, from 0.0049 (hinge block) to 19.3 (hub), i.e. 0.8e-4 to 8.4e-4 of the parts' diagonals. The largest sag is still that of the circles; the B-splines' tessellation adds none larger.
- **Speed (§3.5):** the slowest of 20 random directions per part, before and after this stage (measured with the same program):

  | Part | B-spline edges | Pieces per direction, before → after | Slowest direction, before → after |
  | --- | -: | --- | --- |
  | Chain sprocket | 137 | 273 → 525 | 3.4 → 114–120 ms |
  | Recessed four-hole hub | 23 | 142 → 212 | 7.2 → 25–35 ms |
  | Stepped sleeve | 12 | 254 → 283 | 24.5 → 10–24 ms |
  | Stepped drilled shaft | 25 | 151 → 196 | 5.6 → 13–15 ms |
  | Slotted stepped shaft | 17 | 141 → 173 | 6.2 → 14 ms |
  | The other 9 parts | 0 to 8 | about the same | about the same, at most 6 ms |

  Only the chain sprocket is over 50 ms, so the fallback of §3.5 was implemented. Without the snapping of the piece's middle onto the curve, the sprocket takes 34.5 ms per direction, so about 80 ms of its 115 ms go into the closest-point search of §3.3. The alternative of §3.5 (interpolated parameters) would therefore bring it under 50 ms.
- **Images:** the chain sprocket and the notched mounting plate, exported and looked at, show the tooth profiles and the plate's arcs along their curves, with no orange placeholders. With simulated mouse events, the sprocket is drawn without dashed lines during a drag (each drawing in 6 to 10 ms) and with its hidden lines after the release (131 ms); the plate keeps its hidden lines during the drag.

### 6.2 Changes from the plan

- **A malformed curve gives a warning, not an exception** (§3.1 said `ModelBuildException`). A `ModelBuildException` stops the whole build, so the builders of the new types catch the `IllegalArgumentException` of the constructors, record the warning "#n TYPE: malformed, skipped: …", and return `null`. The edge then has no curve and is drawn as a placeholder, as the plan intended.
- **A closed edge on a B-spline covers the whole curve** (`Curve.parameterBounds()` and `EdgeCurve.parameterRange()`; §3.1 said `parameterRange` needed no change). Both ends of the curve are at the edge's vertex, so `parameterOf` gave the same parameter for both, and the edge had no length. The dataset has no such edge (§2), but `cylinder-nurbs.step` has two, like the full circles of `cylinder.step`.
- **`unsupported.step` uses a `HYPERBOLA`** instead of an `ELLIPSE` for its unsupported curve, since ellipses are now supported. Its tests and the example of `docs/static-structure.md` §5.2 were changed with it.
- **The fallback of §3.5 applies only to slow solids.** `WireframePanel` measures each classification, and draws the lines unclassified during a drag only if the last one took more than 50 ms (`SLOW_CLASSIFICATION_MILLIS`). So the other 13 parts keep their hidden lines while they turn.
- **The comparison of `cylinder-nurbs.step` with `cylinder.step`** compares the lengths of the visible and hidden parts of each circle and of the silhouettes, within 1 %, in four directions. It does not compare the pieces one by one: the B-spline's parameter is not the angle, so the polylines and the pieces' ends differ slightly.
- **The edges are checked on their faces at points of their curves** (17 per edge), not at the points of their polylines, so that the check does not depend on `render`.
- **A ray does not count the hit on the face that the point lies on** (`HiddenLines.selfHit`), found in the visual check (§6.3). The bottom edge #584 (a line) of the notched mounting plate lies 0.81 from its plane #1040, an imprecision of the data, and in the +Z view the ray from it is nearly parallel to that plane (the plane's normal has z ≈ 0.09). The ray's hit on its own plane was then at t = 9.08, beyond the tolerance 6.73, and the plane counted as an occluder: the bottom silhouette lines were dashed. Now, if the point lies within the tolerance of a face's surface, the hit with the smallest |t| on that surface is taken as the point itself and skipped, whatever its t. The re-check of the plate passed (§6.3). The test `HiddenLinesTest.aFaceDoesNotHideItsOwnImpreciseEdges` uses a new synthetic solid, `imprecise-cube.step`: `cube.step` with its bottom plane 5e-6 below its edges (0.29 of the tolerance), seen from the front, slightly below (the ray at sin θ ≈ 0.1 to the plane, so the hit is at 2.9 tolerances). Its four bottom edges must be visible; without the change, they get a count of 1.
- **The closest-point search stops at a few units in the last place** (`PARAMETER_ULPS` = 4 in `BSplineCurveWithKnots`), found after the visual check with a STEP file outside the dataset. The search stopped when its interval was shorter than 10⁻¹² of the range. A cubic of that file has the range [0.0235799, 0.0235827]: 10⁻¹² of its width is 2.8 × 10⁻¹⁸, below the spacing of doubles near 0.0236 (3.5 × 10⁻¹⁸), so the search never stopped and the viewer hung in the classification. The search now also stops below 4 ulps of the parameter. The test `parameterOfEndsOnANarrowRangeFarFromZero` uses that range with a synthetic curve; it times out without the change. That file now opens, with 1994 pieces classified in 0.52 s. The dataset's ranges are wide enough that the change does not alter its results.

### 6.3 Visual check

Done by the user with `VisualCheckMain` (2026-12-07), on the 28 pairs of the four parts of §4.3; results in `.steering/2026-12-07-2_bspline-ellipse-vcheck.csv`. After the fix of the self hit (§6.2), the notched mounting plate was checked again; results in `.steering/2026-12-07-2_bspline-ellipse-vcheck2.csv`.

| Part | Pass | Fail | Failed views | After the fix |
| --- | -: | -: | --- | --- |
| Notched mounting plate | 6 | 1 | +Z | 7 pass |
| Ribbed mounting plate | 7 | 0 | | |
| Chain sprocket | 6 | 1 | isometric | |
| Slotted stepped shaft | 2 | 5 | +X, −X, +Y, +Z, −Z | |
| **Total** | **21** | **7** | | |

- **No placeholder is left**, and the ellipses and B-splines follow the outlines of the renderings in all four parts.
- **Notched mounting plate, +Z** ("Bottom silhouette lines are dashed"): the plane of the bottom edges hid them. It was a defect of the hidden lines: fixed by skipping the self hit (§6.2), and the re-check passes all 7 views.
- **Chain sprocket, isometric** ("Inner inclined surface does not properly hide the lines on the other side"): the inclined surface is a cone (a chamfer of the bore), which hides nothing yet (§2).
- **Slotted stepped shaft, +X, −X, +Z, −Z** ("Some inlined silhouette lines are not drawn" in +X; no comment in the others): the inclined lines are the silhouettes of the cones of the chamfers between the steps, which are not drawn yet (§2). Only the cones' edges are drawn, so a chamfer shows a line on one side only.
- **Slotted stepped shaft, +Y** ("Four small circles should be hidden?"): yes, they should be dashed all along. The four arcs at the far end are hidden by the near end face where they lie within its disk (radius 54.8), and those parts are dashed; the rest lies behind the cone of the end's chamfer, which hides nothing yet (§2). The rendering shows no hidden lines, so the circles do not appear there at all.
- **The horizontal line along the shaft in +X** is drawn by the seam edges of its cylinders: edges that the same face uses twice, once in each direction, to close its boundary in (u, v). The renderings and the drawing sheet do not show it, but the edges are in the STEP data (the OCC-exported parts have 1 to 21 of them; the sldprt2step parts none), so they are drawn like any other edge (the user's decision). `FaceDomain` needs them neither more nor less: a seam lies on a line of constant u and adds no crossing.
- By the criteria of §4.3, the hidden lines where a cone takes part are not judged, so the 6 failures of the sprocket and the shaft are left to the next stage (conical surfaces).
