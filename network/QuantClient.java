package network;

import java.io.*;
import java.net.*;

/** Client TCP réutilisable, sans dépendance graphique. */
public final class QuantClient {
    private final int port;

    public QuantClient(int port) {
        this.port = port;
    }

    /** Appel bloquant : à exécuter hors du fil graphique. */
    public RunResult run(RunSpec request) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 3000);
            socket.setSoTimeout(120_000);
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));

            Protocol.send(out, request);
            if (in.readInt() != Protocol.MAGIC) throw new IOException("Protocole incompatible.");

            int status = in.readUnsignedByte();
            // L'ancien serveur QSR1 peut envoyer des pourcentages avant le résultat.
            while (status == Protocol.PROGRESS) {
                in.readUnsignedByte();
                status = in.readUnsignedByte();
            }
            if (status == Protocol.ERROR) throw new IOException(in.readUTF());
            if (status != Protocol.SUCCESS) throw new IOException("Réponse inconnue.");
            return Protocol.result(in, request.paths());
        } catch (ConnectException e) {
            throw new IOException("Lancez QuantServer sur le port " + port + ".", e);
        } catch (SocketTimeoutException e) {
            throw new IOException("Délai dépassé. Réduisez le nombre de scénarios ou de pas.", e);
        } catch (EOFException | SocketException e) {
            throw new IOException("Connexion interrompue.", e);
        }
    }

    /** Exemple en console : le futur client graphique appellera la même méthode run(). */
    public static void main(String[] args) {
        int port = args.length == 0 ? QuantServer.DEFAULT_PORT : Integer.parseInt(args[0]);
        QuantClient client = new QuantClient(port);
        RunSpec request = RunSpec.example();
        try {
            long start = System.nanoTime();
            RunResult result = client.run(request);
            long elapsed = System.nanoTime() - start;
            System.out.println(result.risk());
            System.out.printf("Moteur %.1f ms | Service %.1f ms | Aller-retour %.1f ms%n",
                    result.engineNanos() / 1e6, result.serviceNanos() / 1e6, elapsed / 1e6);
        } catch (IOException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }
}
