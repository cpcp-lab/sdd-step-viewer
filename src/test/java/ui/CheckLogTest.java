package ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import render.Adjustment;

public class CheckLogTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void roundTrip() throws IOException {
        CheckLog log = new CheckLog();
        log.put("part_a", "POS_X", CheckLog.PASS, "");
        log.put("part_a", "NEG_X", CheckLog.FAIL, "hole on the wrong side, see \"view_003\", left");
        log.put("part_b", "ISOMETRIC", CheckLog.PASS, "différent axes", new Adjustment(0.25, -1.5, 0, -0.3));
        File file = new File(tmp.getRoot(), "sub/result.csv");
        log.save(file);

        CheckLog read = CheckLog.load(file);
        assertEquals(3, read.entries().size());
        assertEquals(CheckLog.FAIL, read.get("part_a", "NEG_X").getResult());
        assertEquals("hole on the wrong side, see \"view_003\", left", read.get("part_a", "NEG_X").getComment());
        assertEquals("différent axes", read.get("part_b", "ISOMETRIC").getComment());
        assertEquals(new Adjustment(0.25, -1.5, 0, -0.3), read.get("part_b", "ISOMETRIC").getAdjustment());
        assertEquals(Adjustment.NONE, read.get("part_a", "POS_X").getAdjustment());
        assertEquals(2, read.count(CheckLog.PASS));
        assertEquals(1, read.count(CheckLog.FAIL));
    }

    @Test
    public void laterResultReplacesEarlierOne() {
        CheckLog log = new CheckLog();
        log.put("p", "POS_Z", CheckLog.FAIL, "x");
        log.put("p", "POS_Z", CheckLog.PASS, "");
        assertEquals(1, log.entries().size());
        assertEquals(CheckLog.PASS, log.get("p", "POS_Z").getResult());
        assertNull(log.get("p", "NEG_Z"));
    }

    @Test
    public void readsTheFirstFormatWithoutAdjustments() throws IOException {
        File file = tmp.newFile("old.csv");
        java.io.Writer w = new java.io.OutputStreamWriter(new java.io.FileOutputStream(file), "UTF-8");
        w.write("part,view,result,comment\npart_a,POS_X,fail,\"shift in z, slight\"\n");
        w.close();
        CheckLog log = CheckLog.load(file);
        assertEquals("shift in z, slight", log.get("part_a", "POS_X").getComment());
        assertEquals(Adjustment.NONE, log.get("part_a", "POS_X").getAdjustment());
        log.save(file);
        assertEquals(Adjustment.NONE, CheckLog.load(file).get("part_a", "POS_X").getAdjustment());
    }

    @Test
    public void missingFileGivesAnEmptyLog() throws IOException {
        assertEquals(0, CheckLog.load(new File(tmp.getRoot(), "none.csv")).entries().size());
    }

    @Test
    public void csvQuoting() {
        assertEquals("plain", CheckLog.csv("plain"));
        assertEquals("\"a,b\"", CheckLog.csv("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", CheckLog.csv("say \"hi\""));
        assertEquals(Arrays.asList("a", "b,c", "d\"e", ""), CheckLog.parseCsvLine("a,\"b,c\",\"d\"\"e\","));
    }
}
