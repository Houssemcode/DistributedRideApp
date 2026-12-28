package client;

import common.FeedbackType;
import common.Helpers;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Plain default-Swing helpers shared by AuthPanel, PassengerPanel, and DriverPanel.
 */
public final class UiHelpers {
    private UiHelpers() {
    }

    public static <T> void runAsync(Component parent, Callable<T> work, Consumer<T> onSuccess) {
        runAsync(parent, work, onSuccess, null, true);
    }

    public static <T> void runAsync(Component parent, Callable<T> work,
                                    Consumer<T> onSuccess, Runnable onFinally) {
        runAsync(parent, work, onSuccess, onFinally, true);
    }

    public static <T> void runAsync(Component parent, Callable<T> work,
                                    Consumer<T> onSuccess, Runnable onFinally, boolean showErrorDialog) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.call();
            }

            @Override
            protected void done() {
                try {
                    T result = get();
                    if (onSuccess != null) {
                        onSuccess.accept(result);
                    }
                } catch (Exception ex) {
                    if (showErrorDialog) {
                        showError(parent, Helpers.friendlyError(ex));
                    }
                } finally {
                    if (onFinally != null) {
                        onFinally.run();
                    }
                }
            }
        }.execute();
    }

    public static void addFormRow(JPanel panel, int row, String label, JComponent field) {
        addFormRow(panel, row, new JLabel(label), field);
    }

    public static void addFormRow(JPanel panel, int row, JLabel label, JComponent field) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.gridy = row;

        gbc.gridx = 0;
        gbc.anchor = GridBagConstraints.EAST;
        panel.add(label, gbc);

        gbc.gridx = 1;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        panel.add(field, gbc);
    }

    public static void addSummaryRow(JPanel panel, int row, String label, String value) {
        addFormRow(panel, row, label, new JLabel(value == null || value.isBlank() ? "-" : value));
    }

    public static JPanel createTitledPanel(String title) {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(title),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)
        ));
        return panel;
    }

    public static DefaultTableModel createReadOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    public static String getSelectedId(JTable table) {
        int row = table.getSelectedRow();
        return row < 0 ? null : String.valueOf(table.getModel().getValueAt(row, 0));
    }

    public static void showError(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static void showInfo(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    public static FeedbackBar createFeedbackBar(Runnable onSubmit) {
        return new FeedbackBar(onSubmit);
    }

    /**
     * Reusable Positive / Negative / Neutral feedback panel for both Passenger and Driver views.
     */
    public static final class FeedbackBar {
        private final JPanel panel = createTitledPanel("Post-Ride Feedback");
        private final JLabel promptLabel = new JLabel("Submit feedback:");
        private final JRadioButton positive = new JRadioButton("Positive", true);
        private final JRadioButton negative = new JRadioButton("Negative");
        private final JRadioButton neutral = new JRadioButton("Neutral");
        private final JButton submitButton = new JButton("Submit Feedback");

        private FeedbackBar(Runnable onSubmit) {
            ButtonGroup group = new ButtonGroup();
            group.add(positive);
            group.add(negative);
            group.add(neutral);

            JPanel radios = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            radios.add(positive);
            radios.add(negative);
            radios.add(neutral);

            submitButton.addActionListener(e -> onSubmit.run());
            panel.add(promptLabel, BorderLayout.WEST);
            panel.add(radios, BorderLayout.CENTER);
            panel.add(submitButton, BorderLayout.EAST);
            panel.setVisible(false);
        }

        public JPanel getPanel() {
            return panel;
        }

        public JButton getSubmitButton() {
            return submitButton;
        }

        public FeedbackType getSelectedFeedback() {
            if (negative.isSelected()) {
                return FeedbackType.NEGATIVE;
            }
            if (neutral.isSelected()) {
                return FeedbackType.NEUTRAL;
            }
            return FeedbackType.POSITIVE;
        }

        public void showFor(String promptText) {
            promptLabel.setText(promptText);
            panel.setVisible(true);
            panel.revalidate();
            panel.repaint();
        }

        public void hide() {
            panel.setVisible(false);
            panel.revalidate();
            panel.repaint();
        }
    }

    public static JPanel createFormPanel() {
        return new JPanel(new GridBagLayout());
    }
}
