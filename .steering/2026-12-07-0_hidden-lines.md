# Task: Hidden lines

Until now, every edge and silhouette line has been drawn solid, whether or not the part hides it (`2026-12-06-2_silhouettes.md` §2). This stage finds, for each piece of line, how many faces lie in front of it in the current view, and draws the visible pieces solid and the hidden ones dashed, as in the dataset's drawings.

References:

- `docs/requirements.md`: FR-3.2, FR-3.4 (for edges), NFR-2.2, NFR-3.2.
- `.steering/2026-12-06-2_silhouettes.md` (the trimming by the face boundary in (u, v), which this stage reuses).
- `docs/static-structure.md` §6 and §7, and `docs/static-structure-model.md`.

## 1. Goal

- For each view, split every edge and silhouette line into pieces, and give each piece the number of faces in front of it: its **occluder count** (the "quantitative invisibility" of the classic hidden-line algorithms). A piece with count 0 is visible; any other piece is hidden.
- Draw visible pieces solid and thick, and hidden pieces dashed and thin. The count is shown too: a piece behind two or more faces is drawn lighter than one behind a single face (FR-3.4, for edges).
- A line that is only partly hidden is split where it passes behind the outline of another face, so that each part is drawn in its own style.
- The visible and hidden lines of the three target parts agree with the solid and dashed lines of their drawing sheets (NFR-2.2, judged by eye; §4.3).

## 2. Scope

In scope:

- Edges and silhouette lines of the supported geometry: lines and circles on planes and cylinders.
- All views of the viewer, the dataset's cameras of the visual check, and its adjustment. All of them are parallel projections, so the direction toward the viewer (`Projection.toViewer()`) is the same for every point.
- A check box in the viewer to show or hide the hidden lines (the ISO views of the drawing sheets show no hidden lines).

Out of scope:

- Faces whose surface is not supported (cones, tori, B-splines, or a `null` surface). They hide nothing: lines behind them are drawn as visible. Placeholder segments are not classified; they are drawn as now.
- Perspective projections.
- Hidden pieces that coincide with a visible line in the projection (e.g. a back edge exactly behind a front edge). They are classified as hidden, and drawn under the visible line; they are not removed.
- Filled faces, depth shading, and the overlap of faces (FR-3.3, and FR-3.4 for faces). They need a representation of the faces' regions, which this stage does not add.
- Reading the DXF and comparing it automatically (NFR-2.3), and aligning the solids with their drawings (FR-2.5).

## 3. Design

### 3.1 Principle

Let d be the unit direction toward the viewer. The lines to classify are the edges (tessellated into polylines) and the silhouette lines for d. A point p of a line is hidden by a face if the ray p + t d (t > 0) meets the face. The occluder count of p is the number of such meetings.

The count can change along a line only where the line's projection crosses the projection of the outline of some face: a boundary edge, or a silhouette line. Between two such crossings it is constant. So each line is split at those crossings, and the count is computed once per piece, at its midpoint. Unlike sampling the line at fixed steps, this cannot miss a short hidden part.

All computations are made in model coordinates. Points are projected onto the plane perpendicular to d, with an orthonormal basis (e1, e2) of that plane: the 2D position of p is (p · e1, p · e2), and its depth is p · d. Under an adjustment, `toViewer()` is already turned back into model coordinates (`2026-12-06-2_silhouettes.md` §3.3).

### 3.2 Splitting the lines

For each segment s of each line, in the 2D projection:

1. Find the points where s meets any segment of another line, or of another segment of the same line that is not its neighbor. This includes the points where an endpoint of the other segment lies on s (a T-junction: e.g. where a silhouette line ends on a circle). The endpoints of s itself are not split points.
2. Sort these points along s, and cut s there.
3. Segments that overlap in the projection (collinear) give no split point; the midpoint test of §3.3 decides for each piece.

Adjacent pieces of one line with the same count are joined again, so that a dashed line is drawn as one polyline, with a continuous dash pattern.

The number of segments is small: the target parts have up to about 1,100 segments (the flanged sleeve: 16 circles of 64 segments, and its silhouette lines). Every pair is tested, after a check of their bounding boxes; no spatial index is needed.

### 3.3 Counting the faces in front

For the midpoint m of a piece, the count is the number of hits of the ray m + t d, over all faces with a surface:

1. `Surface.intersect(origin, direction)` gives the ray parameters t of the points where the ray meets the whole surface (polymorphic; NFR-3.2):
   - plane: one point, or none if the ray is parallel to the plane;
   - cylinder: the roots of a quadratic, none, one, or two; none if the ray is parallel to the axis (a ray along the cylinder's surface meets it everywhere, and is treated as not meeting it).
2. Hits with t ≤ ε are left out: they are the point itself, on its own faces.
3. A hit at q counts only if q lies on the face, i.e. inside the face's boundary. The test works in the surface parameters (u, v) = `parameterOf(q)`, with the boundary of the face mapped to (u, v), as for the silhouettes. Inside means: on the line u = u_q, the boundary crosses an odd number of times above v_q. These crossings are those computed for a silhouette ruling (`2026-12-06-2_silhouettes.md` §3.2), so the test reuses that code, also for the periodic u of a cylinder. For a plane, u and v are its local x and y.
4. A hit within the tolerance of the boundary counts as inside (the boundary is closed). Then a line exactly behind a visible edge is hidden, as in drawings.

### 3.4 Tolerances

- ε for the ray parameter, and the distance from a boundary: 1e-6 of the diagonal of the model's bounding box.
- 2D intersection and T-junction tests: the tessellation of circles puts a polyline up to r (1 − cos(π/64)), about 0.12 % of r, away from the true circle. A silhouette line ends on the true circle, so its endpoint can miss the circle's polyline by that much. The tolerance for T-junctions is therefore 0.2 % of the largest radius, or 1e-6 of the diagonal, whichever is larger.
- Counting a hit at a shared boundary of two faces in front may give one hit too many (the count 2 instead of 1). This changes only the shade of a hidden line, not whether it is hidden.

### 3.5 Drawing

| Occluder count | Style |
| --- | --- |
| 0 (visible) | Solid and thick (2.4 px), in the edge color. |
| 1 | Dashed and thin (1.2 px, the present width), in the edge color. |
| 2 or more | Dashed and thin (1.2 px), in a lighter tint of the edge color. |

Visible lines are drawn twice as thick as hidden ones, as in technical drawings, where visible outlines are thick and hidden lines thin. Hidden pieces are drawn first, and visible pieces over them, so that a hidden line exactly behind a visible one does not show. In the visual check, the overlay uses the same styles in red. The check box "Hidden lines" in the viewer hides the dashed pieces; `--export` draws them as the check box is set (shown by default).

### 3.6 Classes

| Class | Change |
| --- | --- |
| `step.model.Surface` | New: `intersect(Vec3 origin, Vec3 direction)` returns the parameters t, sorted, of the points where the ray meets the surface. Empty by default, so unsupported surfaces hide nothing. |
| `Plane`, `CylindricalSurface` | Implement it (§3.3). |
| `render.FaceDomain` (new) | The boundary of one face in (u, v), extracted from `Silhouettes`: `crossings(u)` gives the heights v where the line u crosses the boundary, and `contains(u, v, tolerance)` the inside test of §3.3. `Silhouettes` keeps its behavior and uses it. |
| `render.HiddenLines` (new) | Prepared once per model: the faces with a surface and their `FaceDomain`s. `classify(List<Polyline> lines, Vec3 toViewer)` splits the lines (§3.2) and counts the faces in front of each piece (§3.3). |
| `render.LinePiece` (new) | A piece of a line: its points, the edge or face of the line it comes from, and its occluder count. `isVisible()` is `count == 0`. |
| `render.Wireframe` | New: `pieces(Vec3 toViewer)` returns the classified pieces of the edges and the silhouette lines for that direction. |
| `ui.WireframePanel`, `ui.ImagePanel` | Draw the pieces in the styles of §3.5. The pieces are computed again only when the projection or the adjustment changes. |
| `ui.ViewerMain` | The check box "Hidden lines". |
| `ui.VisualCheckMain` | The right panel can show either the dataset image alone or the part's drawing sheet (`drawings/<drawing_id>/views/view_001.png`, where `drawing_id` is read from the part's `source_context.json`), selected with two radio buttons. (Changed after the implementation; see §6.2.) |
| `dataset.SourceContext` (new) | Reads `drawing_id` from `source_context.json`. |

## 4. Tests

### 4.1 Unit tests

- `PlaneTest`, `CylindricalSurfaceTest`: `intersect` for a ray across the surface, a ray that misses it, a ray parallel to the plane or to the axis, and a ray tangent to a cylinder.
- `FaceDomainTest`: `contains` inside, outside, near the boundary (closed), in a hole, and across the seam u = 0 of a cylinder. `SilhouettesTest` still passes unchanged.
- `HiddenLinesTest`, with the synthetic solids:
  - `cube.step` from an isometric direction: 9 edges visible, the 3 edges at the back corner hidden, with count 1.
  - `cube.step` from +Z: the 4 top edges visible, the 4 bottom edges hidden (exactly behind the top ones, §3.3 step 4).
  - `cylinder.step` from +X: the two silhouette lines visible; each circle is split at the silhouette points, its front half visible and its back half hidden.
  - `block-hole.step` (new; §4.2) from +X: the hole's silhouette lines hidden, with count 1; from +Z: the hole's top circle visible and its bottom circle hidden.
  - A partly hidden line: in `block-hole.step` from an isometric direction, the bottom circle of the hole is split into visible and hidden pieces.
- `DatasetHiddenLinesTest`: all 14 parts are classified in the seven views without an exception, each view within 1 s.

### 4.2 New synthetic solid

`block-hole.step`: a block of 20 × 20 × 10, from (−10, −10, 0) to (10, 10, 10), with a vertical through-hole of radius 3 on the Z axis. Its top and bottom faces have the hole's circle as an inner bound (`FACE_BOUND`), and the hole's cylindrical face is bounded by the two circles, as in `cylinder.step`. It is written by hand, in the compact style, with comments.

### 4.3 Visual check

The 21 pairs of the three target parts again, with `VisualCheckMain`, in a new CSV file. The left panel shows the wireframe alone; the right panel shows the dataset's renderings or the drawing sheet (§6.2). A pair passes if:

- the solid lines agree with the visible outline of the dataset's rendering of the view;
- where the drawing sheet has a view in the same direction, the solid and dashed lines agree with the sheet's. The views are matched by eye, since the solids are not yet aligned with their drawings (FR-2.5); the matching sheet view (FRONT, TOP, RIGHT, ISOMETRIC) is written in the comment. The sheet's ISOMETRIC view shows no hidden lines, so only its solid lines are compared;
- in a view that matches no sheet view, the dashed lines are exactly those behind the material, judged from the shape.

Hidden lines drawn under a visible line (§2) are not judged.

## 5. Done criteria

- [x] The classes of §3.6 are implemented, with Javadoc.
- [x] The tests of §4.1 pass, with all earlier tests. (164 tests; §6.1, §6.2.)
- [x] The visual check of §4.3 is done, and the result is recorded in §6. (21 of 21 pairs pass; §6.3.)
- [x] `docs/static-structure.md`, `docs/static-structure-model.md`, and `README.md` are updated.

## 6. Result

### 6.1 Implementation (2026-12-07)

- **Classes:** `render.FaceDomain`, `render.HiddenLines`, `render.LinePiece`, and `dataset.SourceContext` are new; `Surface`, `Plane`, `CylindricalSurface`, `Silhouettes`, `Wireframe`, `WireframePanel`, `ImagePanel`, `ViewerMain`, and `VisualCheckMain` were changed as in §3.6.
- **Tests:** `mvn test` runs 165 tests, which all pass (20 new: 1 in `PlaneTest`, 2 in `CylindricalSurfaceTest`, 5 in `FaceDomainTest`, 7 in `HiddenLinesTest`, 1 in `DatasetHiddenLinesTest`, and 4 in `SourceContextTest`). `SilhouettesTest` passes unchanged after the extraction of `FaceDomain`. The new synthetic solid `block-hole.step` (§4.2) also passes the consistency checks of the earlier stages.
- **Speed:** the 14 parts of the dataset in their seven views take 0.34 s in all, including the Open CASCADE parts with many faces.
- **Images of the three target parts** (exported with `--export`, and looked at): the viewer's +X and +Z views of the drilled angle bracket show the same dashed lines as the FRONT and TOP views of its drawing sheet. In the isometric views, a hole is partly visible where the sheet's ISOMETRIC view shows an arc of it. The bore and the flange holes of the flanged sleeve are dashed from the sides.
- **Through a hole:** with the dataset's isometric camera of the bracket, the far circle of each hole in the front plate has a visible piece of 3.8 mm, where the dataset image shows the background through the hole.

### 6.2 Changes from the plan

- **The middle of a piece is moved onto the edge's curve** before its ray is cast (`Curve.evaluate(Curve.parameterOf(p))`). This was not in the plan. The middle of a chord of a tessellated circle lies inside the cylinder that the circle bounds, by up to the sag of the chord, and near the cylinder's silhouette a ray from there meets the cylinder again at a distance much larger than any tolerance: a visible piece of the circle was then counted as hidden. On the true curve, the point lies on the cylinder itself, and the hit is at t = 0.
- **One tolerance** instead of the two of §3.4: the larger of 1e-6 of the diagonal and twice the largest sag of the tessellated edges. The sag is estimated from the polylines themselves (`FaceDomain.maxSag()`, from the turning angle at their vertices), not from the radii of the circles, so that the code does not depend on the curve types. For a circle of radius r in 64 segments it is r (1 − cos(π/64)), about 0.12 % of r, as §3.4 expected.
- **The pieces of the last direction are kept** by `Wireframe` (`pieces(toViewer)`), instead of by the panels: both panels and the export then share them.
- **`VisualCheckMain` has a button "Sheet at full size"** (Alt+S), which opens the drawing sheet in a window of its own. At the size of the right panel, the sheet's dashed lines are hard to see.
- **The window of `VisualCheckMain` was changed** (2026-12-07, at the user's request, after the implementation). The left panel shows the wireframe alone, drawn with the dataset's camera of the view, no longer over the dataset image: with the hidden lines, the overlay was hard to read. The right panel has a tool bar instead of the two radio buttons: one button for the dataset's rendering of each of the seven views, and one for the drawing sheet. Each page starts with the rendering of its own view, whose button is in bold. `ImagePanel` no longer draws a wireframe over its image. The sliders were removed too (at the user's request): with nothing to line the wireframe up with, they had no use. The CSV format is unchanged; a new result gets an adjustment of 0, and a result recorded earlier keeps its adjustment. `VisualCheckMainTest`, which tested only the step size of the sliders, was removed (164 tests).
- **Occluder counts beside the lines** (2026-12-07, at the user's request). `WireframePanel` can write the count of each piece in small blue figures beside its middle: on one side for visible pieces and on the other for hidden ones, and none for pieces shorter than 8 px on the screen. The check box "Occluder counts" turns them on and off: in the viewer (Alt+C) and in `VisualCheckMain` (Alt+O), on by default in both (in the viewer, at the user's request after the visual check; first it was off). The exported images have none.

### 6.3 Visual check

Done by the user with `VisualCheckMain` (2026-12-07), on the 21 pairs of the three target parts; results in `.steering/2026-12-07-0_hidden-lines-vcheck.csv`. The window showed the wireframe alone on the left, with the occluder counts, and the dataset's renderings or the drawing sheet on the right (§6.2).

| Part | Pass | Fail | Before this stage (`2026-12-06-2_silhouettes.md` §6.3) |
| --- | -: | -: | --- |
| Drilled angle bracket | 7 | 0 | 7 pass |
| Hinge block | 7 | 0 | 7 pass |
| Flanged sleeve | 7 | 0 | 7 pass |
| **Total** | **21** | **0** | 21 pass |

- All 21 pairs pass: the visible lines agree with the outlines of the dataset's renderings, and the solid and dashed lines with the drawing sheets, as far as they were compared (§4.3). In the previous stages, hidden lines were drawn solid and were not judged; in this stage they were.
- No comments were recorded, so the CSV file does not say which sheet view each viewer view was matched with (§4.3 asked for it in the comment). The matching for the bracket, found while testing the implementation, is +X = FRONT and +Z = TOP (§6.1).
- No adjustments were recorded (all 0): the tool has no sliders any more (§6.2).
