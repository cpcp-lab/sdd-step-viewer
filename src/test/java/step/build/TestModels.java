package step.build;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;

import step.p21.Part21Reader;

/** Loads models for tests: the synthetic solids from the class path, and parts of the dataset. */
public final class TestModels {

    private TestModels() {
    }

    /** Builds a synthetic solid from {@code src/test/resources/step/<name>}. */
    public static StepModel fixture(String name) throws IOException {
        InputStream in = TestModels.class.getResourceAsStream("/step/" + name);
        if (in == null) {
            throw new IOException("test resource /step/" + name + " not found");
        }
        Reader reader = new InputStreamReader(in, "ISO-8859-1");
        try {
            return new ModelBuilder().build(new Part21Reader().read(reader));
        } finally {
            reader.close();
        }
    }

    /** Returns the {@code parts} directory of the dataset (system property {@code dataset.dir}). */
    public static File datasetParts() {
        return new File(System.getProperty("dataset.dir", "OrlaMechCAD-Nano"), "parts");
    }

    /** Builds the solid of a dataset part, e.g. {@code part_2478c3bd693ffcf584533590}. */
    public static StepModel part(String partId) throws IOException {
        File file = new File(new File(datasetParts(), partId), "geometry.step");
        return new ModelBuilder().build(new Part21Reader().read(file));
    }
}
