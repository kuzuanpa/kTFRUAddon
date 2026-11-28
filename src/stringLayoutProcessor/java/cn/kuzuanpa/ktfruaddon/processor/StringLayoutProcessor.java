package cn.kuzuanpa.ktfruaddon.processor;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.UnaryTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import javax.tools.Diagnostic;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class StringLayoutProcessor extends AbstractProcessor {
    private static final String MANAGED_CONTROLLER = "cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.IManagedStructureController";
    private static final String ANNOTATION = "cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout";
    private static final int MAX_CELLS = 100_000;

    @Override public Set<String> getSupportedAnnotationTypes() {return Collections.singleton(ANNOTATION);}
    @Override public SourceVersion getSupportedSourceVersion() {return SourceVersion.latestSupported();}

    @Override public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        for (TypeElement annotation : annotations) {
            for (Element declaration : round.getElementsAnnotatedWith(annotation)) {
                try {
                    new Check(declaration, annotation).run();
                } catch (InvalidLayout ignored) {
                    // The diagnostic already points at the invalid source expression.
                }
            }
        }
        return true;
    }

    private final class Check {
        private final Trees trees = Trees.instance(processingEnv);
        private final TypeElement owner;
        private final TypeElement managedController;
        private final Tree source;
        private final CompilationUnitTree unit;
        private final boolean managed;
        private final Map<String, AnnotationValue> contract = new HashMap<>();
        private final Map<Character, Layer> layers = new LinkedHashMap<>();
        private final Map<Character, Kind> predicates = new LinkedHashMap<>();
        private int fixedLayers;
        private int[] offset = {0, 0, 0};
        private int[] manager;
        private Set<Character> opaqueParts;
        private String axis, sequence;
        private Tree sequenceSource;
        private boolean warnedAboutSkylight;
        private boolean warnedAboutLargeSkyCheck;

        Check(Element declaration, TypeElement annotation) {
            owner = (TypeElement) declaration.getEnclosingElement();
            TypeElement controller = processingEnv.getElementUtils().getTypeElement(MANAGED_CONTROLLER);
            managedController = controller != null && processingEnv.getTypeUtils().isSubtype(owner.asType(), controller.asType())
                    ? controller : null;
            source = trees.getTree(declaration);
            unit = trees.getPath(declaration).getCompilationUnit();
            for (AnnotationMirror mirror : declaration.getAnnotationMirrors()) {
                if (mirror.getAnnotationType().asElement().equals(annotation)) {
                    processingEnv.getElementUtils().getElementValuesWithDefaults(mirror)
                            .forEach((name, value) -> contract.put(name.getSimpleName().toString(), value));
                }
            }
            String mode = contract.get("mode").getValue().toString();
            managed = "MANAGED".equals(mode) || "AUTO".equals(mode) && managedController != null;
        }

        void run() {
            fixedLayers = (int) contract.get("fixedLayers").getValue();
            if (fixedLayers < -1) fail(source, "fixedLayers must be non-negative or -1 to omit the check");
            List<?> builder = managed ? (List<?>) contract.get("managerOffset").getValue() : Collections.emptyList();
            if (!builder.isEmpty()) {
                if (builder.size() != 3) fail(source, "managerOffset must contain x, y, z or be empty");
                manager = builder.stream().mapToInt(value -> (int) ((AnnotationValue) value).getValue()).toArray();
                if (Arrays.stream(manager).mapToLong(value -> Math.abs((long) value)).sum() != 1) {
                    fail(source, "managerOffset must be adjacent to the controller");
                }
            }
            opaqueParts = symbols("opaqueParts");
            List<?> facings = (List<?>) contract.get("facings").getValue();
            if (facings.isEmpty()) fail(source, "declare at least one supported facing");
            Set<SkyDirection> skyDirections = EnumSet.noneOf(SkyDirection.class);
            for (Object facing : facings) {
                String name = ((AnnotationValue) facing).getValue().toString();
                skyDirections.add("DOWN".equals(name) ? SkyDirection.POSITIVE_Z
                        : "UP".equals(name) ? SkyDirection.NEGATIVE_Z : SkyDirection.POSITIVE_Y);
            }

            List<MethodInvocationTree> calls = new ArrayList<>();
            NewClassTree constructor = chain(layoutExpression(), "LayerStructure", calls);
            arguments(constructor, constructor.getArguments(), 1);
            axis = simpleName(constructor.getArguments().get(0));
            if (!Arrays.asList("X", "Y", "Z").contains(axis)) fail(constructor, "use StructureContext.Axis.X, Y or Z");
            for (MethodInvocationTree call : calls) readLayoutCall(call);
            boolean expandable = validateLayout();
            if (!expandable) {
                validateGeometry(1, "fixed layout", skyDirections);
            } else {
                if (managed) validateGeometry(0, "zero repeats", skyDirections);
                validateGeometry(1, "default repeats", skyDirections);
                validateGeometry(-1, "maximum repeats", skyDirections);
            }
            if (managed) validateAfterCheck();
        }

        private ExpressionTree layoutExpression() {
            if (source instanceof VariableTree) {
                ExpressionTree initializer = ((VariableTree) source).getInitializer();
                if (initializer == null) fail(source, "initialize the field with an inline LayerStructure builder chain");
                return initializer;
            }
            MethodTree method = (MethodTree) source;
            List<? extends StatementTree> statements = method.getBody() == null
                    ? Collections.emptyList() : method.getBody().getStatements();
            if (statements.size() != 1 || !(statements.get(0) instanceof ReturnTree)) {
                fail(source, "return a single inline LayerStructure builder chain");
            }
            return ((ReturnTree) statements.get(0)).getExpression();
        }

        private void readLayoutCall(MethodInvocationTree call) {
            List<? extends ExpressionTree> args = call.getArguments();
            switch (simpleName(call.getMethodSelect())) {
                case "layerRule":
                    arguments(call, args, 1);
                    if (sequence != null) fail(call, "duplicate layerRule");
                    sequenceSource = args.get(0);
                    sequence = literal(sequenceSource, String.class);
                    break;
                case "fixedLayer":
                    if (args.isEmpty()) fail(call, "fixedLayer needs a symbol and rows");
                    defineLayer(call, args.get(0), new Layer(false, 1,
                            Collections.singletonList(readSlice(call, args.subList(1, args.size())))));
                    break;
                case "layer":
                    arguments(call, args, 2);
                    List<MethodInvocationTree> variations = new ArrayList<>();
                    NewClassTree constructor = chain(args.get(1), "ExpandableLayer", variations);
                    arguments(constructor, constructor.getArguments(), 1);
                    int maximum = integer(constructor.getArguments().get(0));
                    if (maximum < 1 || variations.isEmpty()) {
                        fail(constructor, "an expandable layer needs a maximum of at least one and at least one variation");
                    }
                    List<Slice> slices = new ArrayList<>();
                    for (MethodInvocationTree variation : variations) {
                        if (!"variation".equals(simpleName(variation.getMethodSelect()))) fail(variation, "use variation with inline rows");
                        slices.add(readVariation(variation));
                    }
                    defineLayer(call, args.get(0), new Layer(true, maximum, slices));
                    break;
                case "where":
                    arguments(call, args, 2);
                    char symbol = literal(args.get(0), Character.class);
                    if (symbol == ' ' || predicates.putIfAbsent(symbol, predicate(args.get(1))) != null) {
                        fail(call, "duplicate or reserved predicate symbol '" + symbol + "'");
                    }
                    break;
                case "setOffset":
                    arguments(call, args, 3);
                    offset = new int[]{integer(args.get(0)), integer(args.get(1)), integer(args.get(2))};
                    break;
                default:
                    fail(call, "this layout call is not supported by the layout checker");
            }
        }

        private void defineLayer(Tree source, Tree name, Layer layer) {
            char symbol = literal(name, Character.class);
            if (symbol == ' ' || layers.putIfAbsent(symbol, layer) != null) fail(source, "duplicate or blank layer '" + symbol + "'");
        }

        private Slice readSlice(Tree source, List<? extends ExpressionTree> rules) {
            if (rules.isEmpty()) fail(source, "a layer slice needs at least one row");
            List<String> rows = new ArrayList<>(rules.size());
            for (Tree rule : rules) rows.add(literal(rule, String.class));
            return new Slice(source, rules, rows);
        }

        private Slice readVariation(MethodInvocationTree variation) {
            List<? extends ExpressionTree> args = variation.getArguments();
            if (args.size() == 1 && unwrap(args.get(0)) instanceof MethodInvocationTree) {
                List<MethodInvocationTree> calls = new ArrayList<>();
                NewClassTree constructor = chain(args.get(0), "FixedLayer", calls);
                arguments(constructor, constructor.getArguments(), 0);
                if (calls.size() != 1 || !"blockRule".equals(simpleName(calls.get(0).getMethodSelect()))) {
                    fail(variation, "use a single inline FixedLayer.blockRule for the variation");
                }
                return readSlice(calls.get(0), calls.get(0).getArguments());
            }
            return readSlice(variation, args);
        }

        private Kind predicate(ExpressionTree expression) {
            ExpressionTree value = unwrap(expression);
            if (value instanceof MethodInvocationTree) {
                MethodInvocationTree call = (MethodInvocationTree) value;
                if ("allowShare".equals(simpleName(call.getMethodSelect())) && call.getArguments().isEmpty()
                        && call.getMethodSelect() instanceof MemberSelectTree) {
                    value = unwrap(((MemberSelectTree) call.getMethodSelect()).getExpression());
                }
            }
            if (value instanceof NewClassTree && ((NewClassTree) value).getClassBody() == null) {
                NewClassTree constructor = (NewClassTree) value;
                switch (simpleName(constructor.getIdentifier())) {
                    case "PartPredicate":
                        if (constructor.getArguments().isEmpty()) fail(expression, "PartPredicate needs at least one part option");
                        return Kind.PART;
                    case "ChangeablePartPredicate": return Kind.PART;
                    case "ControllerPredicate": return Kind.CONTROLLER;
                    case "AirPredicate": return Kind.AIR;
                    case "SkyPredicate": return Kind.SKY;
                    case "BlockPredicate":
                    case "OpaqueCubePredicate":
                        if (!managed) return Kind.BLOCK;
                        break;
                }
            }
            if (!managed && unwrap(expression).getKind() != Tree.Kind.NULL_LITERAL) return Kind.OTHER;
            fail(expression, managed ? "use an inline predicate supported by managed structures" : "a predicate cannot be null");
            throw new AssertionError();
        }

        private boolean validateLayout() {
            if (sequence == null || sequence.isEmpty()) fail(source, "missing or empty layerRule");
            Layer first = requireLayer(sequence.charAt(0));
            Slice reference = first.slices.get(0);
            int rows = reference.rows.size();
            int columns = reference.rows.stream().mapToInt(String::length).max().getAsInt();
            if (columns == 0) fail(reference.source, "the first layer needs at least one column");
            Set<Character> usedLayers = new HashSet<>();
            Set<Character> usedSymbols = new HashSet<>();
            Set<Character> fixedSymbols = new HashSet<>();
            int fixed = 0;
            for (char symbol : sequence.toCharArray()) {
                Layer layer = requireLayer(symbol);
                if (!layer.expandable) fixed++;
                if (!usedLayers.add(symbol)) continue;
                checkSlices(layer, rows, columns);
                for (Pattern pattern : layer.patterns) {
                    Kind kind = predicates.get(pattern.symbol);
                    if (kind == null) fail(pattern.source, "missing where for '" + pattern.symbol + "'");
                    if (kind != Kind.CONTROLLER) layer.effectiveCells++;
                    usedSymbols.add(pattern.symbol);
                    if (!layer.expandable) fixedSymbols.add(pattern.symbol);
                }
            }
            if (fixedLayers >= 0 && fixed != fixedLayers) {
                fail(sequenceSource, "expected " + fixedLayers + " fixed layers, found " + fixed);
            }
            for (char symbol : layers.keySet()) {
                if (!usedLayers.contains(symbol)) fail(sequenceSource, "layer '" + symbol + "' is not used by layerRule");
            }
            for (char symbol : predicates.keySet()) {
                if (!usedSymbols.contains(symbol)) fail(source, "where for '" + symbol + "' is not used by any row");
            }
            for (char symbol : symbols("requiredConditions")) {
                Kind kind = predicates.get(symbol);
                if (managed && ((kind != Kind.AIR && kind != Kind.SKY) || !fixedSymbols.contains(symbol))) {
                    fail(source, "required environment symbol '" + symbol + "' needs an AirPredicate or SkyPredicate in a fixed layer");
                }
                if (!managed && !usedSymbols.contains(symbol)) fail(source, "required predicate symbol '" + symbol + "' is missing");
            }
            for (char symbol : opaqueParts) {
                Kind kind = predicates.get(symbol);
                if (kind != Kind.PART && (managed || kind != Kind.BLOCK && kind != Kind.OTHER)) {
                    fail(source, "opaqueParts must name a block or part symbol: '" + symbol + "'");
                }
            }
            if (managed && fixedSymbols.stream().noneMatch(symbol -> predicates.get(symbol) == Kind.PART)) {
                fail(sequenceSource, "layout has no installable parts at zero repeats");
            }
            return fixed < sequence.length();
        }

        private Layer requireLayer(char symbol) {
            Layer layer = layers.get(symbol);
            if (layer == null) fail(sequenceSource, "layerRule refers to missing layer '" + symbol + "'");
            return layer;
        }

        private void checkSlices(Layer layer, int rows, int columns) {
            for (int i = 0; i < layer.thickness; i++) {
                Slice slice = layer.slices.get(i);
                if (slice.rows.size() != rows) fail(slice.source, "expected " + rows + " rows, found " + slice.rows.size());
                for (int row = 0; row < rows; row++) {
                    String line = slice.rows.get(row);
                    Tree rowSource = slice.rowSources.get(row);
                    if (line.length() != columns) {
                        fail(rowSource, "row " + (row + 1) + " needs " + columns + " columns, found " + line.length());
                    }
                    for (int col = 0; col < columns; col++) {
                        char symbol = line.charAt(col);
                        if (symbol != ' ') layer.patterns.add(new Pattern(i, row, col, symbol, rowSource));
                    }
                }
            }
            if (layer.expandable && layer.patterns.isEmpty()) {
                fail(layer.slices.get(0).source, "an expandable layer cannot contain only blank cells");
            }
        }

        private void validateGeometry(int repeats, String profile, Set<SkyDirection> skyDirections) {
            long totalCells = 0;
            for (char layerSymbol : sequence.toCharArray()) {
                Layer layer = layers.get(layerSymbol);
                totalCells += (long) layer.effectiveCells * repetitions(layer, repeats);
                if (totalCells > MAX_CELLS) break;
            }
            if (managed && totalCells > MAX_CELLS) {
                fail(sequenceSource, "layout exceeds " + MAX_CELLS + " effective cells at " + profile);
            }
            boolean hasSky = predicates.containsValue(Kind.SKY);
            boolean checkSky = hasSky && totalCells <= MAX_CELLS;
            if (hasSky && !checkSky && !warnedAboutLargeSkyCheck) {
                warn(sequenceSource, "skylight geometry skipped above " + MAX_CELLS + " effective cells at " + profile);
                warnedAboutLargeSkyCheck = true;
            }
            List<Cell> cells = new ArrayList<>();
            int minY = manager == null ? 0 : Math.min(0, manager[1]);
            int maxY = manager == null ? 0 : Math.max(0, manager[1]);
            int minZ = manager == null ? 0 : Math.min(0, manager[2]);
            int maxZ = manager == null ? 0 : Math.max(0, manager[2]);
            long startSlice = 0;
            for (char layerSymbol : sequence.toCharArray()) {
                Layer layer = layers.get(layerSymbol);
                int count = repetitions(layer, repeats);
                if (count == 0) continue;
                for (Pattern pattern : layer.patterns) {
                    long firstSlice = startSlice + pattern.slice;
                    Cell first = position(pattern, firstSlice);
                    Cell last = count == 1 ? first : position(pattern, firstSlice + (long) layer.thickness * (count - 1));
                    Kind kind = predicates.get(pattern.symbol);
                    if (kind == Kind.CONTROLLER) {
                        if (count != 1 || !first.at(0, 0, 0)) {
                            fail(pattern.source, "ControllerPredicate must be at the controller anchor at " + profile);
                        }
                        continue;
                    }
                    if ((managed || kind == Kind.AIR) && first.reaches(last, layer.thickness, 0, 0, 0)) {
                        fail(pattern.source, "cell overlaps the controller at " + profile);
                    }
                    if (manager != null && first.reaches(last, layer.thickness, manager[0], manager[1], manager[2])) {
                        fail(pattern.source, "cell overlaps the structure manager at " + profile);
                    }
                    minY = Math.min(minY, first.y);
                    maxY = Math.max(maxY, last.y);
                    minZ = Math.min(minZ, first.z);
                    maxZ = Math.max(maxZ, last.z);
                    if (checkSky && (kind == Kind.SKY || couldBlockSky(kind, pattern.symbol))) {
                        cells.add(first);
                        for (int i = 1; i < count; i++) cells.add(position(pattern, firstSlice + (long) layer.thickness * i));
                    }
                }
                startSlice += (long) layer.thickness * count;
            }
            for (SkyDirection direction : skyDirections) {
                if (Math.abs(direction.height(maxY, maxZ) - direction.height(minY, minZ)) >= 256) {
                    fail(sequenceSource, "layout cannot fit within world height at " + profile + " facing " + direction);
                }
                if (checkSky) validateSky(cells, direction, profile);
            }
        }

        private int repetitions(Layer layer, int repeats) {
            return layer.expandable ? (repeats < 0 ? layer.maximum : repeats) : 1;
        }

        private boolean couldBlockSky(Kind kind, char symbol) {
            return kind == Kind.PART || kind == Kind.BLOCK || opaqueParts.contains(symbol);
        }

        private void validateSky(List<Cell> cells, SkyDirection direction, String profile) {
            Map<Long, Cell> roofs = new HashMap<>();
            Map<Long, Cell> opaqueRoofs = new HashMap<>();
            for (Cell cell : cells) {
                if (!couldBlockSky(predicates.get(cell.pattern.symbol), cell.pattern.symbol)) continue;
                long column = direction.column(cell);
                keepHighest(roofs, column, cell, direction);
                if (opaqueParts.contains(cell.pattern.symbol)) keepHighest(opaqueRoofs, column, cell, direction);
            }
            for (Cell cell : cells) {
                if (predicates.get(cell.pattern.symbol) != Kind.SKY) continue;
                long column = direction.column(cell);
                long height = direction.height(cell.y, cell.z);
                Cell opaque = opaqueRoofs.get(column);
                if (opaque != null && direction.height(opaque.y, opaque.z) > height) {
                    fail(cell.pattern.source, "sky cell " + cell + " is blocked by opaque '" + opaque.pattern.symbol
                            + "' at " + opaque + " at " + profile + " facing " + direction);
                }
                Cell roof = roofs.get(column);
                if (!warnedAboutSkylight && roof != null && direction.height(roof.y, roof.z) > height) {
                    warn(cell.pattern.source, "sky cell " + cell + " may be blocked by '"
                            + roof.pattern.symbol + "' at " + roof + " at " + profile + " facing " + direction);
                    warnedAboutSkylight = true;
                }
            }
        }

        private Cell position(Pattern pattern, long slice) {
            long x = offset[0] + ("X".equals(axis) ? slice : "Y".equals(axis) ? pattern.row : pattern.col);
            long y = offset[1] + ("Y".equals(axis) ? slice : pattern.row);
            long z = offset[2] + ("Z".equals(axis) ? slice : pattern.col);
            if (Math.abs(x) >= 60_000_000 || Math.abs(y) >= 60_000_000 || Math.abs(z) >= 60_000_000) {
                fail(pattern.source, "cell lies outside the possible world coordinate range");
            }
            return new Cell((int) x, (int) y, (int) z, pattern);
        }

        private void validateAfterCheck() {
            if (managedController == null) return;
            ExecutableElement contract = ElementFilter.methodsIn(managedController.getEnclosedElements()).stream()
                    .filter(member -> member.getSimpleName().contentEquals("afterManagedStructureCheck")).findFirst().orElse(null);
            if (contract == null) return;
            for (ExecutableElement sibling : ElementFilter.methodsIn(owner.getEnclosedElements())) {
                if (!processingEnv.getElementUtils().overrides(sibling, contract, owner)) continue;
                Tree candidate = trees.getTree(sibling);
                if (!(candidate instanceof MethodTree)) continue;
                MethodTree hook = (MethodTree) candidate;
                if (hook.getBody() == null) continue;
                List<ReturnTree> returns = new ArrayList<>();
                new TreeScanner<Void, Void>() {
                    @Override public Void visitReturn(ReturnTree statement, Void unused) {
                        returns.add(statement);
                        return null;
                    }
                    @Override public Void visitClass(ClassTree nested, Void unused) {return null;}
                    @Override public Void visitLambdaExpression(LambdaExpressionTree nested, Void unused) {return null;}
                }.scan(hook.getBody(), null);
                if (!returns.isEmpty() && returns.stream().allMatch(value -> Boolean.FALSE.equals(literalValue(value.getExpression())))) {
                    fail(returns.get(0), "afterManagedStructureCheck always returns false");
                }
            }
        }

        private Set<Character> symbols(String name) {
            Set<Character> result = new HashSet<>();
            for (Object value : (List<?>) contract.get(name).getValue()) {
                result.add((Character) ((AnnotationValue) value).getValue());
            }
            return result;
        }

        private NewClassTree chain(ExpressionTree expression, String type, List<MethodInvocationTree> calls) {
            ExpressionTree current = unwrap(expression);
            while (current instanceof MethodInvocationTree) {
                MethodInvocationTree call = (MethodInvocationTree) current;
                if (!(call.getMethodSelect() instanceof MemberSelectTree)) fail(call, "expected an inline " + type + " chain");
                calls.add(call);
                current = unwrap(((MemberSelectTree) call.getMethodSelect()).getExpression());
            }
            if (!(current instanceof NewClassTree) || !type.equals(simpleName(((NewClassTree) current).getIdentifier()))
                    || ((NewClassTree) current).getClassBody() != null) fail(expression, "expected new " + type + " in the builder chain");
            Collections.reverse(calls);
            return (NewClassTree) current;
        }

        private void arguments(Tree source, List<?> args, int expected) {
            if (args.size() != expected) fail(source, "expected " + expected + " arguments");
        }

        private int integer(ExpressionTree expression) {
            ExpressionTree literal = unwrap(expression);
            Object value = literalValue(literal);
            if (value instanceof Integer) return (int) value;
            if (literal.getKind() == Tree.Kind.UNARY_MINUS) {
                return -literal(((UnaryTree) literal).getExpression(), Integer.class);
            }
            return literal(expression, Integer.class);
        }

        private <T> T literal(Tree source, Class<T> type) {
            Object value = literalValue(source);
            if (!type.isInstance(value)) fail(source, "expected an inline " + type.getSimpleName() + " literal");
            return type.cast(value);
        }

        private void fail(Tree source, String message) {
            trees.printMessage(Diagnostic.Kind.ERROR, prefix() + message, source == null ? this.source : source, unit);
            throw new InvalidLayout();
        }

        private void warn(Tree source, String message) {
            trees.printMessage(Diagnostic.Kind.WARNING, prefix() + message, source, unit);
        }

        private String prefix() {return managed ? "Managed layout: " : "String layout: ";}
    }

    private static String simpleName(Tree tree) {
        String name = tree.toString();
        return name.substring(name.lastIndexOf('.') + 1);
    }

    private static ExpressionTree unwrap(ExpressionTree tree) {
        while (tree instanceof ParenthesizedTree) tree = ((ParenthesizedTree) tree).getExpression();
        return tree;
    }

    private static Object literalValue(Tree tree) {
        if (tree instanceof ExpressionTree) tree = unwrap((ExpressionTree) tree);
        return tree instanceof LiteralTree ? ((LiteralTree) tree).getValue() : null;
    }

    private static void keepHighest(Map<Long, Cell> roofs, long column, Cell cell, SkyDirection direction) {
        Cell old = roofs.get(column);
        if (old == null || direction.height(cell.y, cell.z) > direction.height(old.y, old.z)) roofs.put(column, cell);
    }

    private enum Kind {PART, AIR, SKY, CONTROLLER, BLOCK, OTHER}

    // Local directions that map to world +Y under StructureContext.convertCoord.
    private enum SkyDirection {
        POSITIVE_Y, POSITIVE_Z, NEGATIVE_Z;

        long height(int y, int z) {return this == POSITIVE_Y ? y : this == POSITIVE_Z ? z : -(long) z;}

        long column(Cell cell) {
            return ((long) cell.x << 32) | ((this == POSITIVE_Y ? cell.z : cell.y) & 0xffffffffL);
        }
    }

    private static final class Layer {
        final boolean expandable;
        final int maximum, thickness;
        final List<Slice> slices;
        final List<Pattern> patterns = new ArrayList<>();
        int effectiveCells;

        Layer(boolean expandable, int maximum, List<Slice> slices) {
            this.expandable = expandable;
            this.maximum = maximum;
            this.slices = slices;
            thickness = slices.size();
        }
    }

    private static final class Slice {
        final Tree source;
        final List<? extends ExpressionTree> rowSources;
        final List<String> rows;

        Slice(Tree source, List<? extends ExpressionTree> rowSources, List<String> rows) {
            this.source = source;
            this.rowSources = rowSources;
            this.rows = rows;
        }
    }

    private static final class Pattern {
        final int slice, row, col;
        final char symbol;
        final Tree source;
        Pattern(int slice, int row, int col, char symbol, Tree source) {
            this.slice = slice;
            this.row = row;
            this.col = col;
            this.symbol = symbol;
            this.source = source;
        }
    }

    private static final class Cell {
        final int x, y, z;
        final Pattern pattern;

        Cell(int x, int y, int z, Pattern pattern) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.pattern = pattern;
        }

        boolean at(int x, int y, int z) {return this.x == x && this.y == y && this.z == z;}

        boolean reaches(Cell last, int step, int x, int y, int z) {
            return contains(this.x, last.x, step, x) && contains(this.y, last.y, step, y) && contains(this.z, last.z, step, z);
        }

        private static boolean contains(int first, int last, int step, int point) {
            return first <= point && point <= last && (point - first) % step == 0;
        }

        @Override public String toString() {return "(" + x + ", " + y + ", " + z + ")";}
    }

    private static final class InvalidLayout extends RuntimeException {}
}
