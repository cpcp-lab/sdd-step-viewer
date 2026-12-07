package render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import geom.Vec3;
import step.build.StepModel;
import step.model.Surface;

/**
 * The silhouette lines of the faces of a model: the lines on a face along which the surface
 * normal is perpendicular to the viewing direction, so that the face turns away from the
 * viewer there. A wireframe of edges does not show them, for example on the side of a
 * cylinder bounded only by circles.
 *
 * <p>The surface gives the candidate lines ({@link Surface#silhouetteRulings}: rulings of
 * constant u). Each is trimmed by the face: the face's boundary in the surface parameters
 * ({@link FaceDomain}) is crossed by the line u = u<sub>s</sub> at some heights v, and
 * sorted, these pair up as the ends of the pieces inside the face (the even-odd rule). A
 * ruling with an odd number of crossings is skipped. A piece that lies on a boundary edge
 * of the face (an edge on the ruling itself, such as the straight side of a half cylinder)
 * is not returned: the edge is drawn there already.</p>
 */
public class Silhouettes {

    private final List<FaceDomain> faces;

    /** The silhouettes of the given faces. */
    public Silhouettes(List<FaceDomain> faces) {
        this.faces = Collections.unmodifiableList(new ArrayList<FaceDomain>(faces));
    }

    /** No faces, hence no silhouettes. */
    public static Silhouettes none() {
        return new Silhouettes(Collections.<FaceDomain>emptyList());
    }

    /** Prepares the faces of {@code model} that have a surface; see {@link FaceDomain#allOf}. */
    public static Silhouettes of(StepModel model, EdgeTessellator tessellator) {
        return new Silhouettes(FaceDomain.allOf(model, tessellator));
    }

    /** Returns the silhouette lines seen from {@code toViewer}, one polyline per piece. */
    public List<Polyline> lines(Vec3 toViewer) {
        List<Polyline> lines = new ArrayList<Polyline>();
        for (FaceDomain f : faces) {
            Surface surface = f.getSurface();
            for (double us : surface.silhouetteRulings(toViewer)) {
                List<Double> vs = new ArrayList<Double>();
                List<double[]> onRuling = new ArrayList<double[]>();
                f.crossings(us, vs, onRuling);
                if (vs.size() % 2 != 0) {
                    continue;
                }
                Collections.sort(vs);
                for (int i = 0; i + 1 < vs.size(); i += 2) {
                    double v0 = vs.get(i);
                    double v1 = vs.get(i + 1);
                    if (v1 > v0 && !covered((v0 + v1) / 2, onRuling)) {
                        List<Vec3> points = new ArrayList<Vec3>();
                        points.add(surface.evaluate(us, v0));
                        points.add(surface.evaluate(us, v1));
                        lines.add(Polyline.silhouette(f.getFace(), points));
                    }
                }
            }
        }
        return lines;
    }

    /** Whether {@code v} lies in one of the {@code ranges}. */
    private static boolean covered(double v, List<double[]> ranges) {
        for (double[] r : ranges) {
            if (v >= r[0] && v <= r[1]) {
                return true;
            }
        }
        return false;
    }
}
