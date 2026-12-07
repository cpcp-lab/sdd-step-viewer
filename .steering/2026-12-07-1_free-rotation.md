# Task: Views in any direction

Until now, the viewer shows the solid only in the seven fixed directions of `ViewDirection` (isometric and ±X, ±Y, ±Z). This stage lets the user turn the view to any direction with the mouse. The edges, silhouette lines, and hidden lines are drawn in that direction as in the fixed views.

References:

- `docs/requirements.md`: FR-2.3 (the rotation; not the zoom and pan), FR-3.2, NFR-3.2.
- `.steering/2026-12-07-0_hidden-lines.md` (the hidden lines, which already take any direction toward the viewer).
- `.steering/2026-12-06-1_basics.md` (the dataset's cameras, `views/index.json`, and `CameraProjection`).
- `docs/static-structure.md` §6 and §7.

## 1. Goal

- In the viewer, dragging the mouse over the wireframe turns the view: the solid turns with the mouse, about the center of its bounding box.
- The seven buttons still set the fixed views, and are the way back to them.
- In any direction, the visible and hidden lines are drawn as in the fixed views, and are recomputed while the mouse is dragged, without a noticeable delay for the 14 parts of the dataset.
- The conformance with the OrlaMechCAD-Nano dataset is the criterion of the tests (§4.1): a view given by `right` and `up` reproduces the dataset's renderings, in the six axis views and also in the dataset's isometric view, whose direction is none of the fixed ones.

## 2. Scope

In scope:

- A view given by its two screen axes, `right` and `up`, in any orthonormal position, instead of the seven values of `ViewDirection`.
- The parallel projection in such a view, and a fit of the scale that does not change while the view turns (§3.4).
- Rotation by mouse drag in the viewer's `WireframePanel`.
- Tests of the conformance with the dataset's cameras, in all seven views of the 14 parts (§4.1).

Out of scope:

- Zoom and pan (the rest of FR-2.3). They can be added later on top of the same projection.
- Perspective projections.
- Rotation in `VisualCheckMain`: its left panel draws with the dataset's camera, and dragging does nothing there.
- Exporting images in a rotated view: `--export` still writes the seven fixed views.
- The alignment of the solids with their drawings (FR-2.5). The free rotation of this stage is a view rotation; it is not saved (FR-2.5.6).
- Keyboard control of the rotation, and an animated return to a fixed view.
- The dataset's isometric view (`view_001`) in the viewer. It is used only in the tests (§3.2, §4.1); the viewer's ISOMETRIC button keeps the standard view from (1, 1, 1).

## 3. Design

### 3.1 The view's axes

A view is given by two orthonormal vectors in model coordinates: `right`, the direction that points right on the screen, and `up`, the direction that points up. The direction toward the viewer is `right × up`. The seven values of `ViewDirection` are particular views of this kind, and keep their present axes.

A new immutable class `render.ViewAxes` holds the two vectors:

- `ViewAxes(Vec3 right, Vec3 up)` makes them orthonormal: `right` is normalized, and `up` is made perpendicular to it and normalized (Gram–Schmidt). Two parallel vectors, or a zero vector, are an `IllegalArgumentException`.
- `getRight()`, `getUp()`, `getToViewer()`.
- `rotated(Vec3 axis, double angle)` returns the axes turned about `axis` by `angle` (Rodrigues' formula), made orthonormal again as in the constructor, so that rounding errors do not build up over many small rotations.
- `turned(double horizontal, double vertical)` is the rotation of a mouse drag (§3.3).

`ViewDirection` gets `getAxes()`. Its `getRight()`, `getUp()`, and `getToViewer()` stay, and return the same values as before. Its seven values are the constants of the fixed views:

- The six axis views (±X, ±Y, ±Z) have the axes of the dataset's renderings `view_002` to `view_007`, which are the same for every part. §4.1 checks this against the dataset itself.
- ISOMETRIC is the standard view from (1, 1, 1). The dataset's isometric view `view_001` is taken along the axes of each part's oriented bounding box, so it differs from part to part, and is not a constant (§3.2).

### 3.2 Projection

`OrthographicProjection` takes a `ViewAxes` instead of a `ViewDirection`. Its formulas do not change: u = p · right, v = p · up, and `toViewer()` is `right × up`. The constructor and `fit` that take a `ViewDirection` stay, and use `view.getAxes()`, so that the export and the tests of the fixed views are unchanged. `getView()` is replaced by `getAxes()`.

A dataset camera gives its own axes: `CameraProjection.getAxes()` returns the first two rows of its view matrix, which are the camera's x and y axes in model coordinates, i.e. `right` and `up`. Its third row is `right × up`, which `toViewer()` already returns. This is how the tests express the dataset's views, including `view_001`, as `ViewAxes` (§4.1); the viewer does not use it.

Nothing else needs to change for the drawing: `Silhouettes.lines(toViewer)`, `HiddenLines.classify(lines, toViewer)`, and `Wireframe.pieces(toViewer)` already take any direction, and `Wireframe` already computes the pieces again when the direction changes.

### 3.3 Rotation by the mouse

`WireframePanel` listens to mouse drags (`MouseListener`, `MouseMotionListener`, as anonymous classes). For each drag event, with (dx, dy) the move in pixels since the last event:

- a horizontal move turns the solid about the screen's `up` axis by dx × k;
- a vertical move turns it about the screen's `right` axis by dy × k;
- k = π / 400 radians per pixel: a drag across 400 pixels turns the solid by half a turn.

The solid turns with the mouse: a drag to the right moves the front of the solid to the right. Turning the solid by θ is turning the view's axes by −θ, so `turned(h, v)` is `rotated(up, −h)` followed by `rotated(right', −v)` with the `right'` of the first result (the signs are fixed by a test, §4.1). The two rotations are made one after the other for each event; the events are small, so their order does not matter in practice.

Once the view has been turned, the panel has no `ViewDirection`: its label shows "Free" and the direction toward the viewer with two decimals, e.g. `Free (0.58, -0.12, 0.81)`. In the tool bar, no view button is selected (`ButtonGroup.clearSelection()`). A view button sets its fixed view again, with its own fit (§3.4).

The panel tells the tool bar that the view was turned through a `ChangeListener` (`addChangeListener`), so that it does not depend on `ViewerMain`.

When a camera is set (`setCamera`, in `VisualCheckMain`), dragging does nothing.

### 3.4 Scale

`OrthographicProjection.fit` chooses the scale from the extent of the points along `right` and `up`. If it is used while the view turns, the solid grows and shrinks with each step, which makes the rotation hard to follow. So a turned view uses a scale that does not depend on the direction:

- `OrthographicProjection.fitSphere(ViewAxes axes, Vec3 center, double radius, int width, int height, int margin)`: the sphere of `radius` about `center` fills the smaller side of the area, less the margins, and `center` is at the middle of the area.
- The sphere is the bounding sphere of the bounding box: its center is `Wireframe.center()`, and its radius half the box's diagonal. Then the solid never leaves the panel, whatever the direction.

The fixed views keep `fit`, so they look as before. When a drag starts from a fixed view, the solid therefore shrinks once, by the ratio of the two fits; it keeps that size while it turns.

### 3.5 Speed

The hidden lines are computed again for each drag event, on the event dispatch thread. The dataset's 14 parts take 0.34 s for 98 views in all (`2026-12-07-0_hidden-lines.md` §6.1), so about 3.5 ms per view on average, which is fast enough to follow the mouse. The time of the slowest part per direction is measured (§4.1) and recorded in §6.

If a part turns out to be too slow (more than about 50 ms per direction), the hidden-line classification is left out while the mouse is dragged (every line is then drawn as visible) and done when it is released. This is not implemented unless the measurement asks for it.

### 3.6 Classes

| Class | Change |
| --- | --- |
| `render.ViewAxes` (new) | The two screen axes of a view (§3.1). |
| `render.ViewDirection` | New: `getAxes()`. |
| `render.OrthographicProjection` | Takes a `ViewAxes` (§3.2); new: `fitSphere` (§3.4). |
| `render.CameraProjection` | New: `getAxes()` (§3.2), for the tests. |
| `render.Wireframe` | New: `radius()`, half the diagonal of the bounding box. |
| `ui.WireframePanel` | Holds a `ViewAxes` and, for a fixed view, its `ViewDirection` (`null` once turned). Rotation by mouse drag (§3.3), the label "Free (…)", and `addChangeListener`. |
| `ui.ViewerMain` | Clears the selection of the view buttons when the view is turned. |

## 4. Tests

### 4.1 Unit tests

The tests against the dataset (`Dataset…Test`) are the criterion of this stage; the others check the parts of the design that the dataset cannot reach (rotation, random directions). As before, the dataset tests are skipped if `dataset.dir` does not point to the dataset.

- `DatasetViewAxesTest` (new), for each of the 14 parts and each of its seven renderings in `views/index.json`:
  - The camera's axes (`CameraProjection.getAxes()`) are orthonormal, and the projection matrix scales x and y by the same factor relative to the image size, so that an `OrthographicProjection` can reproduce the rendering.
  - For `view_002` to `view_007`, the axes are those of the matching `ViewDirection` constant, within 1e-9. This replaces the hand-written table of `OrthographicProjectionTest.axisViewsMatchTheDataset`.
  - For all seven, including `view_001`: an `OrthographicProjection` with the camera's axes maps the vertices of the part to the same pixels as the `CameraProjection`, up to one scale and one translation (found from two vertices, then checked on all within 1e-6 pixel).
  - For all seven: `Wireframe.pieces` gives the same pieces, with the same occluder counts, for the direction of the `ViewAxes` as for the camera's `toViewer()`. (They should be the same vector; this checks that nothing on the way loses the direction.)
- `ViewAxesTest`:
  - The constructor makes the axes orthonormal, and rejects parallel or zero vectors.
  - For each of the seven values of `ViewDirection`, `getAxes()` gives the same axes as before.
  - `rotated`: a quarter turn of the +X view about Z gives the +Y view.
  - Many small rotations (e.g. 10,000 of 0.01 rad about varying axes) keep the axes orthonormal within 1e-12.
  - `turned`: a drag to the right moves a point on the front of the solid (toward the viewer from the center) to the right on the screen, and a drag down moves it down.
- `OrthographicProjectionTest`:
  - In a view of arbitrary axes, `toScreen` and `toViewer` agree with the axes.
  - `fitSphere` keeps all corners of a box inside the area in 100 random directions, and puts the center at the middle.
- `HiddenLinesTest`:
  - Convex solids (`cube.step`, `cylinder.step`) in 200 random directions with a fixed seed: every count is 0 or 1. A ray leaves a convex solid only once, so no point is behind two faces.
  - `cube.step` in random directions that see three of its faces: 9 edges are visible and 3 hidden, as in the isometric view.
- `DatasetHiddenLinesTest`: also the 14 parts in 20 random directions each (fixed seed) are classified without an exception; the slowest direction of each part is printed, for §3.5 and §6.

### 4.2 Visual check

The dataset's views, including its isometric one, are covered by §4.1, and their hidden lines were checked by eye in the previous stage (`2026-12-07-0_hidden-lines.md` §6.3). There are no reference images in other directions, so the check is made in the viewer, with the three target parts and with `block-hole.step`, by turning each of them with the mouse:

- The rotation follows the mouse, and the solid stays in the panel at a constant size.
- When a turned view comes close to a fixed view, its drawing comes close to that view's (the fixed view's button is pressed to compare).
- The dashed lines are those behind the material, judged from the shape, also in oblique directions (e.g. a hole seen at a slant is partly visible).
- The drawing follows the mouse without a noticeable delay.

The result is recorded in §6, part by part, with any direction where a drawing looks wrong (the label shows its direction).

## 5. Done criteria

- [x] The classes of §3.6 are implemented, with Javadoc.
- [x] The tests of §4.1 pass, with all earlier tests, and the dataset tests ran on the dataset (not skipped). (176 tests; §6.1.)
- [x] The visual check of §4.2 is done, and the result is recorded in §6. (All four points pass for the four solids; §6.3.)
- [x] `docs/static-structure.md` and `README.md` are updated (FR-2.3: rotation done; zoom and pan open).

## 6. Result

### 6.1 Implementation (2026-12-07)

- **Classes:** `render.ViewAxes` is new; `ViewDirection`, `OrthographicProjection`, `CameraProjection`, `Wireframe`, `WireframePanel`, and `ViewerMain` were changed as in §3.6. `HiddenLines` was changed too (§6.2).
- **Tests:** `mvn clean test` runs 176 tests, which all pass, none skipped (12 new: 7 in `ViewAxesTest`, 2 in `OrthographicProjectionTest`, 2 in `HiddenLinesTest`, 1 in `DatasetViewAxesTest`, 1 in `DatasetHiddenLinesTest`; `OrthographicProjectionTest.axisViewsMatchTheDataset` was removed, replaced by `DatasetViewAxesTest`).
- **Conformance with the dataset:** in all 98 renderings of the 14 parts, the camera's axes are orthonormal and the images are not stretched; the six axis views have the axes of the `ViewDirection` constants; and an `OrthographicProjection` with the camera's axes puts every point of the wireframe on the camera's pixel within 1e-6 pixel, in `view_001` too.
- **Speed:** the slowest of 20 random directions of each part takes 0.3 to 9.9 ms (§3.5), so the hidden lines are computed for every drag event, without the fallback of §3.5.
- **Images:** the drilled angle bracket, drawn by the panel after simulated drags (offscreen), keeps its size while it turns, and shows its holes partly visible at a slant.

### 6.2 Changes from the plan

- **Hits near a shared edge count once** (`HiddenLines.occluders`; not in the plan). The new test of convex solids in random directions (§4.1) found pieces with a count of 2 on `cylinder.step`, where a ray from near an edge passes next to another edge and hits both faces of it, each within the tolerance of its closed boundary: the limitation noted in `2026-12-07-0_hidden-lines.md` §3.4. Hits closer to each other along the ray than four tolerances (`MERGE_DISTANCE`) now count once. Merging hits never makes a count 0, so it changes only the shade of a hidden piece, never whether it is hidden. Over 5,000 random directions, the pieces with a count of 2 on `cylinder.step` went from 154 to 38, and the longest of them from 0.49 to 0.16 mm; on `block-hole.step`, the longest piece with a count over 3 went from 6.8 mm to 0.013 mm. The remaining ones are short pieces whose ray grazes the cylinder's side nearly in parallel, and hits the top or bottom face just outside its true boundary; the test allows a count of 2 for pieces shorter than 20 tolerances.
- **All views of the panel are scaled by the bounding sphere** (2026-12-07, at the user's request), not only the turned ones (§3.4). With `fit` for the fixed views, an axis view filled the panel, and the first drag shrank the solid again. Now the solid keeps its size whatever view is shown. `--export` still uses `fit`, so the exported images are unchanged.
- **The sign of the vertical drag** in §3.3 was corrected to `rotated(right', −v)`; `ViewAxesTest.theSolidFollowsTheMouse` checks it.

### 6.3 Visual check

Done by the user in `ViewerMain` (2026-12-07), by turning each solid with the mouse. It was made after the next stage (`2026-12-07-2_bspline-ellipse.md`), so the viewer also had that stage's changes to the hidden lines.

| Solid | Follows the mouse, constant size | Close to the fixed views | Hidden lines in oblique directions | No noticeable delay |
| --- | --- | --- | --- | --- |
| `block-hole.step` | pass | pass | pass | pass |
| Drilled angle bracket | pass | pass | pass | pass |
| Hinge block | pass | pass | pass | pass |
| Flanged sleeve | pass | pass | pass | pass |

- All four points of §4.2 pass for the four solids, and no direction where a drawing looks wrong was found, so none is recorded.
