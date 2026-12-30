package network;

import application.SimulationReport;
import application.SimulationService;
import java.io.*;
import java.net.*;

/** Serveur local : une connexion = une simulation. */
public final class QuantServer {
    public static final int DEFAULT_PORT = 5050;
    private final SimulationService service = new SimulationService();

    public static void main(String[] args) throws IOException {
        int port = args.length == 0 ? DEFAULT_PORT : Integer.parseInt(args[0]);
        QuantServer server = new QuantServer();
        InetAddress local = InetAddress.getByName("127.0.0.1");

        try (ServerSocket listener = new ServerSocket(port, 10, local)) {
            System.out.println("QuantSim : 127.0.0.1:" + listener.getLocalPort());
            while (true) {
                // accept() attend le prochain client. Le socket est fermé après la réponse.
                try (Socket client = listener.accept()) {
                    server.handle(client);
                } catch (IOException e) {
                    System.err.println("Connexion interrompue : " + e.getMessage());
                }
            }
        }
    }

    private void handle(Socket client) throws IOException {
        client.setSoTimeout(10_000);
        DataInputStream in = new DataInputStream(new BufferedInputStream(client.getInputStream()));
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(client.getOutputStream()));
        out.writeInt(Protocol.MAGIC);

        RunResult result;
        try {
            RunSpec spec = Protocol.read(in);
            System.out.println("Calcul : " + spec.paths() + " scénarios");
            long start = System.nanoTime();
            SimulationReport report = service.run(spec.toRequest());
            long duration = System.nanoTime() - start;
            result = new RunResult(report.risk(), report.simulation().getElapsedNanos(), duration);
        } catch (IOException | IllegalArgumentException | ArithmeticException e) {
            Protocol.error(out, e.getMessage() == null ? "Requête incomplète." : e.getMessage());
            return;
        } catch (RuntimeException e) {
            System.err.println(e);
            Protocol.error(out, "Erreur de calcul sur le serveur.");
            return;
        }
        Protocol.result(out, result);
    }
}
