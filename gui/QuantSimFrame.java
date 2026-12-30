package gui;

import java.awt.*;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import network.QuantClient;
import network.QuantServer;
import network.RunResult;
import network.RunSpec;

public final class QuantSimFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    private static final String CONFIG = "Configuration";
    private static final String RESULTS = "Résultats";

    private final transient QuantClient client;

    private final ConfigurationPanel configuration =
            new ConfigurationPanel();

    private final ResultsPanel results = new ResultsPanel();

    private final CardLayout layout = new CardLayout();
    private final JPanel pages = new JPanel(layout);

    private final JToggleButton configButton =
            new JToggleButton(CONFIG, true);

    private final JToggleButton resultsButton =
            new JToggleButton(RESULTS);

    private final JButton run =
            new JButton("Lancer la simulation");

    private final JLabel status = new JLabel("Prêt");
    private final JProgressBar busy = new JProgressBar();

    private transient DisplayResult lastResult;

    public QuantSimFrame(int port) {
        super("QuantSim RiskLab");

        client = new QuantClient(port);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(UiStyle.DARK);
        header.setBorder(
                BorderFactory.createEmptyBorder(12, 20, 12, 20));

        JPanel brand = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 12, 0));

        brand.setOpaque(false);

        brand.add(UiStyle.label(
                "QuantSim RiskLab", 22, Font.BOLD, Color.WHITE));

        brand.add(UiStyle.label(
                "Simulation de risque de portefeuille",
                13, Font.PLAIN, UiStyle.HEADER_SUBTITLE));

        header.add(brand, BorderLayout.WEST);

        header.add(UiStyle.label(
                "TCP  127.0.0.1:" + port,
                12, Font.PLAIN, Color.WHITE),
                BorderLayout.EAST);

        UiStyle.styleNavigation(configButton);
        UiStyle.styleNavigation(resultsButton);

        ButtonGroup navigation = new ButtonGroup();
        navigation.add(configButton);
        navigation.add(resultsButton);

        JPanel menu = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 0, 0));

        menu.setOpaque(false);
        menu.add(configButton);
        menu.add(resultsButton);

        configButton.addActionListener(
                e -> layout.show(pages, CONFIG));

        resultsButton.addActionListener(
                e -> layout.show(pages, RESULTS));

        pages.setOpaque(false);
        pages.add(configuration, CONFIG);
        pages.add(results, RESULTS);

        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setOpaque(false);

        status.setForeground(UiStyle.MUTED);
        busy.setVisible(false);

        UiStyle.styleRunButton(run);

        footer.add(run, BorderLayout.WEST);
        footer.add(status, BorderLayout.CENTER);
        footer.add(busy, BorderLayout.EAST);

        run.addActionListener(e -> startRun());

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setBackground(UiStyle.PAPER);
        body.setBorder(
                BorderFactory.createEmptyBorder(12, 18, 12, 18));

        body.add(menu, BorderLayout.NORTH);
        body.add(pages, BorderLayout.CENTER);
        body.add(footer, BorderLayout.SOUTH);

        JPanel content = new JPanel(new BorderLayout());

        content.add(header, BorderLayout.NORTH);
        content.add(body, BorderLayout.CENTER);

        setContentPane(content);
        setMinimumSize(new Dimension(870, 710));
        setSize(1040, 760);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    }

    private void startRun() {
        final RunSpec request;

        try {
            request = configuration.readSpec();

        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        }

        setRunning(true);

        status.setText("Calcul en cours sur le serveur…");
        status.setForeground(UiStyle.ACCENT);

        new SwingWorker<DisplayResult, Void>() {
            @Override
            protected DisplayResult doInBackground() throws Exception {
                long start = System.nanoTime();

                RunResult response = client.run(request);

                long elapsed = System.nanoTime() - start;

                return new DisplayResult(
                        request, response, elapsed,
                        PnlHistogramPanel.Bins.from(
                                response.risk().getPnlDistribution()));
            }

            @Override
            protected void done() {
                try {
                    DisplayResult data = get();

                    results.display(
                            data.request(),
                            data.response(),
                            data.elapsed(),
                            data.bins());

                    lastResult = data;

                    status.setText("Terminé");
                    status.setForeground(UiStyle.ACCENT);

                    resultsButton.setSelected(true);
                    layout.show(pages, RESULTS);

                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showError("Calcul interrompu.");

                } catch (ExecutionException e) {
                    showError(e.getCause().getMessage());

                } finally {
                    setRunning(false);
                }
            }
        }.execute();
    }

    private void setRunning(boolean running) {
        run.setEnabled(!running);
        configuration.setEditable(!running);

        busy.setIndeterminate(running);
        busy.setVisible(running);
    }

    private void showError(String message) {
        status.setForeground(UiStyle.RED);

        status.setText(lastResult == null
                ? "Échec"
                : "Échec — dernier résultat conservé");

        if (message == null) {
            message = "Erreur inattendue pendant la simulation.";
        }

        message = switch (message) {
            case "Correlation must be finite in [-1, 1]" ->
                    "Les corrélations doivent appartenir à [-1, 1].";

            case "Matrix is singular, nearly singular or not positive definite" ->
                    "La matrice doit être définie positive et non quasi singulière.";

            default -> message;
        };

        JOptionPane.showMessageDialog(
                this, message, "Simulation", JOptionPane.ERROR_MESSAGE);
    }

    private record DisplayResult(
            RunSpec request,
            RunResult response,
            long elapsed,
            PnlHistogramPanel.Bins bins) {}

    public static void main(String[] args) {
        int port = args.length == 0
                ? QuantServer.DEFAULT_PORT
                : Integer.parseInt(args[0]);

        SwingUtilities.invokeLater(() -> {
            UiStyle.install();
            new QuantSimFrame(port).setVisible(true);
        });
    }
}