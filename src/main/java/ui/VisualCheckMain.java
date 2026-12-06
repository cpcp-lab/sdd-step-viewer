package ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import dataset.ViewIndex;
import geom.Vec3;
import render.Adjustment;
import dataset.ViewRecord;
import render.CameraProjection;
import render.EdgeTessellator;
import render.ViewDirection;
import render.Wireframe;
import step.build.ModelBuilder;
import step.build.StepModel;
import step.p21.Part21Reader;

/**
 * A tool for the visual check of task note {@code 2026-12-06-1_basics.md} §4.5. Usage:
 *
 * <pre>
 * java -cp target/classes ui.VisualCheckMain &lt;parts-dir&gt; &lt;result.csv&gt; [part-id ...]
 * </pre>
 *
 * For each part and each {@link ViewDirection}, it shows the dataset's rendering of the view
 * with the viewer's wireframe drawn over it in red on the left, and the rendering alone on
 * the right. The image and the camera that made it are taken from
 * {@code parts/<id>/views/index.json} (see {@link ViewIndex}); the wireframe is drawn with
 * that camera, so the two can be compared pixel by pixel. If the two do not quite agree, sliders move the
 * model (along x, y, z, and by a rotation about the vertical line through the center of its
 * bounding box) until they do; the motion is recorded with the result, as a measure of the
 * error. The user marks each pair as pass or fail, with an optional comment. Every result is saved to the
 * CSV file at once (see {@link CheckLog}); when the tool is started again with the same
 * file, it shows the earlier results and starts at the first pair without one. After the
 * result of the last pair, it shows a summary and closes.
 *
 * <p>Without part ids, all parts in {@code parts-dir} are checked.</p>
 */
public class VisualCheckMain {

    /** The dataset's {@code view_role} of each view. */
    static final Map<ViewDirection, String> VIEW_ROLE = new HashMap<ViewDirection, String>();

    static {
        VIEW_ROLE.put(ViewDirection.ISOMETRIC, "isometric");
        VIEW_ROLE.put(ViewDirection.POS_X, "positive_x");
        VIEW_ROLE.put(ViewDirection.NEG_X, "negative_x");
        VIEW_ROLE.put(ViewDirection.POS_Y, "positive_y");
        VIEW_ROLE.put(ViewDirection.NEG_Y, "negative_y");
        VIEW_ROLE.put(ViewDirection.POS_Z, "positive_z");
        VIEW_ROLE.put(ViewDirection.NEG_Z, "negative_z");
    }

    private static final Color PASS_COLOR = new Color(30, 140, 60);
    private static final Color FAIL_COLOR = new Color(200, 40, 40);

    /** Slider steps on each side of zero. */
    static final int SLIDER_STEPS = 1000;
    /** The rotation per slider step, in degrees: the sliders cover ±10°. */
    static final double ROTATION_STEP = 0.01;
    /** The translation per slider step is about this fraction of the part's size: ±5 % or so. */
    static final double TRANSLATION_FRACTION = 5e-5;

    private final File partsDir;
    private final File resultFile;
    private final List<String> parts;
    private final CheckLog log;
    private final Map<String, Wireframe> wireframes = new HashMap<String, Wireframe>();
    private final Map<String, String> summaries = new HashMap<String, String>();
    /** The view index of each part; a part whose index cannot be read maps to {@code null}. */
    private final Map<String, ViewIndex> indexes = new HashMap<String, ViewIndex>();
    private final Map<String, String> indexErrors = new HashMap<String, String>();

    private int page;
    /** Whether a page is on screen, so that the comment field belongs to {@link #page}. */
    private boolean pageShown;

    /** The dataset image with the wireframe over it. */
    private final ImagePanel imagePanel = new ImagePanel();
    /** The dataset image alone. */
    private final ImagePanel plainPanel = new ImagePanel();
    private final JLabel title = new JLabel();
    private final JLabel note = new JLabel(" ");
    private final JLabel current = new JLabel();
    private final JLabel progress = new JLabel();
    private final JTextField comment = new JTextField(40);
    /** Sliders for dx, dy, dz (in translation steps) and rz (in rotation steps). */
    private final JSlider[] sliders = new JSlider[4];
    private final JLabel[] sliderValues = new JLabel[4];
    /** The translation per slider step of the current part, in model units. */
    private double translationStep = 0.01;
    /** Whether the sliders are being set by the program, so that their events are ignored. */
    private boolean settingSliders;
    private JFrame frame;

    VisualCheckMain(File partsDir, File resultFile, List<String> parts, CheckLog log) {
        this.partsDir = partsDir;
        this.resultFile = resultFile;
        this.parts = parts;
        this.log = log;
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.err.println("usage: java -cp target/classes ui.VisualCheckMain <parts-dir> <result.csv> [part-id ...]");
            System.exit(2);
        }
        File partsDir = new File(args[0]);
        if (!partsDir.isDirectory()) {
            System.err.println("not a directory: " + partsDir);
            System.exit(2);
        }
        List<String> parts = new ArrayList<String>();
        if (args.length > 2) {
            parts.addAll(Arrays.asList(args).subList(2, args.length));
        } else {
            String[] names = partsDir.list();
            Arrays.sort(names);
            for (String name : names) {
                if (new File(new File(partsDir, name), "geometry.step").isFile()) {
                    parts.add(name);
                }
            }
        }
        File resultFile = new File(args[1]);
        final VisualCheckMain tool = new VisualCheckMain(partsDir, resultFile, parts, CheckLog.load(resultFile));
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                tool.open();
            }
        });
    }

    private int pageCount() {
        return parts.size() * ViewDirection.values().length;
    }

    private String partOf(int p) {
        return parts.get(p / ViewDirection.values().length);
    }

    private ViewDirection viewOf(int p) {
        return ViewDirection.values()[p % ViewDirection.values().length];
    }

    private void open() {
        buildFrame();
        frame.setLocationByPlatform(true);
        frame.setVisible(true);
        go(firstUnchecked());
    }

    /** Builds the window without showing it. */
    JFrame buildFrame() {
        JPanel views = new JPanel(new GridLayout(1, 2, 8, 0));
        imagePanel.setPreferredSize(new Dimension(620, 620));
        plainPanel.setPreferredSize(new Dimension(620, 620));
        imagePanel.setBorder(BorderFactory.createTitledBorder("Dataset rendering with the viewer's wireframe (red)"));
        plainPanel.setBorder(BorderFactory.createTitledBorder("Dataset rendering only"));
        views.add(imagePanel);
        views.add(plainPanel);

        JPanel top = new JPanel(new GridLayout(2, 1));
        top.add(title);
        top.add(note);
        top.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        JButton prev = new JButton("< Prev");
        JButton next = new JButton("Next >");
        JButton pass = new JButton("Pass");
        JButton fail = new JButton("Fail");
        prev.setMnemonic(KeyEvent.VK_B);
        next.setMnemonic(KeyEvent.VK_N);
        pass.setMnemonic(KeyEvent.VK_P);
        fail.setMnemonic(KeyEvent.VK_F);
        pass.setForeground(PASS_COLOR);
        fail.setForeground(FAIL_COLOR);
        prev.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                go(page - 1);
            }
        });
        next.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                go(page + 1);
            }
        });
        pass.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                record(CheckLog.PASS);
            }
        });
        fail.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                record(CheckLog.FAIL);
            }
        });

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(prev);
        buttons.add(pass);
        buttons.add(fail);
        buttons.add(new JLabel("Comment:"));
        buttons.add(comment);
        buttons.add(next);
        JPanel statusLine = new JPanel(new FlowLayout(FlowLayout.LEFT));
        statusLine.add(current);
        JPanel progressLine = new JPanel(new FlowLayout(FlowLayout.LEFT));
        progressLine.add(progress);
        JPanel status = new JPanel(new GridLayout(2, 1));
        status.add(statusLine);
        status.add(progressLine);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(adjustmentPanel(), BorderLayout.NORTH);
        bottom.add(buttons, BorderLayout.CENTER);
        bottom.add(status, BorderLayout.SOUTH);

        frame = new JFrame("STEP Viewer - visual check");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.getContentPane().add(top, BorderLayout.NORTH);
        frame.getContentPane().add(views, BorderLayout.CENTER);
        frame.getContentPane().add(bottom, BorderLayout.SOUTH);
        frame.pack();
        return frame;
    }

    /** The four sliders, in two rows of two, and a button to set them back to zero. */
    private JPanel adjustmentPanel() {
        String[] names = {"Move X", "Move Y", "Move Z", "Rotate Z"};
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createTitledBorder(
                "Adjustment of the wireframe (rotation about the vertical axis through the center of the part)"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 4, 0, 4);
        ChangeListener listener = new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                if (!settingSliders) {
                    showAdjustment();
                }
            }
        };
        for (int i = 0; i < 4; i++) {
            sliders[i] = new JSlider(-SLIDER_STEPS, SLIDER_STEPS, 0);
            sliders[i].addChangeListener(listener);
            sliderValues[i] = new JLabel();
            sliderValues[i].setPreferredSize(new Dimension(110, 16));
            c.gridy = i / 2;
            c.gridx = (i % 2) * 3;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            panel.add(new JLabel(names[i]), c);
            c.gridx++;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            panel.add(sliders[i], c);
            c.gridx++;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            panel.add(sliderValues[i], c);
        }
        JButton reset = new JButton("Reset");
        reset.setMnemonic(KeyEvent.VK_R);
        reset.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                setSliders(Adjustment.NONE);
            }
        });
        c.gridx = 6;
        c.gridy = 0;
        c.gridheight = 2;
        panel.add(reset, c);
        return panel;
    }

    /** The adjustment that the sliders show. */
    Adjustment currentAdjustment() {
        return new Adjustment(round(sliders[0].getValue() * translationStep),
                round(sliders[1].getValue() * translationStep), round(sliders[2].getValue() * translationStep),
                round(sliders[3].getValue() * ROTATION_STEP));
    }

    /** Rounds away the binary noise of step × count, e.g. 0.30000000000000004. */
    private static double round(double v) {
        return Math.round(v * 1e9) / 1e9;
    }

    /** Sets the sliders to {@code a}, as far as their range allows, and shows it. */
    void setSliders(Adjustment a) {
        settingSliders = true;
        try {
            sliders[0].setValue((int) Math.round(a.getDx() / translationStep));
            sliders[1].setValue((int) Math.round(a.getDy() / translationStep));
            sliders[2].setValue((int) Math.round(a.getDz() / translationStep));
            sliders[3].setValue((int) Math.round(a.getRzDegrees() / ROTATION_STEP));
        } finally {
            settingSliders = false;
        }
        showAdjustment();
    }

    /** Shows the sliders' adjustment in their labels and in both panels. */
    private void showAdjustment() {
        Adjustment a = currentAdjustment();
        int decimals = Math.max(0, (int) -Math.floor(Math.log10(translationStep)));
        String mm = "%+." + decimals + "f mm";
        sliderValues[0].setText(String.format(Locale.ROOT, mm, a.getDx()));
        sliderValues[1].setText(String.format(Locale.ROOT, mm, a.getDy()));
        sliderValues[2].setText(String.format(Locale.ROOT, mm, a.getDz()));
        sliderValues[3].setText(String.format(Locale.ROOT, "%+.2f deg", a.getRzDegrees()));
        imagePanel.setAdjustment(a);
    }

    /** Returns 1, 2, or 5 times a power of ten, close to {@code raw}. */
    static double niceStep(double raw) {
        if (!(raw > 0) || Double.isInfinite(raw)) {
            return 0.01;
        }
        double p = Math.pow(10, Math.floor(Math.log10(raw)));
        double m = raw / p;
        return (m < 1.5 ? 1 : m < 3.5 ? 2 : m < 7.5 ? 5 : 10) * p;
    }

    /** Sets the translation step for a part, from the size of its bounding box. */
    private void setTranslationStep(Wireframe w) {
        Vec3[] b = w.bounds();
        double size = b == null ? 0 : b[1].sub(b[0]).length();
        translationStep = niceStep(size * TRANSLATION_FRACTION);
    }

    private int firstUnchecked() {
        for (int p = 0; p < pageCount(); p++) {
            if (log.get(partOf(p), viewOf(p).name()) == null) {
                return p;
            }
        }
        return 0;
    }

    /** Shows page {@code p}, keeping any edited comment of the current page. */
    void go(int p) {
        if (p < 0 || p >= pageCount()) {
            return;
        }
        keepEdits();
        page = p;
        pageShown = true;
        String part = partOf(p);
        ViewDirection view = viewOf(p);
        int perPart = ViewDirection.values().length;

        Wireframe w = wireframe(part);
        setTranslationStep(w);
        ViewRecord record = record(part, view);
        CameraProjection camera = record == null ? null : camera(record);
        String imageName;
        if (record != null) {
            File image = new File(new File(partsDir, part), record.getPngPath());
            imageName = record.getPngPath();
            BufferedImage picture = readImage(image);
            imagePanel.setImage(picture, "cannot read " + image);
            plainPanel.setImage(picture, "cannot read " + image);
            imagePanel.setOverlay(wireframe(part), camera);
        } else {
            imageName = "none";
            imagePanel.setImage(null, "no dataset image: " + indexErrors.get(part));
            plainPanel.setImage(null, "no dataset image: " + indexErrors.get(part));
            imagePanel.setOverlay(null, null);
        }

        title.setText("<html><b>" + part + "</b> (part " + (p / perPart + 1) + " of " + parts.size() + ")"
                + " &nbsp; view <b>" + view.getLabel() + "</b> (" + (p % perPart + 1) + " of " + perPart + ")"
                + " &nbsp; dataset image: " + imageName + "</html>");
        String hint = summaries.get(part);
        if (camera == null) {
            hint += " No wireframe: the dataset's camera is not known.";
        } else if ("obb_axes".equals(record.getViewDirectionFrame())) {
            hint += " Drawn with the dataset's camera, which looks along the bounding box's axes.";
        } else {
            hint += " Drawn with the dataset's camera.";
        }
        note.setText(hint);

        CheckLog.Entry entry = log.get(part, view.name());
        comment.setText(entry == null ? "" : entry.getComment());
        setSliders(entry == null ? Adjustment.NONE : entry.getAdjustment());
        showStatus(entry);
    }

    private void showStatus(CheckLog.Entry entry) {
        if (entry == null) {
            current.setText("Not checked yet.");
            current.setForeground(Color.DARK_GRAY);
        } else if (CheckLog.PASS.equals(entry.getResult())) {
            current.setText("Recorded: PASS.");
            current.setForeground(PASS_COLOR);
        } else {
            current.setText("Recorded: FAIL.");
            current.setForeground(FAIL_COLOR);
        }
        progress.setText("Pass " + count(CheckLog.PASS) + ", fail " + count(CheckLog.FAIL) + ", of "
                + pageCount() + ".   Saved to " + resultFile.getPath());
    }

    /** Returns the number of pairs of this run (not of the whole log) with the given result. */
    private int count(String result) {
        int n = 0;
        for (int p = 0; p < pageCount(); p++) {
            CheckLog.Entry e = log.get(partOf(p), viewOf(p).name());
            if (e != null && e.getResult().equals(result)) {
                n++;
            }
        }
        return n;
    }

    /** Records a result for the current page, saves the log, and moves to the next page. */
    private void record(String result) {
        String part = partOf(page);
        String view = viewOf(page).name();
        log.put(part, view, result, comment.getText().trim(), currentAdjustment());
        if (save()) {
            if (page + 1 < pageCount()) {
                go(page + 1);
            } else {
                showStatus(log.get(part, view));
                int unchecked = pageCount() - count(CheckLog.PASS) - count(CheckLog.FAIL);
                JOptionPane.showMessageDialog(frame, "That was the last view. Pass " + count(CheckLog.PASS)
                        + ", fail " + count(CheckLog.FAIL) + ", of " + pageCount() + "."
                        + (unchecked > 0 ? " " + unchecked + " not checked yet; start again to check them." : "")
                        + "\nThe results are saved in " + resultFile.getPath() + ". The tool now closes.");
                frame.dispose();
                // The results are saved; exit at once rather than wait for AWT to shut down.
                System.exit(0);
            }
        }
    }

    /**
     * If the current page has a result and its comment or adjustment was changed, saves the
     * change, keeping the result.
     */
    private void keepEdits() {
        if (!pageShown) {
            return;
        }
        String part = partOf(page);
        String view = viewOf(page).name();
        CheckLog.Entry entry = log.get(part, view);
        String text = comment.getText().trim();
        Adjustment a = currentAdjustment();
        if (entry != null && !(entry.getComment().equals(text) && entry.getAdjustment().equals(a))) {
            log.put(part, view, entry.getResult(), text, a);
            save();
        }
    }

    private boolean save() {
        try {
            log.save(resultFile);
            return true;
        } catch (IOException e) {
            JOptionPane.showMessageDialog(frame, "Cannot save the results: " + e.getMessage(), "Error",
                    JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    private Wireframe wireframe(String part) {
        Wireframe w = wireframes.get(part);
        if (w == null) {
            File file = new File(new File(partsDir, part), "geometry.step");
            try {
                StepModel model = new ModelBuilder().build(new Part21Reader().read(file));
                w = Wireframe.of(model, new EdgeTessellator());
                summaries.put(part, w.getPolylines().size() + " edges, " + w.placeholderCount()
                        + " drawn as placeholders (dashed orange), " + model.getWarnings().size() + " warnings.");
            } catch (IOException e) {
                w = new Wireframe(new ArrayList<render.Polyline>());
                summaries.put(part, "cannot read " + file + ": " + e.getMessage());
            } catch (RuntimeException e) {
                w = new Wireframe(new ArrayList<render.Polyline>());
                summaries.put(part, "cannot build " + file + ": " + e.getMessage());
            }
            wireframes.put(part, w);
        }
        return w;
    }

    /** Returns the dataset's record of a view of a part, or {@code null} if there is none. */
    private ViewRecord record(String part, ViewDirection view) {
        if (!indexes.containsKey(part)) {
            ViewIndex index = null;
            try {
                index = ViewIndex.load(new File(partsDir, part));
            } catch (IOException e) {
                indexErrors.put(part, e.getMessage());
            }
            indexes.put(part, index);
        }
        ViewIndex index = indexes.get(part);
        if (index == null) {
            return null;
        }
        ViewRecord r = index.byRole(VIEW_ROLE.get(view));
        if (r == null) {
            indexErrors.put(part, "no view with the role " + VIEW_ROLE.get(view));
        }
        return r;
    }

    private static CameraProjection camera(ViewRecord r) {
        return new CameraProjection(r.getViewMatrix(), r.getProjectionMatrix(), r.getWidth(), r.getHeight());
    }

    private static BufferedImage readImage(File file) {
        try {
            return ImageIO.read(file);
        } catch (IOException e) {
            return null;
        }
    }
}
