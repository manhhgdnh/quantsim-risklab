package gui;

import application.SimulationRequest.Scheme;
import java.awt.*;
import java.util.Locale;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import network.RunResult;
import network.RunSpec;

final class ResultsPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final JLabel summary = UiStyle.label(
            "Lancez une simulation.", 17, Font.BOLD, UiStyle.DARK);

    private final JLabel settings = UiStyle.label(
            " ", 13, Font.PLAIN, UiStyle.MUTED);

    private final JLabel timings = UiStyle.label(
            " ", 13, Font.PLAIN, UiStyle.MUTED);

    private final JLabel warning = UiStyle.label(
            " ", 12, Font.PLAIN, UiStyle.MUTED);

    private final PnlHistogramPanel histogram = new PnlHistogramPanel();

    private final DefaultTableModel measures = new DefaultTableModel(
            new Object[][]{
                    {"95 %", "—", "—"},
                    {"99 %", "—", "—"}
            },
            new String[]{"Confiance", "VaR (u.m.)", "ES (u.m.)"}) {

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    ResultsPanel() {
        super(new BorderLayout(0, 10));
        setOpaque(false);

        JTable table = new JTable(measures);
        UiStyle.table(table);

        table.setFont(table.getFont().deriveFont(Font.BOLD, 14f));
        table.setRowHeight(26);
        table.setRowSelectionAllowed(false);
        table.setFocusable(false);

        DefaultTableCellRenderer values = new DefaultTableCellRenderer();
        values.setHorizontalAlignment(SwingConstants.CENTER);
        table.setDefaultRenderer(Object.class, values);

        JPanel risk = new JPanel(new BorderLayout());
        risk.add(table.getTableHeader(), BorderLayout.NORTH);
        risk.add(table, BorderLayout.CENTER);

        JPanel details = new JPanel(new GridLayout(0, 1, 0, 2));
        details.setOpaque(false);

        details.add(summary);
        details.add(settings);
        details.add(timings);

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);

        top.add(details, BorderLayout.NORTH);
        top.add(UiStyle.card("Mesures de risque", risk),
                BorderLayout.CENTER);
        top.add(warning, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(histogram, BorderLayout.CENTER);
    }

    void display(RunSpec request, RunResult response,
                 long elapsed, PnlHistogramPanel.Bins bins) {

        var risk = response.risk();

        summary.setText(format(
                "Valeur initiale : %,.2f u.m.   •   %s an(s)   •   %,d scénarios",
                risk.getInitialPortfolioValue(),
                Double.toString(request.horizon()).replace('.', ','),
                request.paths()));

        settings.setText(format(
                "Dernière simulation réussie — %s | Graine : %d | %d pas | %d thread(s)",
                request.scheme() == Scheme.EXACT ? "Exact" : "Euler-Maruyama",
                request.seed(),
                request.steps(),
                request.threads()));

        timings.setText(format(
                "Moteur : %.1f ms   |   Service : %.1f ms   |   Aller-retour TCP : %.1f ms",
                response.engineNanos() / 1e6,
                response.serviceNanos() / 1e6,
                elapsed / 1e6));

        for (int i = 0; i < 2; i++) {
            double level = i == 0 ? .95 : .99;

            measures.setValueAt(
                    format("%,.2f", risk.getValueAtRisk(level)), i, 1);

            measures.setValueAt(
                    format("%,.2f", risk.getExpectedShortfall(level)), i, 2);
        }

        warning.setText(request.paths() < 1_000
                ? "Perte = −P&L. Moins de 10 observations dans la queue à 99 %."
                : "P&L = valeur terminale − valeur initiale. Perte = −P&L.");

        histogram.setBins(
                bins,
                risk.getValueAtRisk(.95),
                risk.getValueAtRisk(.99));
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.FRANCE, pattern, args)
                .replace('\u202f', ' ')
                .replace('\u00a0', ' ');
    }
}