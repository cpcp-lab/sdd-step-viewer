package step.p21;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Reads all 14 STEP files of the OrlaMechCAD-Nano dataset and compares the result with
 * counts made independently (.steering/2026-12-05-0_survey.md and 2026-12-06-0_parser.md).
 *
 * <p>The dataset is found through the system property {@code dataset.dir}. If the
 * directory does not exist, the tests are skipped.</p>
 */
public class DatasetParseTest {

    /** part directory → {instances, simple, complex}. */
    private static final Map<String, int[]> EXPECTED_COUNTS = new LinkedHashMap<String, int[]>();

    static {
        EXPECTED_COUNTS.put("part_22ef6de7e832ca666f86aa5a", new int[] {1122, 1032, 90});
        EXPECTED_COUNTS.put("part_2478c3bd693ffcf584533590", new int[] {337, 333, 4});
        EXPECTED_COUNTS.put("part_35a26fabe61a10202b6c0aad", new int[] {1060, 978, 82});
        EXPECTED_COUNTS.put("part_42716f017a384ef271a01350", new int[] {1052, 972, 80});
        EXPECTED_COUNTS.put("part_53ddd4a1319a133667aa98c9", new int[] {424, 420, 4});
        EXPECTED_COUNTS.put("part_68f581787a6f472e13fd1515", new int[] {1006, 925, 81});
        EXPECTED_COUNTS.put("part_84bc40a46ecafe8e7448a10b", new int[] {2050, 1938, 112});
        EXPECTED_COUNTS.put("part_8a8548fe7e9187aba5795d25", new int[] {2054, 1945, 109});
        EXPECTED_COUNTS.put("part_a11557b3cba843db3bf96bef", new int[] {1947, 1793, 154});
        EXPECTED_COUNTS.put("part_cf58dd1f28d8664f96c4e1ff", new int[] {312, 308, 4});
        EXPECTED_COUNTS.put("part_dbef7c737e10b2b6d708cf4d", new int[] {14261, 13652, 609});
        EXPECTED_COUNTS.put("part_ed16b5272efbd3a41fc231b1", new int[] {2784, 2564, 220});
        EXPECTED_COUNTS.put("part_f47a1e15b3fcb5089983b4b5", new int[] {2082, 1918, 164});
        EXPECTED_COUNTS.put("part_f9f781b5a29933072a3ad164", new int[] {2129, 1981, 148});
    }

    /** Parts exported by sldprt2step; all others are exported by Open CASCADE. */
    private static final String[] SLDPRT2STEP_PARTS = {
        "part_2478c3bd693ffcf584533590", "part_53ddd4a1319a133667aa98c9", "part_cf58dd1f28d8664f96c4e1ff"};

    private static final String SCHEMA = "AUTOMOTIVE_DESIGN { 1 0 10303 214 1 1 1 1 }";

    /** Parsed files, read once for all tests. */
    private static Map<String, Part21File> files;

    @BeforeClass
    public static void readDataset() throws IOException {
        String dir = System.getProperty("dataset.dir", "OrlaMechCAD-Nano");
        File parts = new File(dir, "parts");
        assumeTrue("dataset not found at " + parts.getAbsolutePath(), parts.isDirectory());
        files = new LinkedHashMap<String, Part21File>();
        Part21Reader reader = new Part21Reader();
        for (String part : EXPECTED_COUNTS.keySet()) {
            files.put(part, reader.read(new File(new File(parts, part), "geometry.step")));
        }
    }

    @Test
    public void countsPerFile() {
        int total = 0;
        for (Map.Entry<String, int[]> e : EXPECTED_COUNTS.entrySet()) {
            Part21File f = files.get(e.getKey());
            int simple = 0;
            int complex = 0;
            for (InstanceRecord r : f.records()) {
                if (r.isComplex()) {
                    complex++;
                } else {
                    simple++;
                }
            }
            int[] expected = e.getValue();
            assertEquals(e.getKey() + " instances", expected[0], f.size());
            assertEquals(e.getKey() + " simple", expected[1], simple);
            assertEquals(e.getKey() + " complex", expected[2], complex);
            total += f.size();
        }
        assertEquals(32620, total);
    }

    @Test
    public void idsRunFromOneWithoutGaps() {
        for (Map.Entry<String, Part21File> e : files.entrySet()) {
            Part21File f = e.getValue();
            for (int id = 1; id <= f.size(); id++) {
                assertTrue(e.getKey() + " #" + id, f.get(id) != null);
            }
        }
    }

    @Test
    public void headers() {
        for (Map.Entry<String, Part21File> e : files.entrySet()) {
            Header h = e.getValue().getHeader();
            assertEquals(e.getKey(), Arrays.asList(SCHEMA), h.getSchemaNames());
            String preprocessor = h.getPreprocessorVersion();
            if (Arrays.asList(SLDPRT2STEP_PARTS).contains(e.getKey())) {
                assertEquals(e.getKey(), "sldprt2step", preprocessor);
            } else {
                assertTrue(e.getKey() + ": " + preprocessor, preprocessor.startsWith("Open CASCADE STEP processor"));
            }
        }
    }

    @Test
    public void countsPerSimpleType() {
        Map<String, Integer> expected = new TreeMap<String, Integer>();
        put(expected, "CARTESIAN_POINT", 14346);
        put(expected, "DIRECTION", 2851);
        put(expected, "ORIENTED_EDGE", 1754);
        put(expected, "PCURVE", 1606);
        put(expected, "DEFINITIONAL_REPRESENTATION", 1606);
        put(expected, "LINE", 1524);
        put(expected, "VECTOR", 1524);
        put(expected, "EDGE_CURVE", 877);
        put(expected, "SURFACE_CURVE", 727);
        put(expected, "AXIS2_PLACEMENT_3D", 624);
        put(expected, "VERTEX_POINT", 598);
        put(expected, "EDGE_LOOP", 459);
        put(expected, "FACE_BOUND", 423);
        put(expected, "B_SPLINE_CURVE_WITH_KNOTS", 418);
        put(expected, "ADVANCED_FACE", 349);
        put(expected, "CIRCLE", 338);
        put(expected, "PLANE", 170);
        put(expected, "CYLINDRICAL_SURFACE", 144);
        put(expected, "AXIS2_PLACEMENT_2D", 79);
        put(expected, "SEAM_CURVE", 76);
        put(expected, "FACE_OUTER_BOUND", 36);
        put(expected, "CONICAL_SURFACE", 27);
        put(expected, "TOROIDAL_SURFACE", 6);
        put(expected, "ELLIPSE", 4);
        put(expected, "PRODUCT_RELATED_PRODUCT_CATEGORY", 11);
        for (String t : new String[] {"APPLICATION_PROTOCOL_DEFINITION", "APPLICATION_CONTEXT",
            "SHAPE_DEFINITION_REPRESENTATION", "PRODUCT_DEFINITION_SHAPE", "PRODUCT_DEFINITION",
            "PRODUCT_DEFINITION_FORMATION", "PRODUCT", "PRODUCT_CONTEXT", "PRODUCT_DEFINITION_CONTEXT",
            "ADVANCED_BREP_SHAPE_REPRESENTATION", "MANIFOLD_SOLID_BREP", "CLOSED_SHELL",
            "UNCERTAINTY_MEASURE_WITH_UNIT"}) {
            put(expected, t, 14);
        }

        Map<String, Integer> actual = new TreeMap<String, Integer>();
        for (Part21File f : files.values()) {
            for (InstanceRecord r : f.records()) {
                if (!r.isComplex()) {
                    increment(actual, r.key());
                }
            }
        }
        assertEquals(expected, actual);
    }

    @Test
    public void countsPerComplexKey() {
        Map<String, Integer> expected = new TreeMap<String, Integer>();
        put(expected, "GEOMETRIC_REPRESENTATION_CONTEXT+PARAMETRIC_REPRESENTATION_CONTEXT+REPRESENTATION_CONTEXT", 1606);
        put(expected, "BOUNDED_CURVE+B_SPLINE_CURVE+B_SPLINE_CURVE_WITH_KNOTS+CURVE"
            + "+GEOMETRIC_REPRESENTATION_ITEM+RATIONAL_B_SPLINE_CURVE+REPRESENTATION_ITEM", 199);
        put(expected, "GEOMETRIC_REPRESENTATION_CONTEXT+GLOBAL_UNCERTAINTY_ASSIGNED_CONTEXT"
            + "+GLOBAL_UNIT_ASSIGNED_CONTEXT+REPRESENTATION_CONTEXT", 14);
        put(expected, "LENGTH_UNIT+NAMED_UNIT+SI_UNIT", 14);
        put(expected, "NAMED_UNIT+PLANE_ANGLE_UNIT+SI_UNIT", 14);
        put(expected, "NAMED_UNIT+SI_UNIT+SOLID_ANGLE_UNIT", 14);

        Map<String, Integer> actual = new TreeMap<String, Integer>();
        for (Part21File f : files.values()) {
            for (InstanceRecord r : f.records()) {
                if (r.isComplex()) {
                    increment(actual, r.key());
                }
            }
        }
        assertEquals(expected, actual);
    }

    @Test
    public void spotChecksOnTheSlottedRibBracket() {
        Part21File f = files.get("part_f47a1e15b3fcb5089983b4b5");
        SimpleRecord cyl = f.get(187).asSimple();
        assertEquals("CYLINDRICAL_SURFACE", cyl.getTypeName());
        assertEquals(188, cyl.param(1).asReference());
        assertEquals(7.0, cyl.param(2).asDouble(), 1e-12);

        SimpleRecord oe = f.get(893).asSimple();
        assertEquals("ORIENTED_EDGE", oe.getTypeName());
        assertTrue(oe.param(1).isDerived());
        assertTrue(oe.param(2).isDerived());
        assertEquals(716, oe.param(3).asReference());
        assertTrue(oe.param(4).asBoolean());

        Header h = f.getHeader();
        assertEquals("Open CASCADE STEP processor 7.6", h.getPreprocessorVersion());
        assertEquals("FreeCAD", h.getOriginatingSystem());

        assertEquals(1, f.findByType("ADVANCED_BREP_SHAPE_REPRESENTATION").size());
    }

    @Test(timeout = 5000)
    public void largestFileIsReadQuickly() throws IOException {
        String dir = System.getProperty("dataset.dir", "OrlaMechCAD-Nano");
        File sprocket = new File(dir, "parts/part_dbef7c737e10b2b6d708cf4d/geometry.step");
        Part21Reader reader = new Part21Reader();
        reader.read(sprocket); // warm-up
        long start = System.nanoTime();
        Part21File f = reader.read(sprocket);
        long millis = (System.nanoTime() - start) / 1000000L;
        assertEquals(14261, f.size());
        assertTrue("reading the sprocket took " + millis + " ms", millis < 1000);
    }

    private static void put(Map<String, Integer> map, String key, int value) {
        map.put(key, Integer.valueOf(value));
    }

    private static void increment(Map<String, Integer> map, String key) {
        Integer n = map.get(key);
        map.put(key, Integer.valueOf(n == null ? 1 : n.intValue() + 1));
    }
}
