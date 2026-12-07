package ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import render.EdgeTessellator;
import render.ViewDirection;
import render.Wireframe;
import step.build.ModelBuilder;
import step.build.StepModel;
import step.p21.Part21Reader;

/**
 * Entry point of the viewer. Usage:
 *
 * <pre>
 * java -cp target/classes ui.ViewerMain &lt;geometry.step&gt; [--export &lt;dir&gt;]
 * </pre>
 *
 * Without options, it opens a window that shows the wireframe of the solid, with a button
 * for each {@link ViewDirection} (dragging the mouse over the wireframe turns it to any
 * direction, and a button brings back a fixed view), a check box that shows or hides the hidden lines, and one
 * that writes beside each piece of line the number of faces in front of it (both on at first). With
 * {@code --export}, it writes one PNG image per view, with the hidden lines, into the
 * directory instead, without opening a window.
 */
public class ViewerMain {

    private static final int MAX_WARNINGS_SHOWN = 20;
    private static final int EXPORT_SIZE = 800;

    public static void main(String[] args) throws IOException {
        if (args.length != 1 && !(args.length == 3 && "--export".equals(args[1]))) {
            System.err.println("usage: java -cp target/classes ui.ViewerMain <geometry.step> [--export <dir>]");
            System.exit(2);
        }
        File file = new File(args[0]);
        StepModel model = new ModelBuilder().build(new Part21Reader().read(file));
        printWarnings(model.getWarnings());
        Wireframe wireframe = Wireframe.of(model, new EdgeTessellator());
        String summary = file.getPath() + ": " + wireframe.getPolylines().size() + " edges, "
                + wireframe.placeholderCount() + " without a supported curve, "
                + model.getWarnings().size() + " warnings";
        System.err.println(summary);
        if (args.length == 3) {
            export(wireframe, new File(args[2]));
        } else {
            show(file.getPath(), wireframe, summary);
        }
    }

    private static void printWarnings(List<String> warnings) {
        for (int i = 0; i < warnings.size() && i < MAX_WARNINGS_SHOWN; i++) {
            System.err.println("warning: " + warnings.get(i));
        }
        if (warnings.size() > MAX_WARNINGS_SHOWN) {
            System.err.println("... and " + (warnings.size() - MAX_WARNINGS_SHOWN) + " more warnings");
        }
    }

    private static void export(Wireframe wireframe, File dir) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("cannot create " + dir);
        }
        for (ViewDirection view : ViewDirection.values()) {
            BufferedImage image = new BufferedImage(EXPORT_SIZE, EXPORT_SIZE, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, EXPORT_SIZE, EXPORT_SIZE);
            WireframePanel.paintWireframe(g, wireframe, view, EXPORT_SIZE, EXPORT_SIZE, true);
            g.dispose();
            File out = new File(dir, view.name().toLowerCase() + ".png");
            ImageIO.write(image, "png", out);
            System.err.println("wrote " + out);
        }
    }

    private static void show(final String title, final Wireframe wireframe, final String summary) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                final WireframePanel panel = new WireframePanel();
                panel.setWireframe(wireframe);

                JToolBar toolBar = new JToolBar();
                toolBar.setFloatable(false);
                final ButtonGroup group = new ButtonGroup();
                for (final ViewDirection view : ViewDirection.values()) {
                    JToggleButton button = new JToggleButton(view.getLabel());
                    button.setSelected(view == panel.getView());
                    button.addActionListener(new ActionListener() {
                        @Override
                        public void actionPerformed(ActionEvent e) {
                            panel.setView(view);
                        }
                    });
                    group.add(button);
                    toolBar.add(button);
                }
                panel.addChangeListener(new ChangeListener() {
                    @Override
                    public void stateChanged(ChangeEvent e) {
                        if (panel.getView() == null) {
                            group.clearSelection();
                        }
                    }
                });
                toolBar.addSeparator();
                final JCheckBox hidden = new JCheckBox("Hidden lines", true);
                hidden.setMnemonic('H');
                hidden.addActionListener(new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        panel.setHiddenLinesShown(hidden.isSelected());
                    }
                });
                toolBar.add(hidden);
                final JCheckBox counts = new JCheckBox("Occluder counts", true);
                panel.setCountsShown(true);
                counts.setMnemonic('C');
                counts.addActionListener(new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        panel.setCountsShown(counts.isSelected());
                    }
                });
                toolBar.add(counts);

                JFrame frame = new JFrame("STEP Viewer - " + title);
                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                frame.getContentPane().add(toolBar, BorderLayout.NORTH);
                frame.getContentPane().add(panel, BorderLayout.CENTER);
                frame.getContentPane().add(new JLabel(" " + summary), BorderLayout.SOUTH);
                frame.pack();
                frame.setLocationByPlatform(true);
                frame.setVisible(true);
            }
        });
    }
}
