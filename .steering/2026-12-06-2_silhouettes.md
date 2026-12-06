# Task: Silhouette lines of cylindrical faces

The visual check of the previous stage (`2026-12-06-1_basics.md` §8.3) failed in 4 of 21 pairs: the ±X and ±Y views of the flanged sleeve. Its cylinders are bounded only by circles, so a wireframe of edges shows no lines along their sides, while the dataset images show the cylinders' outlines. This stage adds those outlines, the silhouette lines, for cylindrical faces.

References:

- `docs/requirements.md`: FR-2.1, NFR-2, NFR-3.2.
- `.steering/2026-12-06-1_basics.md` §8.3 and §8.4 (the finding "Silhouettes").
- `docs/static-structure.md` §6 and `docs/static-structure-model.md`.

## 1. Goal

- Draw, in every view, the silhouette lines of the cylindrical faces: the lines on the face where the surface normal is perpendicular to the viewing direction.
- Draw them only over the part of the line that lies on the face (trimming by the face's boundary).
- The four failing pairs of the flanged sleeve pass, and the other 17 pairs still pass.

## 2. Scope

In scope:

- Cylindrical faces (`CYLINDRICAL_SURFACE`), full or partial, with or without a seam edge.
- The viewer's own views, the dataset's cameras of the visual check, and the adjustment of the visual check.

Out of scope:

- Silhouettes of cones, tori, spheres, and B-spline surfaces (they are not supported yet). The method of §3 is meant to extend to cones; tori need silhouette curves, not lines.
- Hidden lines (FR-3.2). As with the edges, every silhouette line is drawn, whether or not it is hidden by the part. This includes the silhouettes of holes.

## 3. Design

### 3.1 Geometry

For a cylinder with frame (o, x, y, a) and radius r, the point at parameters (u, v) is o + r(cos u · x + sin u · y) + v · a, and its normal is n(u) = cos u · x + sin u · y. For a viewing direction d (toward the viewer), the silhouette is where n(u) · d = 0:

  cos u (x · d) + sin u (y · d) = 0, so u = atan2(−(x · d), y · d) and u + π.

Each solution is a ruling (a line parallel to the axis). If d is parallel to the axis (both dot products are 0), there is no silhouette: the cylinder is seen end-on, and its circles are its outline.

### 3.2 Trimming by the face boundary

A ruling u = u_s is drawn only where it lies on the face. The face's boundary loops are tessellated (`EdgeTessellator`) and mapped to the surface parameters (u, v). The boundary is then crossed by the line u = u_s at some heights v; sorted, these heights pair up as the start and end of the pieces inside the face (the even-odd rule). Since u is periodic, each segment's change in u is taken in (−π, π], relative to u_s.

A crossing is counted with a half-open rule (a segment counts if one end is at or left of u_s, and the other strictly right of it). Then a loop that passes through u_s at a vertex counts once, and a loop that only touches it counts zero or two times. Differences in u below 1e-9 are taken as 0, so that a vertex on the ruling is exactly on it, whatever the rounding. If the number of crossings is odd (a numerical failure), the ruling is skipped.

A boundary segment lying on the ruling itself (a straight edge of the face, or a seam) is not a crossing. A piece of silhouette whose midpoint lies on such a segment is left out: it would only be drawn over an edge. (Added during implementation: the half cylinder seen from +Y touches the ruling along its straight edge and gave a piece there; see §6.2.)

### 3.3 Classes

| Class | Change |
| --- | --- |
| `step.model.Surface` | New: `parameterOf(Vec3)` returns (u, v) of a point on the surface; `period()` gives the period of u (0 if not periodic); `silhouetteRulings(Vec3 d)` returns the u of the rulings that are silhouettes for direction d, empty by default. All are polymorphic: callers do not test the surface type (NFR-3.2). |
| `Plane`, `CylindricalSurface` | Implement them. A plane has no silhouette; a cylinder has the two rulings of §3.1. |
| `render.Silhouettes` (new) | Prepared once per model: for every face with a surface, the surface and its boundary points in (u, v). `lines(d)` returns the silhouette lines for a direction as polylines. |
| `render.Wireframe` | Holds the `Silhouettes` of its model; `silhouettes(d)` returns the lines for a direction. |
| `render.Polyline` | May have no edge: a silhouette line belongs to a face. New `getFace()`. |
| `render.Projection` | New: `toViewer()`, the direction from the model toward the viewer. `OrthographicProjection` takes it from its `ViewDirection`; `CameraProjection` from the third row of the view matrix; the projection of an `Adjustment` rotates it back by the adjustment's rotation, since the model is rotated in front of the camera. |
| `ui.WireframePanel` | Draws the silhouette lines for the projection's direction, in the same style as the edges. |

Silhouette lines are drawn like edges, solid and in the edge color, as outlines are in technical drawings.

## 4. Tests

- `CylindricalSurfaceTest`, `PlaneTest`: `parameterOf` is the inverse of `evaluate`; the rulings for a direction across the axis, and none along the axis.
- `SilhouettesTest`, with the synthetic solids:
  - `cylinder.step` (bounded by two circles, no seam): 2 full-height lines from ±X and ±Y, at the right places; none from ±Z.
  - `half-cylinder.step` (the side y ≥ 0): from +X, one line, at y = r; from +Y, none, since the rulings there are the face's straight edges.
  - `cylinder-occ.step` (with a seam edge at u = 0): 2 lines from +X; from +Y only 1, since the other ruling is the seam, which is drawn as an edge.
  - `cube.step`: none.
- `AdjustmentTest` (with a `CameraProjection` as the base), `OrthographicProjectionTest`: `toViewer()`.
- Dataset: the flanged sleeve gives 2 lines per cylindrical face from ±X and ±Y, and none from ±Z. It has 8 cylindrical faces on 7 surfaces (the flange splits the outer cylinder into two faces), so 16 lines.
- Visual check: the 21 pairs again, with `VisualCheckMain`.

## 5. Done criteria

- [x] The classes of §3.3 are implemented, with Javadoc.
- [x] The tests of §4 pass, with all earlier tests.
- [x] The visual check of the flanged sleeve passes in all seven views, and the other two parts still pass. (21 of 21 pairs pass; §6.3.)
- [x] `docs/static-structure.md` and `docs/static-structure-model.md` are updated.

## 6. Result

### 6.1 Implementation (2026-12-06)

- **Classes:** `render.Silhouettes` is new; `Surface`, `Plane`, `CylindricalSurface`, `Polyline`, `Wireframe`, `Projection`, `OrthographicProjection`, `CameraProjection`, `Adjustment`, and `WireframePanel` were changed as in §3.3.
- **Tests:** `mvn test` runs 145 tests, which all pass (12 new: 6 in `SilhouettesTest`, 3 for `CylindricalSurface`, 1 for `Plane`, and 1 each for `toViewer()` in `AdjustmentTest` and `OrthographicProjectionTest`).
- **Silhouette lines per view in the dataset** (isometric, ±X, ±Y, ±Z): all 14 parts are drawn without errors. The three target parts give: angle bracket 6, 2, 4, 6; hinge block 4, 0, 4, 4; flanged sleeve 16, 16, 16, 0.
- **Overlays on the dataset images** (all 98 images, drawn offscreen and looked at for the three target parts and two Open CASCADE parts): the silhouette lines lie on the outlines of the cylinders in the images, including the isometric views, the holes, and the partial cylinders of the hinge block. Fillets and chamfers (tori and cones) still have no outline; they are not supported yet.

### 6.2 Changes from the plan

- Pieces of silhouette that lie on a boundary edge are left out (§3.2). Without this, the half cylinder seen from ±Y and the seam of `cylinder-occ.step` gave a line drawn over the edge. The plan had expected the half-open rule alone to avoid this, but a loop that touches the ruling along an edge counts two crossings.
- The flanged sleeve has 8 cylindrical faces, not 7: the plan counted surfaces. The expected number of lines is 16.
- `VisualCheckMain` was simplified (2026-12-06, at the user's request): the separate wireframe panel on the left was removed; the window shows the dataset image with the wireframe over it on the left, and the image alone on the right (which replaces the check box that hid the wireframe). After the dialog that follows the last pair, the tool exits; the totals count only the pairs of the run, not every entry of the CSV file.

### 6.3 Visual check

Done by the user with `VisualCheckMain` (2026-12-06), on the 21 pairs of the three target parts; results in `.steering/2026-12-06-2_silhouettes-vcheck.csv`. The window showed the dataset image with the wireframe over it, next to the image alone (§6.2).

| Part | Pass | Fail | Before this stage (`2026-12-06-1_basics.md` §8.3) |
| --- | -: | -: | --- |
| Drilled angle bracket | 7 | 0 | 7 pass |
| Hinge block | 7 | 0 | 7 pass |
| Flanged sleeve | 7 | 0 | 3 pass, 4 fail (±X, ±Y: vertical lines missing) |
| **Total** | **21** | **0** | 17 pass, 4 fail |

- The four failures of the previous stage are fixed: the silhouette lines of the sleeve's cylinders now appear in the ±X and ±Y views.
- The 17 pairs that passed before still pass: the silhouette lines added to the bracket's and the hinge block's holes do not disturb them.
- No pair needed an adjustment (all recorded adjustments are 0), and there are no comments.
- As agreed for this stage, hidden edges and hidden silhouette lines are drawn too, and were not counted as failures (§2; FR-3.2 is for a later stage).
