package cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.net.URI;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class StringLayoutProcessorRegression {
    private static final String IMPORTS = String.join("\n",
            "import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.*;",
            "import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext.Axis;",
            "import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;",
            "import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.layerType.ExpandableLayer;",
            "import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.*;",
            "import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;",
            "import cn.kuzuanpa.ktfruaddon.tile.multiblock.example.ExampleManagedStructure;",
            "import java.util.Map;",
            "import static cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout.Mode.MANAGED;",
            "import static cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext.Axis.Y;");
    private static final String ANNOTATED_FACTORY = "@CheckStringLayout(mode = MANAGED) static IStringBaseStructure layout(TileDesc part) {";
    private static final String FIXED_LAYOUT = "return new LayerStructure(Y).layerRule(\"S\").fixedLayer('S', \" P\")";

    public static void main(String[] args) throws IOException {
        Path output = Files.createTempDirectory("string-layout-regression");
        List<String> options = Arrays.asList("-classpath", System.getProperty("java.class.path"),
                "-processorpath", args[0], "-d", output.toString());
        try {
            check(options, "missing where for 'P'", "class Fixture {", ANNOTATED_FACTORY, FIXED_LAYOUT + ";", "}}");
            String namedExpansion = "return new LayerStructure(Y).layerRule(\"SE\").fixedLayer('S', \" P\")"
                    + ".layer('E', expansion).where(PART, new PartPredicate(part));";
            String constants = "static class Limits {static final int REPEATS = 2;} static final char PART = 'P';";
            check(options, null, "class Fixture {", constants,
                    "private static final ExpandableLayer expansion = new ExpandableLayer(Limits.REPEATS).variation(\" P\");",
                    ANNOTATED_FACTORY, namedExpansion, "}}");
            check(options, "missing where for 'Q'", "class Fixture {", constants,
                    "private static final ExpandableLayer expansion = new ExpandableLayer(Limits.REPEATS).variation(\" Q\");",
                    ANNOTATED_FACTORY, namedExpansion, "}}");
            check(options, "cell overlaps the structure manager for some repeat settings",
                    "class Fixture {", ANNOTATED_FACTORY,
                    "return new LayerStructure(Axis.Z).layerRule(\"ABS\")",
                    ".layer('A', new ExpandableLayer(3).variation(\" P\").variation(\" P\"))",
                    ".layer('B', new ExpandableLayer(3).variation(\" P\").variation(\" P\"))",
                    ".fixedLayer('S', \"P \").where('P', new PartPredicate(part)).setOffset(0, 0, -3);", "}}");
            check(options, null, "class Fixture {",
                    "@CheckStringLayout(mode = MANAGED, managerOffset = {-1, 0, 0})",
                    "static IStringBaseStructure layout(TileDesc part) {",
                    "return new LayerStructure(Axis.Z).layerRule(\"AAS\")",
                    ".layer('A', new ExpandableLayer(2).variation(\" P\"))",
                    ".fixedLayer('S', \"P \").where('P', new PartPredicate(part)).setOffset(0, 0, -3);", "}}");
            check(options, "use an inline predicate supported by managed structures", "class Fixture {",
                    "static class PartPredicate extends BlockPredicate {",
                    "PartPredicate(TileDesc part) {super(net.minecraft.init.Blocks.stone);}}",
                    ANNOTATED_FACTORY, FIXED_LAYOUT + ".where('P', new PartPredicate(part));", "}}");
            check(options, null, "class Fixture {",
                    "static class CustomPart extends PartPredicate {CustomPart(TileDesc part) {super(part);}}",
                    ANNOTATED_FACTORY, FIXED_LAYOUT + ".where('P', new CustomPart(part).allowShare());", "}}");
            check(options, "PartPredicate needs at least one part option", "class Fixture {", ANNOTATED_FACTORY,
                    FIXED_LAYOUT + ".where('P', new PartPredicate(new TileDesc[0]));", "}}");
            check(options, "no null options", "class Fixture {", ANNOTATED_FACTORY,
                    FIXED_LAYOUT + ".where('P', new PartPredicate(new TileDesc[] {part, null}).allowShare());", "}}");
            check(options, "must implement IChangeablePartSupplier", "class Fixture extends ExampleManagedStructure {",
                    "@Override @CheckStringLayout public IStringBaseStructure managedLayout() {",
                    FIXED_LAYOUT + ".where('P', new ChangeablePartPredicate());", "}}");
            check(options, null, "class Fixture extends ExampleManagedStructure",
                    "implements ChangeablePartPredicate.IChangeablePartSupplier {",
                    "public TileDesc[] getChangeablePartDesc(char symbol) {",
                    "return new TileDesc[] {new TileDesc(cn.kuzuanpa.ktfruaddon.ktfruaddon.kTileRegistry0, WALL)};}",
                    "@Override @CheckStringLayout public IStringBaseStructure managedLayout() {",
                    FIXED_LAYOUT + ".where('P', new ChangeablePartPredicate());", "}}");
            check(options, "use a StructureContext.Axis enum constant directly", "class Fixture {",
                    "static final Axis Y = Axis.X;", ANNOTATED_FACTORY,
                    FIXED_LAYOUT + ".where('P', new PartPredicate(part));", "}}");
            String inheritedHook = "abstract class Parent extends ExampleManagedStructure {"
                    + "public boolean afterManagedStructureCheck(Map<Character, Integer> repeats) {return false;}}";
            check(options, "afterManagedStructureCheck always returns false", inheritedHook,
                    "class Fixture extends Parent {", ANNOTATED_FACTORY,
                    FIXED_LAYOUT + ".where('P', new PartPredicate(part));", "}}");
            check(options, null, inheritedHook, "class Fixture extends Parent {",
                    "public boolean afterManagedStructureCheck(Map<Character, Integer> repeats) {return true;}",
                    ANNOTATED_FACTORY, FIXED_LAYOUT + ".where('P', new PartPredicate(part));", "}}");
        } finally {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(output)) {
                for (Path file : files) Files.delete(file);
            }
            Files.delete(output);
        }
        System.out.println("String layout processor regressions passed");
    }

    private static void check(List<String> options, String expectedError, String... sourceLines) throws IOException {
        String source = IMPORTS + "\n" + String.join("\n", sourceLines);
        JavaFileObject fixture = new SimpleJavaFileObject(URI.create("string:///Fixture.java"), JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) {return source;}
        };
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        try (StandardJavaFileManager files = compiler.getStandardFileManager(diagnostics, Locale.ROOT, null)) {
            boolean compiled = compiler.getTask(null, files, diagnostics, options, null,
                    Collections.singletonList(fixture)).call();
            if (expectedError == null && compiled) return;
            if (expectedError != null && !compiled && diagnostics.getDiagnostics().stream().anyMatch(diagnostic ->
                    diagnostic.getKind() == Diagnostic.Kind.ERROR && diagnostic.getMessage(Locale.ROOT).contains(expectedError))) {
                return;
            }
        }
        throw new AssertionError("Expected " + (expectedError == null ? "successful compilation" : expectedError)
                + "\n" + String.join("\n", sourceLines) + "\n" + diagnostics.getDiagnostics());
    }
}
