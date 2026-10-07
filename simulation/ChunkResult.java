package simulation;

import java.util.List;
import model.SamplePath;
import model.SimulationScenario;

/** Internal ownership transfer: a finished worker no longer modifies these objects. */
record ChunkResult(int id, List<SimulationScenario> scenarios,
                   List<SamplePath> paths, SimulationStatistics statistics) {}
