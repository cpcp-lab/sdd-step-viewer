package ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class VisualCheckMainTest {

    @Test
    public void niceStepIsOneTwoOrFiveTimesAPowerOfTen() {
        assertEquals(0.005, VisualCheckMain.niceStep(0.0043), 1e-15);
        assertEquals(0.002, VisualCheckMain.niceStep(0.0021), 1e-15);
        assertEquals(1, VisualCheckMain.niceStep(1.2), 1e-15);
        assertEquals(10, VisualCheckMain.niceStep(8), 1e-15);
        assertEquals(0.01, VisualCheckMain.niceStep(0), 1e-15);
    }
}
