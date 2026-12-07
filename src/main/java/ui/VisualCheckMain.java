package ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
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
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import dataset.SourceContext;
import dataset.ViewIndex;
import dataset.ViewRecord;
import render.Adjustment;
import render.CameraProjection;
import render.EdgeTessellator;
import render.ViewDirection;
import render.Wireframe;
import step.build.ModelBuilder;
import step.build.StepModel;
import step.p21.Part21Reader;

/**
 * A tool for the visual checks of the task notes ({@code 2026-12-06-1_basics.md} §4.5, and the later stages). Usage:
 *
 * <pre>
 * java -cp target/classes ui.VisualCheckMain &lt;parts-dir&gt; &lt;result.csv&gt; [part-id ...]
 * </pre>
 *
 * For each part and each {@link ViewDirection}, it shows the viewer's wireframe on the left
 * (visible lines thick and solid, hidden lines thin and dashed), drawn with the camera of the
 * dataset's rendering of the view, taken from {@code parts/<id>/views/index.json} (see
 * {@link ViewIndex}). On the right, a tool bar chooses the reference: the dataset's rendering
 * of any of the seven views, or the part's drawing sheet ({@link SourceContext}). Each page
 * starts with the rendering of its own view, whose button is in bold. A check box writes
 * beside each piece of line the number of faces in front of it (on by default). The user marks each pair as pass or fail, with an optional comment. Every result is saved to the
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

    private final File partsDir;
    private final File resultFile;
    private final List<String> parts;
    private final CheckLog log;
    private final Map<String, Wireframe> wireframes = new HashMap<String, Wireframe>();
    private final Map<String, String> summaries = new HashMap<String, String>();
    /** The view index of each part; a part whose index cannot be read maps to {@code null}. */
    private final Map<String, ViewIndex> indexes = new HashMap<String, ViewIndex>();
    private final Map<String, String> indexErrors = new HashMap<String, String>();
    /** The drawing sheet of each part, or {@code null} if it cannot be read; see {@link #sheetErrors}. */
    private final Map<String, BufferedImage> sheets = new HashMap<String, BufferedImage>();
    private final Map<String, String> sheetErrors = new HashMap<String, String>();

    private int page;
    /** Whether a page is on screen, so that the comment field belongs to {@link #page}. */
    private boolean pageShown;

    /** The viewer's wireframe, drawn with the dataset's camera of the view. */
    private final WireframePanel wirePanel = new WireframePanel();
    /** The reference: a dataset rendering, or the drawing sheet. */
    private final ImagePanel referencePanel = new ImagePanel();
    /** The tool bar buttons that choose the reference: one per view, and the drawing sheet. */
    private final Map<ViewDirection, JToggleButton> viewButtons = new HashMap<ViewDirection, JToggleButton>();
    private final JToggleButton sheetButton = new JToggleButton("Drawing sheet");
    private final JLabel title = new JLabel();
    private final JLabel note = new JLabel(" ");
    private final JLabel current = new JLabel();
    private final JLabel progress = new JLabel();
    private final JTextField comment = new JTextField(40);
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
        wirePanel.setPreferredSize(new Dimension(620, 620));
        referencePanel.setPreferredSize(new Dimension(620, 620));
        wirePanel.setBorder(BorderFactory.createTitledBorder("Viewer's wireframe (with the dataset's camera)"));
        views.add(wirePanel);
        JToolBar choice = new JToolBar();
        choice.setFloatable(false);
        ButtonGroup references = new ButtonGroup();
        for (final ViewDirection v : ViewDirection.values()) {
            JToggleButton b = new JToggleButton(v.getLabel());
            b.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    showReference(v);
                }
            });
            references.add(b);
            viewButtons.put(v, b);
            choice.add(b);
        }
        choice.addSeparator();
        sheetButton.setMnemonic(KeyEvent.VK_D);
        sheetButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showReference(null);
            }
        });
        references.add(sheetButton);
        choice.add(sheetButton);
        JButton fullSize = new JButton("Sheet at full size");
        fullSize.setMnemonic(KeyEvent.VK_S);
        fullSize.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openSheet();
            }
        });
        choice.add(fullSize);
        JPanel right = new JPanel(new BorderLayout());
        right.add(choice, BorderLayout.NORTH);
        right.add(referencePanel, BorderLayout.CENTER);
        right.setBorder(BorderFactory.createTitledBorder("Reference"));
        views.add(right);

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
        final JCheckBox counts = new JCheckBox("Occluder counts", true);
        counts.setMnemonic(KeyEvent.VK_O);
        counts.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                wirePanel.setCountsShown(counts.isSelected());
            }
        });
        wirePanel.setCountsShown(true);
        buttons.add(counts);
        JPanel statusLine = new JPanel(new FlowLayout(FlowLayout.LEFT));
        statusLine.add(current);
        JPanel progressLine = new JPanel(new FlowLayout(FlowLayout.LEFT));
        progressLine.add(progress);
        JPanel status = new JPanel(new GridLayout(2, 1));
        status.add(statusLine);
        status.add(progressLine);
        JPanel bottom = new JPanel(new BorderLayout());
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
        ViewRecord record = record(part, view);
        CameraProjection camera = record == null ? null : camera(record);
        String imageName = record == null ? "none" : record.getPngPath();
        wirePanel.setWireframe(w);
        wirePanel.setView(view);
        wirePanel.setCamera(camera);
        // The reference starts with the rendering of this page's view, whose button is in bold.
        for (Map.Entry<ViewDirection, JToggleButton> e : viewButtons.entrySet()) {
            JToggleButton b = e.getValue();
            b.setFont(b.getFont().deriveFont(e.getKey() == view ? Font.BOLD : Font.PLAIN));
        }
        viewButtons.get(view).setSelected(true);
        showReference(view);

        title.setText("<html><b>" + part + "</b> (part " + (p / perPart + 1) + " of " + parts.size() + ")"
                + " &nbsp; view <b>" + view.getLabel() + "</b> (" + (p % perPart + 1) + " of " + perPart + ")"
                + " &nbsp; dataset image: " + imageName + "</html>");
        String hint = summaries.get(part);
        if (camera == null) {
            hint += " The dataset's camera is not known: the wireframe is drawn in the viewer's own view.";
        } else if ("obb_axes".equals(record.getViewDirectionFrame())) {
            hint += " Drawn with the dataset's camera, which looks along the bounding box's axes.";
        } else {
            hint += " Drawn with the dataset's camera.";
        }
        note.setText(hint);

        CheckLog.Entry entry = log.get(part, view.name());
        comment.setText(entry == null ? "" : entry.getComment());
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
        CheckLog.Entry old = log.get(part, view);
        // An adjustment recorded by an earlier version of the tool is kept.
        log.put(part, view, result, comment.getText().trim(), old == null ? Adjustment.NONE : old.getAdjustment());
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

    /** If the current page has a result and its comment was changed, saves the change, keeping the result. */
    private void keepEdits() {
        if (!pageShown) {
            return;
        }
        String part = partOf(page);
        String view = viewOf(page).name();
        CheckLog.Entry entry = log.get(part, view);
        String text = comment.getText().trim();
        if (entry != null && !entry.getComment().equals(text)) {
            log.put(part, view, entry.getResult(), text, entry.getAdjustment());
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

    /**
     * Shows on the right the dataset's rendering of {@code view} for the part on screen, or its
     * drawing sheet if {@code view} is {@code null}.
     */
    private void showReference(ViewDirection view) {
        if (!pageShown) {
            return;
        }
        String part = partOf(page);
        if (view == null) {
            referencePanel.setImage(sheet(part), sheetErrors.get(part));
            return;
        }
        ViewRecord r = record(part, view);
        if (r == null) {
            referencePanel.setImage(null, "no dataset image: " + indexErrors.get(part));
        } else {
            File image = new File(new File(partsDir, part), r.getPngPath());
            referencePanel.setImage(readImage(image), "cannot read " + image);
        }
    }

    /** Opens the drawing sheet of the page on screen at full size, in a window of its own. */
    private void openSheet() {
        if (!pageShown) {
            return;
        }
        String part = partOf(page);
        BufferedImage sheet = sheet(part);
        if (sheet == null) {
            JOptionPane.showMessageDialog(frame, sheetErrors.get(part), "Drawing sheet", JOptionPane.WARNING_MESSAGE);
            return;
        }
        JFrame window = new JFrame("Drawing sheet of " + part);
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        window.getContentPane().add(new JScrollPane(new JLabel(new ImageIcon(sheet))));
        window.setSize(1200, 900);
        window.setLocationRelativeTo(frame);
        window.setVisible(true);
    }

    /** Returns the drawing sheet of {@code part}, read once, or {@code null}. */
    private BufferedImage sheet(String part) {
        if (!sheets.containsKey(part)) {
            BufferedImage sheet = null;
            try {
                File file = SourceContext.load(new File(partsDir, part)).sheetImage(partsDir);
                if (file == null) {
                    sheetErrors.put(part, "no drawing is given for " + part);
                } else {
                    sheet = readImage(file);
                    sheetErrors.put(part, "cannot read " + file);
                }
            } catch (IOException e) {
                sheetErrors.put(part, "cannot read the source context: " + e.getMessage());
            }
            sheets.put(part, sheet);
        }
        return sheets.get(part);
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
