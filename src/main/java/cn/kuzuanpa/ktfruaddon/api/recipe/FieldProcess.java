/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.api.recipe;

import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import gregapi.recipes.Recipe;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/** Rates are simultaneous requirements, not the cumulative work units of research tasks. */
public enum FieldProcess {
    // Second line: dimensions, QU/t, TU/t, Normal, Biology, Quantum, Spacetime.
    OBSERVE    (30092, "Vacuum Interferometer", () -> recipeMaps.VacuumInterferometry,
            "19×15×23", 262144, 0, 0, 0, 262144, 1024),
    EXTRACT    (30094, "Zero-Point Extractor", () -> recipeMaps.ZeroPointExtraction,
            "21×21×23", ExtractionMode.GOLD.drive, 0, 0, 0, 262144, 512),
    GENERATE   (30096, "Zero-Point Matter Generator", () -> recipeMaps.ZeroPointGeneration,
            "15×15×27", 1048576, 0, 0, 0, 1048576, 0),
    WRITE      (30097, "Structure Writer", () -> recipeMaps.StructureWriting,
            "17×15×23", 1048576, 0, 0, 32768, 524288, 4096),
    COMPILE    (30098, "Rule Compiler", () -> recipeMaps.RuleCompilation,
            "23×19×25", 1048576, ExtractionMode.GOLD.packet, 1048576, 131072, 1048576, 8192),
    SYNTHESIZE (30125, "Infinite Matter Core", () -> recipeMaps.InfiniteMatterSynthesis,
            "27×27×29", 4194304, ExtractionMode.STRONG_MATTER.packet, 1048576, 524288, 2097152, 16384);

    public final int id, qu, tu;
    public final String title, dimensions;
    public final Map<ComputePower, Long> compute;
    // Layouts and rates can be inspected before Forge initializes GregTech recipe maps.
    private final Supplier<Recipe.RecipeMap> recipes;

    public Recipe.RecipeMap recipes() {return recipes.get();}

    FieldProcess(int id, String title, Supplier<Recipe.RecipeMap> recipes, String dimensions, int qu, int tu,
                 long normal, long biology, long quantum, long spacetime) {
        this.id = id;
        this.title = title;
        this.recipes = recipes;
        this.dimensions = dimensions;
        this.qu = qu;
        this.tu = tu;
        this.compute = requirements(normal, biology, quantum, spacetime);
    }

    public static final int HIGH_DRIVE = ExtractionMode.STRONG_MATTER.drive;
    public static final Map<ComputePower, Long> HIGH_CONTROL = requirements(0, 0, 1048576, 8192);

    private static Map<ComputePower, Long> requirements(long normal, long biology, long quantum, long spacetime) {
        Map<ComputePower, Long> rates = new EnumMap<>(ComputePower.class);
        if (normal > 0) rates.put(ComputePower.Normal, normal);
        if (biology > 0) rates.put(ComputePower.Biology, biology);
        if (quantum > 0) rates.put(ComputePower.Quantum, quantum);
        if (spacetime > 0) rates.put(ComputePower.Spacetime, spacetime);
        return Collections.unmodifiableMap(rates);
    }

    public static FieldProcess forId(int id) {
        for (FieldProcess process : values()) if (process.id == id) return process;
        throw new IllegalArgumentException("Unknown field controller: " + id);
    }
}
