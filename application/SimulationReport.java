package application;

import java.util.Objects;
import model.MonteCarloResult;
import model.SimulationResult;

/** The CLI and future Swing view receive the same complete report. */
public record SimulationReport(MonteCarloResult simulation, SimulationResult risk) {
    public SimulationReport {
        Objects.requireNonNull(simulation);
        Objects.requireNonNull(risk);
        if (simulation.getScenarios().size() != risk.getNumberOfScenarios()) {
            throw new IllegalArgumentException("Simulation/risk counts differ");
        }
    }
}
