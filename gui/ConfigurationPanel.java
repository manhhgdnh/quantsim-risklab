package gui;

import application.SimulationRequest.Scheme;
import java.awt.*;
import java.util.ArrayList;
import java.util.Objects;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import network.RunSpec;

final class ConfigurationPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final DefaultTableModel positions = new DefaultTableModel(
            new String[]{"Symbole", "Prix initial", "Quantité",
                    "Dérive", "Volatilité"}, 0);

    private final JTable assets = new JTable(positions);
    private final CorrelationTableModel correlations;
    private final JTable matrix;

    private final JTextField horizon, steps, paths, seed, threads;
    private final JComboBox<Scheme> scheme = new JComboBox<>(Scheme.values());

    private final JButton add = new JButton("Ajouter");
    private final JButton remove = new JButton("Supprimer");
    private final JButton identity = new JButton("Corrélations nulles (I)");

    ConfigurationPanel() {
        super(new BorderLayout(0, 12));
        setOpaque(false);

        RunSpec example = RunSpec.example();

        horizon = new JTextField(Double.toString(example.horizon()));
        steps = new JTextField(Integer.toString(example.steps()));
        paths = new JTextField(Integer.toString(example.paths()));
        seed = new JTextField(Long.toString(example.seed()));
        threads = new JTextField(Integer.toString(example.threads()));
        scheme.setSelectedItem(example.scheme());

        for (var asset : example.assets()) {
            positions.addRow(new Object[]{
                    asset.symbol(),
                    asset.price(),
                    asset.quantity(),
                    asset.drift(),
                    asset.volatility()
            });
        }

        correlations = new CorrelationTableModel(example);
        matrix = new JTable(correlations);
        matrix.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        UiStyle.table(assets);
        UiStyle.table(matrix);

        assets.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        DefaultTableCellRenderer numeric = new DefaultTableCellRenderer();
        numeric.setHorizontalAlignment(SwingConstants.RIGHT);

        for (int i = 1; i < assets.getColumnCount(); i++) {
            assets.getColumnModel().getColumn(i).setCellRenderer(numeric);
        }

        matrix.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable table, Object value,
                    boolean selected, boolean focus,
                    int row, int column) {

                super.getTableCellRendererComponent(
                        table, value, selected, focus, row, column);

                setHorizontalAlignment(column == 0 ? LEFT : CENTER);

                if (!selected) {
                    setBackground(table.isCellEditable(row, column)
                            ? Color.WHITE : UiStyle.LOCKED);

                    setForeground(table.isCellEditable(row, column)
                            ? UiStyle.INK : UiStyle.MUTED);
                }

                return this;
            }
        });

        scheme.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index,
                    boolean selected, boolean focus) {

                super.getListCellRendererComponent(
                        list, value, index, selected, focus);

                setText(value == Scheme.EXACT ? "Exact" : "Euler-Maruyama");
                return this;
            }
        });

        positions.addTableModelListener(event -> {
            if (event.getColumn() == 0) {
                int row = event.getFirstRow();
                String symbol = symbolAt(row);

                correlations.renameAsset(row, symbol);
                matrix.getColumnModel().getColumn(row + 1).setHeaderValue(symbol);
                matrix.getTableHeader().repaint();
            }
        });

        add.addActionListener(e -> addAsset());
        remove.addActionListener(e -> removeAsset());

        identity.addActionListener(e -> {
            if (finishEdit(matrix)) {
                correlations.resetIdentity();
            }
        });

        identity.setToolTipText(
                "Matrice identité : tous les coefficients hors diagonale deviennent nuls.");

        JPanel portfolio = UiStyle.card(
                "Portefeuille", UiStyle.scroll(assets));

        portfolio.add(
                UiStyle.buttons(add, remove), BorderLayout.SOUTH);

        JPanel correlation = UiStyle.card(
                "Matrice de corrélation", UiStyle.scroll(matrix));

        correlation.add(
                UiStyle.buttons(identity), BorderLayout.SOUTH);

        JPanel tables = new JPanel(new GridBagLayout());
        tables.setOpaque(false);

        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;

        c.gridx = 0;
        c.weightx = .6;
        c.insets = new Insets(0, 0, 0, 6);
        tables.add(portfolio, c);

        c.gridx = 1;
        c.weightx = .4;
        c.insets = new Insets(0, 6, 0, 0);
        tables.add(correlation, c);

        JPanel parameters = new JPanel(new GridLayout(2, 3, 12, 9));
        parameters.setOpaque(false);

        parameters.add(field("Horizon (ans)", horizon));
        parameters.add(field("Nombre de pas", steps));
        parameters.add(field("Nombre de scénarios", paths));
        parameters.add(field("Graine aléatoire", seed));
        parameters.add(field("Threads", threads));
        parameters.add(field("Schéma de simulation", scheme));

        add(UiStyle.label(
                "Double-cliquez pour modifier. Taux en décimal (0,20 = 20 %). "
                        + "Corrélations : triangle supérieur.",
                12, Font.PLAIN, UiStyle.MUTED),
                BorderLayout.NORTH);

        add(tables, BorderLayout.CENTER);
        add(UiStyle.card("Paramètres Monte-Carlo", parameters),
                BorderLayout.SOUTH);
    }

    private JPanel field(String text, JComponent input) {
        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.setOpaque(false);

        JLabel label = UiStyle.label(text, 13, Font.PLAIN, UiStyle.INK);
        label.setLabelFor(input);

        panel.add(label, BorderLayout.NORTH);
        panel.add(input, BorderLayout.CENTER);

        return panel;
    }

    private void addAsset() {
        int row = positions.getRowCount();

        if (row >= RunSpec.MAX_ASSETS) {
            error("Le portefeuille est limité à "
                    + RunSpec.MAX_ASSETS + " actifs.");
            return;
        }

        if (finishEdit(assets) && finishEdit(matrix)) {
            positions.addRow(new Object[]{"", 100, 1, .05, .20});
            correlations.addAsset(symbolAt(row));

            assets.setRowSelectionInterval(row, row);
            assets.scrollRectToVisible(
                    assets.getCellRect(row, 0, true));
        }
    }

    private void removeAsset() {
        int row = assets.getSelectedRow();

        if (row < 0 || positions.getRowCount() == 1) {
            error(row < 0
                    ? "Sélectionnez un actif à supprimer."
                    : "Le portefeuille doit contenir au moins un actif.");
            return;
        }

        if (finishEdit(assets) && finishEdit(matrix)) {
            positions.removeRow(row);
            correlations.removeAsset(row);
        }
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(
                this, message, "Configuration", JOptionPane.ERROR_MESSAGE);
    }

    private String symbolAt(int row) {
        String symbol = Objects.toString(
                positions.getValueAt(row, 0), "").strip();

        return symbol.isEmpty() ? "—" : symbol;
    }

    private static boolean finishEdit(JTable table) {
        return !table.isEditing()
                || table.getCellEditor().stopCellEditing();
    }

    static double number(Object value, String name) {
        try {
            return Double.parseDouble(
                    String.valueOf(value).strip().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Nombre invalide : " + name, e);
        }
    }

    RunSpec readSpec() {
        if (!finishEdit(assets) || !finishEdit(matrix)) {
            throw new IllegalArgumentException(
                    "Terminez la saisie dans les tableaux.");
        }

        var input = new ArrayList<RunSpec.Asset>();

        for (int i = 0; i < positions.getRowCount(); i++) {
            String symbol = symbolAt(i);

            input.add(new RunSpec.Asset(
                    Objects.toString(positions.getValueAt(i, 0), ""),
                    number(positions.getValueAt(i, 1), symbol + " / prix"),
                    number(positions.getValueAt(i, 2), symbol + " / quantité"),
                    number(positions.getValueAt(i, 3), symbol + " / dérive"),
                    number(positions.getValueAt(i, 4), symbol + " / volatilité")
            ));
        }

        try {
            return new RunSpec(
                    input,
                    correlations.toMatrix(),
                    number(horizon.getText(), "horizon"),
                    Integer.parseInt(steps.getText().strip()),
                    Integer.parseInt(paths.getText().strip()),
                    Long.parseLong(seed.getText().strip()),
                    Integer.parseInt(threads.getText().strip()),
                    (Scheme) scheme.getSelectedItem()
            );
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Pas, scénarios, graine et threads : entiers requis.", e);
        }
    }

    void setEditable(boolean editable) {
        for (JComponent component : new JComponent[]{
                assets, matrix, add, remove, identity,
                horizon, steps, paths, seed, threads, scheme
        }) {
            component.setEnabled(editable);
        }
    }
}