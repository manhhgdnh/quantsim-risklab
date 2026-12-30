package gui;

import java.awt.*;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;

final class UiStyle {
    static final Color INK = new Color(47, 45, 54);
    static final Color DARK = new Color(48, 50, 59);
    static final Color ACCENT = new Color(98, 83, 137);
    static final Color BARS = new Color(138, 121, 172);
    static final Color HEADER_SUBTITLE = new Color(196, 181, 219);
    static final Color PAPER = new Color(245, 244, 248);
    static final Color BORDER = new Color(222, 219, 230);
    static final Color MUTED = new Color(99, 95, 110);
    static final Color LOCKED = new Color(236, 232, 243);
    static final Color AMBER = new Color(157, 105, 47);
    static final Color RED = new Color(175, 70, 95);
    static final Color LOSSES = new Color(250, 235, 239);

    private UiStyle() {}

    static void install() {
        try {
            UIManager.setLookAndFeel(
                    UIManager.getSystemLookAndFeelClassName());
        } catch (ReflectiveOperationException |
                 UnsupportedLookAndFeelException ignored) {
            // Le thème Swing par défaut reste disponible.
        }
    }

    static void styleNavigation(JToggleButton button) {
        button.setUI(new javax.swing.plaf.basic.BasicToggleButtonUI());
        button.setFont(button.getFont().deriveFont(Font.BOLD, 14f));
        button.setOpaque(true);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(8, 18, 8, 18)));

        button.addItemListener(e -> updateNavigation(button));
        updateNavigation(button);
    }

    private static void updateNavigation(JToggleButton button) {
        button.setBackground(button.isSelected() ? DARK : Color.WHITE);
        button.setForeground(button.isSelected() ? Color.WHITE : INK);
    }

    static void styleRunButton(JButton button) {
        button.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        button.setFont(button.getFont().deriveFont(Font.BOLD, 14f));
        button.setBackground(ACCENT);
        button.setForeground(Color.WHITE);
        button.setOpaque(true);
        button.setBorder(
                BorderFactory.createEmptyBorder(9, 18, 9, 18));

        button.addPropertyChangeListener("enabled", e ->
                button.setBackground(
                        button.isEnabled() ? ACCENT : LOCKED));
    }

    static JLabel label(String text, int size, int weight, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(weight, (float) size));
        label.setForeground(color);
        return label;
    }

    static JPanel card(String title, JComponent content) {
        JPanel panel = new JPanel(new BorderLayout(0, 7));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));

        panel.add(label(title, 15, Font.BOLD, DARK),
                BorderLayout.NORTH);
        panel.add(content, BorderLayout.CENTER);

        return panel;
    }

    static JPanel buttons(JButton... buttons) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        panel.setOpaque(false);

        for (JButton button : buttons) {
            panel.add(button);
        }

        return panel;
    }

    static void table(JTable table) {
        table.setRowHeight(29);
        table.setFont(table.getFont().deriveFont(13f));
        table.setFillsViewportHeight(true);
        table.setBackground(Color.WHITE);
        table.setForeground(INK);
        table.setGridColor(BORDER);
        table.setShowGrid(true);
        table.setSelectionBackground(ACCENT);
        table.setSelectionForeground(Color.WHITE);
        table.getTableHeader().setReorderingAllowed(false);

        DefaultTableCellRenderer header = new DefaultTableCellRenderer();
        header.setBackground(LOCKED);
        header.setForeground(DARK);
        header.setFont(table.getFont().deriveFont(Font.BOLD));
        header.setHorizontalAlignment(SwingConstants.CENTER);
        header.setBorder(
                BorderFactory.createEmptyBorder(6, 4, 6, 4));

        table.getTableHeader().setDefaultRenderer(header);
    }

    static JScrollPane scroll(JTable table) {
        JScrollPane pane = new JScrollPane(table);
        pane.setColumnHeaderView(table.getTableHeader());
        pane.setBorder(BorderFactory.createLineBorder(BORDER));
        pane.getViewport().setBackground(Color.WHITE);
        return pane;
    }
}