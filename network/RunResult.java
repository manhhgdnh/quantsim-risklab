package network;

import model.SimulationResult;

/** Only P&L, summary measures and timings travel back to the client. */
public record RunResult(SimulationResult risk, long engineNanos, long serviceNanos) {}
