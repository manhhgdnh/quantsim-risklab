package validation;

import application.SimulationRequest.Scheme;
import application.SimulationService;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Arrays;
import java.util.Locale;
import network.QuantClient;
import network.QuantServer;
import network.RunSpec;

public final class TcpValidation {

    // QSR1 protocol constants.
    private static final int MAGIC = 0x51535231;
    private static final int ERROR = 3;

    private TcpValidation() {
    }

    public static void main(String[] args) throws Exception {

        int port = args.length == 0
                ? QuantServer.DEFAULT_PORT
                : Integer.parseInt(args[0]);

        QuantClient client = new QuantClient(port);
        RunSpec example = RunSpec.example();
        SimulationService service = new SimulationService();

        System.out.println(
                "scheme,workers,repeat,engineMillis,"
                + "serviceMillis,roundTripMillis");

        for (Scheme scheme : Scheme.values()) {

            double[] baseline = null;

            for (int workers : new int[]{1, 2, 4}) {

                RunSpec request = new RunSpec(
                        example.assets(),
                        example.correlation(),
                        example.horizon(),
                        example.steps(),
                        example.paths(),
                        example.seed(),
                        workers,
                        scheme);

                var direct = service.run(request.toRequest()).risk();

                // Warm-up before the timed runs.
                client.run(request);

                for (int repeat = 1; repeat <= 3; repeat++) {

                    long start = System.nanoTime();
                    var remote = client.run(request);
                    long elapsed = System.nanoTime() - start;

                    if (!direct.equals(remote.risk())) {
                        throw new AssertionError(
                                "TCP results differ from direct results.");
                    }

                    double[] pnl = remote.risk().getPnlDistribution();

                    if (baseline == null) {
                        baseline = pnl;
                    }

                    if (!Arrays.equals(baseline, pnl)) {
                        throw new AssertionError(
                                "P&L changed when repeating "
                                + "or changing workers.");
                    }

                    System.out.printf(
                            Locale.ROOT,
                            "%s,%d,%d,%.3f,%.3f,%.3f%n",
                            scheme,
                            workers,
                            repeat,
                            remote.engineNanos() / 1e6,
                            remote.serviceNanos() / 1e6,
                            elapsed / 1e6);
                }
            }
        }

        System.err.println(
                "PASS: direct = TCP, repeatable "
                + "with 1, 2 and 4 workers.");

        // Invalid requests sent directly through TCP.
        expectRejected(port, 0, 100.0, 1.0, "zero scenarios");

        expectRejected(
                port, 100, Double.NaN, 1.0, "NaN price");

        expectRejected(
                port, 100, 100.0, 0.8,
                "invalid correlation diagonal");

        // Disconnect before sending the complete request.
        try (Socket socket = new Socket()) {
            socket.connect(
                    new InetSocketAddress("127.0.0.1", port), 3000);

            new DataOutputStream(
                    socket.getOutputStream()).writeInt(MAGIC);
        }

        // Verify that the server still accepts valid requests.
        var direct = service.run(example.toRequest()).risk();
        var recovered = client.run(example).risk();

        if (!direct.equals(recovered)) {
            throw new AssertionError("Server recovery failed.");
        }

        System.err.println(
                "PASS: server recovery after incomplete request.");

        System.err.println("PASS: all TCP validation checks.");
    }

    private static void expectRejected(
            int port,
            int paths,
            double price,
            double diagonal,
            String label) throws IOException {

        try (Socket socket = new Socket()) {

            socket.connect(
                    new InetSocketAddress("127.0.0.1", port), 3000);
            socket.setSoTimeout(5000);

            var out = new DataOutputStream(socket.getOutputStream());
            var in = new DataInputStream(socket.getInputStream());

            // Send a one-asset request using the QSR1 protocol.
            out.writeInt(MAGIC);
            out.writeByte(1);
            out.writeDouble(1.0);
            out.writeInt(128);
            out.writeInt(paths);
            out.writeLong(2026);
            out.writeInt(1);
            out.writeByte(0);

            // Asset A: symbol, price, quantity, drift, volatility.
            out.writeByte(1);
            out.writeByte('A');
            out.writeDouble(price);
            out.writeDouble(10.0);
            out.writeDouble(0.05);
            out.writeDouble(0.2);

            // Correlation matrix of size 1 x 1.
            out.writeDouble(diagonal);
            out.flush();

            if (in.readInt() != MAGIC
                    || in.readUnsignedByte() != ERROR) {

                throw new AssertionError(
                        "Invalid request accepted: " + label);
            }

            String message = in.readUTF();

            if (message.isBlank()) {
                throw new AssertionError(
                        "Missing error message: " + label);
            }

            System.err.println(
                    "PASS: " + label + " rejected: " + message);
        }
    }
}
