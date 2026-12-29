package gui;

import application.SimulationRequest.Scheme;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableModel;
import network.QuantClient;
import network.QuantServer;
import network.RunResult;
import network.RunSpec;

public final class QuantSimFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    private final DefaultTableModel positions = new DefaultTableModel(
            new String[]{"Symbole", "Prix initial", "Quantité", "Dérive", "Volatilité"}, 0);
    private final JTable assets = new JTable(positions);
    private final CorrelationTableModel correlations;
    private final JTable matrix;

    private final JTextField horizon;
    private final JTextField steps;
    private final JTextField paths;
    private final JTextField seed;
    private final JTextField threads;
    private final JComboBox<Scheme> scheme = new JComboBox<>(Scheme.values());

    private final JButton run = new JButton("Lancer");
    private final JLabel status = new JLabel("Prêt");
    private final JProgressBar busy = new JProgressBar();
    private final JTabbedPane tabs = new JTabbedPane();
    private final PnlHistogramPanel histogram = new PnlHistogramPanel();
    private final JLabel summary = new JLabel("Lancez une simulation pour afficher ses résultats.");
    private final JLabel settings = new JLabel(" ");
    private final JLabel warning = new JLabel(" ");
    private final DefaultTableModel riskMeasures = new DefaultTableModel(
            new Object[][]{{"95 %", "—", "—"}, {"99 %", "—", "—"}},
            new String[]{"Niveau", "VaR (u.m.)", "ES (u.m.)"}) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final transient QuantClient client;

    public QuantSimFrame(int port) {
        super("QuantSim RiskLab");
        client = new QuantClient(port);

        RunSpec example = RunSpec.example();
        horizon = new JTextField(Double.toString(example.horizon()));
        steps = new JTextField(Integer.toString(example.steps()));
        paths = new JTextField(Integer.toString(example.paths()));
        seed = new JTextField(Long.toString(example.seed()));
        threads = new JTextField(Integer.toString(example.threads()));
        scheme.setSelectedItem(example.scheme());

        for (var asset : example.assets()) {
            positions.addRow(new Object[]{asset.symbol(), asset.price(), asset.quantity(),
                    asset.drift(), asset.volatility()});
        }

        correlations = new CorrelationTableModel(example);
        matrix = new JTable(correlations);
        matrix.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        assets.getTableHeader().setReorderingAllowed(false);
        matrix.getTableHeader().setReorderingAllowed(false);
        positions.addTableModelListener(event -> {
            if (event.getColumn() == 0) {
                int row = event.getFirstRow();
                String symbol = symbolAt(row);
                correlations.renameAsset(row, symbol);
                matrix.getColumnModel().getColumn(row + 1).setHeaderValue(symbol);
                matrix.getTableHeader().repaint();
            }
        });

        tabs.addTab("Configuration", configurationPanel());
        tabs.addTab("Résultats", resultsPanel());

        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.add(run, BorderLayout.WEST);
        footer.add(status, BorderLayout.CENTER);
        footer.add(busy, BorderLayout.EAST);
        busy.setVisible(false);
        run.addActionListener(event -> startRun());

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        content.add(tabs, BorderLayout.CENTER);
        content.add(footer, BorderLayout.SOUTH);
        setContentPane(content);
        setSize(980, 620);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    }

    private JPanel configurationPanel() {
        JButton add = new JButton("Ajouter");
        add.addActionListener(event -> addAsset());
        JButton remove = new JButton("Supprimer");
        remove.addActionListener(event -> removeAsset());
        JButton identity = new JButton("Matrice identité");
        identity.addActionListener(event -> {
            if (finishEdit(matrix)) {
                correlations.resetIdentity();
            }
        });

        JPanel actions = new JPanel();
        actions.add(add);
        actions.add(remove);
        actions.add(identity);
        actions.add(new JLabel("Taux : 0,20 = 20 %. Corrélations : triangle supérieur modifiable."));

        JScrollPane portfolioPane = new JScrollPane(assets);
        portfolioPane.setBorder(BorderFactory.createTitledBorder("Portefeuille"));
        JScrollPane matrixPane = new JScrollPane(matrix);
        matrixPane.setBorder(BorderFactory.createTitledBorder("Matrice de corrélation"));
        JPanel tables = new JPanel(new GridLayout(1, 2, 8, 0));
        tables.add(portfolioPane);
        tables.add(matrixPane);

        JPanel parameters = new JPanel(new GridLayout(2, 6, 8, 4));
        for (String label : new String[]{"Horizon (ans)", "Pas", "Scénarios",
                "Graine", "Threads", "Schéma"}) {
            parameters.add(new JLabel(label));
        }
        parameters.add(horizon);
        parameters.add(steps);
        parameters.add(paths);
        parameters.add(seed);
        parameters.add(threads);
        parameters.add(scheme);

        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.add(actions, BorderLayout.NORTH);
        panel.add(tables, BorderLayout.CENTER);
        panel.add(parameters, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel resultsPanel() {
        JTable table = new JTable(riskMeasures);
        table.getTableHeader().setReorderingAllowed(false);
        JPanel measures = new JPanel(new BorderLayout());
        measures.setBorder(BorderFactory.createTitledBorder("Mesures de risque"));
        measures.add(table.getTableHeader(), BorderLayout.NORTH);
        measures.add(table, BorderLayout.CENTER);

        JPanel details = new JPanel(new GridLayout(0, 1, 0, 4));
        details.add(summary);
        details.add(settings);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(details, BorderLayout.NORTH);
        top.add(measures, BorderLayout.CENTER);
        top.add(warning, BorderLayout.SOUTH);

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(top, BorderLayout.NORTH);
        panel.add(histogram, BorderLayout.CENTER);
        return panel;
    }

    private void addAsset() {
        int row = positions.getRowCount();
        if (row >= RunSpec.MAX_ASSETS) {
            showError("Le portefeuille est limité à " + RunSpec.MAX_ASSETS + " actifs.");
            return;
        }
        if (finishEdit(assets) && finishEdit(matrix)) {
            positions.addRow(new Object[]{"", 100, 1, .05, .20});
            correlations.addAsset(symbolAt(row));
        }
    }

    private void removeAsset() {
        int row = assets.getSelectedRow();
        if (row < 0) {
            showError("Sélectionnez un actif à supprimer.");
            return;
        }
        if (positions.getRowCount() == 1) {
            showError("Le portefeuille doit contenir au moins un actif.");
            return;
        }
        if (finishEdit(assets) && finishEdit(matrix)) {
            positions.removeRow(row);
            correlations.removeAsset(row);
        }
    }

    private String symbolAt(int row) {
        String symbol = String.valueOf(positions.getValueAt(row, 0)).strip();
        return symbol.isEmpty() ? "—" : symbol;
    }

    private static boolean finishEdit(JTable table) {
        return !table.isEditing() || table.getCellEditor().stopCellEditing();
    }

    private static double number(Object value, String name) {
        try {
            return Double.parseDouble(String.valueOf(value).strip().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Nombre invalide : " + name, e);
        }
    }

    private RunSpec readSpec() {
        if (!finishEdit(assets) || !finishEdit(matrix)) {
            throw new IllegalArgumentException("Terminez la saisie dans le tableau.");
        }

        int n = positions.getRowCount();
        var input = new ArrayList<RunSpec.Asset>(n);
        for (int i = 0; i < n; i++) {
            String symbol = symbolAt(i);
            input.add(new RunSpec.Asset(String.valueOf(positions.getValueAt(i, 0)),
                    number(positions.getValueAt(i, 1), symbol + " / prix"),
                    number(positions.getValueAt(i, 2), symbol + " / quantité"),
                    number(positions.getValueAt(i, 3), symbol + " / dérive"),
                    number(positions.getValueAt(i, 4), symbol + " / volatilité")));
        }

        return new RunSpec(input, correlations.toMatrix(), number(horizon.getText(), "horizon"),
                Integer.parseInt(steps.getText().strip()),
                Integer.parseInt(paths.getText().strip()),
                Long.parseLong(seed.getText().strip()),
                Integer.parseInt(threads.getText().strip()), (Scheme) scheme.getSelectedItem());
    }

    private void startRun() {
        final RunSpec request;
        try {
            request = readSpec();
        } catch (NumberFormatException e) {
            showError("Pas, scénarios, graine et threads doivent être des entiers.");
            return;
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        }

        run.setEnabled(false);
        busy.setVisible(true);
        busy.setIndeterminate(true);
        status.setText("En attente du résultat du serveur…");

        new SwingWorker<DisplayResult, Void>() {
            @Override
            protected DisplayResult doInBackground() throws Exception {
                RunResult response = client.run(request);
                return new DisplayResult(response,
                        PnlHistogramPanel.Bins.from(response.risk().getPnlDistribution()));
            }

            @Override
            protected void done() {
                try {
                    showResult(request, get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showError("Calcul interrompu.");
                } catch (ExecutionException e) {
                    showError(e.getCause().getMessage());
                } finally {
                    busy.setIndeterminate(false);
                    busy.setVisible(false);
                    run.setEnabled(true);
                }
            }
        }.execute();
    }

    private void showError(String message) {
        status.setText("Échec");
        JOptionPane.showMessageDialog(this, message, "Simulation", JOptionPane.ERROR_MESSAGE);
    }

    private void showResult(RunSpec request, DisplayResult display) {
        var risk = display.response().risk();
        summary.setText(String.format(Locale.FRANCE,
                "Valeur initiale : %.2f u.m. | Horizon : %.4g an(s) | %,d scénarios",
                risk.getInitialPortfolioValue(), request.horizon(), request.paths()));
        settings.setText(String.format(Locale.FRANCE,
                "%s | Graine : %d | %d thread(s) | Moteur : %.1f ms",
                request.scheme(), request.seed(), request.threads(),
                display.response().engineNanos() / 1e6));
        riskMeasures.setValueAt(formatRisk(risk.getValueAtRisk(.95)), 0, 1);
        riskMeasures.setValueAt(formatRisk(risk.getExpectedShortfall(.95)), 0, 2);
        riskMeasures.setValueAt(formatRisk(risk.getValueAtRisk(.99)), 1, 1);
        riskMeasures.setValueAt(formatRisk(risk.getExpectedShortfall(.99)), 1, 2);
        warning.setText(request.paths() < 1_000
                ? "Perte = −P&L. Moins de 10 observations dans la queue à 99 %."
                : "P&L = valeur terminale − valeur initiale. Perte = −P&L.");
        histogram.setBins(display.bins());
        status.setText("Terminé");
        tabs.setSelectedIndex(1);
    }

    private static String formatRisk(double value) {
        return String.format(Locale.FRANCE, "%.2f", value);
    }

    private record DisplayResult(RunResult response, PnlHistogramPanel.Bins bins) {}

    static final class CorrelationTableModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;

        private final List<String> symbols = new ArrayList<>();
        private final List<List<Object>> coefficients = new ArrayList<>();

        CorrelationTableModel(RunSpec example) {
            for (var asset : example.assets()) {
                symbols.add(asset.symbol());
            }
            for (double[] values : example.correlation()) {
                List<Object> row = new ArrayList<>();
                for (double value : values) {
                    row.add(value);
                }
                coefficients.add(row);
            }
        }

        @Override
        public int getRowCount() {
            return symbols.size();
        }

        @Override
        public int getColumnCount() {
            return symbols.size() + 1;
        }

        @Override
        public String getColumnName(int column) {
            return column == 0 ? "Actif" : symbols.get(column - 1);
        }

        @Override
        public Object getValueAt(int row, int column) {
            return column == 0 ? symbols.get(row) : coefficients.get(row).get(column - 1);
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return column > row + 1;
        }

        @Override
        public void setValueAt(Object value, int row, int column) {
            if (isCellEditable(row, column)) {
                int other = column - 1;
                coefficients.get(row).set(other, value);
                coefficients.get(other).set(row, value);
                fireTableCellUpdated(row, column);
                fireTableCellUpdated(other, row + 1);
            }
        }

        void renameAsset(int row, String symbol) {
            symbols.set(row, symbol);
            fireTableCellUpdated(row, 0);
        }

        void addAsset(String symbol) {
            List<Object> newRow = new ArrayList<>(Collections.nCopies(symbols.size(), 0.0));
            newRow.add(1.0);
            for (List<Object> row : coefficients) {
                row.add(0.0);
            }
            coefficients.add(newRow);
            symbols.add(symbol);
            fireTableStructureChanged();
        }

        void removeAsset(int index) {
            symbols.remove(index);
            coefficients.remove(index);
            for (List<Object> row : coefficients) {
                row.remove(index);
            }
            fireTableStructureChanged();
        }

        void resetIdentity() {
            for (int i = 0; i < symbols.size(); i++) {
                for (int j = 0; j < symbols.size(); j++) {
                    coefficients.get(i).set(j, i == j ? 1.0 : 0.0);
                }
            }
            fireTableDataChanged();
        }

        double[][] toMatrix() {
            int n = symbols.size();
            double[][] values = new double[n][n];
            for (int i = 0; i < n; i++) {
                values[i][i] = 1.0;
                for (int j = i + 1; j < n; j++) {
                    String pair = symbols.get(i) + " / " + symbols.get(j);
                    double value = number(coefficients.get(i).get(j), pair);
                    values[i][j] = value;
                    values[j][i] = value;
                }
            }
            return values;
        }
    }

    public static void main(String[] args) {
        int port = args.length == 0 ? QuantServer.DEFAULT_PORT : Integer.parseInt(args[0]);
        SwingUtilities.invokeLater(() -> new QuantSimFrame(port).setVisible(true));
    }
}