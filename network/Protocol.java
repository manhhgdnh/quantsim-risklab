package network;

import application.SimulationRequest.Scheme;
import model.SimulationResult;

import java.io.*;
import java.util.ArrayList;
import java.util.Map;

/** QSR1: one request per connection. Fixed-size primitives, bounded arrays, no Java deserialization. */
final class Protocol {
    static final int MAGIC = 0x51535231; // QSR1
    static final int PROGRESS = 1, SUCCESS = 2, ERROR = 3;

    private Protocol() {}

    static void send(DataOutputStream out, RunSpec s) throws IOException {
        out.writeInt(MAGIC);
        out.writeByte(s.assets().size());
        out.writeDouble(s.horizon());
        out.writeInt(s.steps());
        out.writeInt(s.paths());
        out.writeLong(s.seed());
        out.writeInt(s.threads());
        out.writeByte(s.scheme() == Scheme.EXACT ? 0 : 1);
        for (var a : s.assets()) {
            out.writeByte(a.symbol().length());
            out.writeBytes(a.symbol());
            out.writeDouble(a.price());
            out.writeDouble(a.quantity());
            out.writeDouble(a.drift());
            out.writeDouble(a.volatility());
        }
        for (double[] row : s.correlation()) for (double x : row) out.writeDouble(x);
        out.flush();
    }

    static RunSpec read(DataInputStream in) throws IOException {
        if (in.readInt() != MAGIC) throw new IOException("Protocole incompatible.");
        int n = in.readUnsignedByte();
        if (n < 1 || n > RunSpec.MAX_ASSETS) throw new IOException("Nombre d'actifs invalide.");
        double horizon = in.readDouble();
        int steps = in.readInt(), paths = in.readInt();
        long seed = in.readLong();
        int threads = in.readInt();
        Scheme scheme = switch (in.readUnsignedByte()) {
            case 0 -> Scheme.EXACT;
            case 1 -> Scheme.EULER_MARUYAMA;
            default -> throw new IOException("Schéma inconnu.");
        };
        var assets = new ArrayList<RunSpec.Asset>();
        for (int i = 0; i < n; i++) {
            int length = in.readUnsignedByte();
            if (length < 1 || length > 24) throw new IOException("Longueur de symbole invalide.");
            byte[] name = new byte[length];
            in.readFully(name);
            assets.add(new RunSpec.Asset(new String(name, java.nio.charset.StandardCharsets.US_ASCII),
                    in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble()));
        }
        double[][] r = new double[n][n];
        for (double[] row : r) for (int j = 0; j < n; j++) row[j] = in.readDouble();
        return new RunSpec(assets, r, horizon, steps, paths, seed, threads, scheme);
    }

    static void error(DataOutputStream out, String message) throws IOException {
        out.writeByte(ERROR);
        out.writeUTF(message.substring(0, Math.min(message.length(), 512)));
        out.flush();
    }

    static void result(DataOutputStream out, RunResult result) throws IOException {
        var risk = result.risk();
        out.writeByte(SUCCESS);
        out.writeLong(result.engineNanos());
        out.writeLong(result.serviceNanos());
        out.writeDouble(risk.getInitialPortfolioValue());
        for (double level : new double[]{.95, .99}) {
            out.writeDouble(risk.getValueAtRisk(level));
            out.writeDouble(risk.getExpectedShortfall(level));
        }
        double[] pnl = risk.getPnlDistribution();
        out.writeInt(pnl.length);
        for (double x : pnl) out.writeDouble(x);
        out.flush();
    }

    static RunResult result(DataInputStream in, int expectedPaths) throws IOException {
        long engine = in.readLong(), service = in.readLong();
        if (engine < 0 || service < engine) throw new IOException("Durée invalide.");
        double initial = in.readDouble();
        double v95 = in.readDouble(), e95 = in.readDouble(), v99 = in.readDouble(), e99 = in.readDouble();
        int n = in.readInt();
        if (n != expectedPaths || n < 1 || n > RunSpec.MAX_PATHS)
            throw new IOException("Nombre de scénarios incohérent.");
        double[] pnl = new double[n];
        for (int i = 0; i < n; i++) pnl[i] = in.readDouble();
        try {
            return new RunResult(new SimulationResult(initial, pnl,
                    Map.of(.95, v95, .99, v99), Map.of(.95, e95, .99, e99)), engine, service);
        } catch (IllegalArgumentException ex) {
            throw new IOException("Résultat numérique invalide.", ex);
        }
    }
}
