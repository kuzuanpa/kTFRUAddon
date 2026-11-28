package cn.kuzuanpa.ktfruaddon.processor;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewArrayTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.TypeCastTree;
import com.sun.source.tree.UnaryTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TaskEvent;
import com.sun.source.util.TaskListener;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.tools.Diagnostic;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class StringLayoutProcessor extends AbstractProcessor {
    private static final String STRUCTURE_PACKAGE = "cn.kuzuanpa.ktfruaddon.api.tile.structure.";
    private static final String MANAGED_CONTROLLER = STRUCTURE_PACKAGE + "managed.IManagedStructureController";
    private static final String STRING_BASED = STRUCTURE_PACKAGE + "stringBased.";
    private static final String ANNOTATION = STRING_BASED + "CheckStringLayout";
    private static final String STRUCTURE_AXIS = STRING_BASED + "StructureContext.Axis";
    private static final String LAYER_PACKAGE = STRING_BASED + "mode.layer.";
    private static final String LAYER_STRUCTURE = LAYER_PACKAGE + "LayerStructure";
    private static final String EXPANDABLE_LAYER = LAYER_PACKAGE + "layerType.ExpandableLayer";
    private static final String FIXED_LAYER = LAYER_PACKAGE + "layerType.FixedLayer";
    private static final String PREDICATE_PACKAGE = STRING_BASED + "predicate.";
    private static final String PART = PREDICATE_PACKAGE + "PartPredicate";
    private static final String CHANGEABLE_PART = PREDICATE_PACKAGE + "ChangeablePartPredicate";
    private static final int MAX_CELLS = 100_000;

    private final Map<String, List<Check>> pending = new HashMap<>();
    private Trees trees;

    @Override public Set<String> getSupportedAnnotationTypes() {return Collections.singleton(ANNOTATION);}
    @Override public SourceVersion getSupportedSourceVersion() {return SourceVersion.latestSupported();}

    @Override public synchronized void init(ProcessingEnvironment environment) {
        super.init(environment);
        trees = Trees.instance(environment);
        // Method bodies and initializers have resolved types after javac's analysis phase.
        JavacTask.instance(environment).addTaskListener(new TaskListener() {
            @Override public void started(TaskEvent event) {}

            @Override public void finished(TaskEvent event) {
                if (event.getKind() != TaskEvent.Kind.ANALYZE) return;
                List<Check> checks = pending.remove(event.getTypeElement().getQualifiedName().toString());
                if (checks == null) return;
                for (Check check : checks) {
                    try {
                        check.run();
                    } catch (InvalidLayout ignored) {
                        // The diagnostic already points at the invalid source expression.
                    }
                }
            }
        });
    }

    @Override public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        for (TypeElement annotation : annotations) {
            for (Element declaration : round.getElementsAnnotatedWith(annotation)) {
                TypeElement topLevel = (TypeElement) declaration.getEnclosingElement();
                while (topLevel.getEnclosingElement() instanceof TypeElement) {
                    topLevel = (TypeElement) topLevel.getEnclosingElement();
                }
                // javac 8 re-enters the source after the processing rounds with new TypeElements.
                pending.computeIfAbsent(topLevel.getQualifiedName().toString(), type -> new ArrayList<>())
                        .add(new Check(declaration, annotation));
            }
        }
        return true;
    }

    private final class Check {
        private final TreePath ownerPath;
        private final Tree source;
        private final CompilationUnitTree unit;
        private final boolean managed;
        private final boolean missingPartSupplier;
        private final TreePath failingAfterCheck;
        private final Map<String, AnnotationValue> contract = new HashMap<>();
        private final Map<Character, Layer> layers = new LinkedHashMap<>();
        private final Map<Character, Kind> predicates = new LinkedHashMap<>();
        private int fixedLayers;
        private int[] offset = {0, 0, 0};
        private int[] manager;
        private Set<Character> opaqueParts;
        private Axis axis;
        private String sequence;
        private Tree sequenceSource;
        private boolean warnedAboutSkylight;
        private boolean warnedAboutLargeSkyCheck;

        Check(Element declaration, TypeElement annotation) {
            TypeElement owner = (TypeElement) declaration.getEnclosingElement();
            TypeElement controller = processingEnv.getElementUtils().getTypeElement(MANAGED_CONTROLLER);
            boolean managedOwner = controller != null && processingEnv.getTypeUtils().isSubtype(owner.asType(), controller.asType());
            TreePath declarationPath = trees.getPath(declaration);
            ownerPath = declarationPath.getParentPath();
            source = declarationPath.getLeaf();
            unit = declarationPath.getCompilationUnit();
            for (AnnotationMirror mirror : declaration.getAnnotationMirrors()) {
                if (mirror.getAnnotationType().asElement().equals(annotation)) {
                    processingEnv.getElementUtils().getElementValuesWithDefaults(mirror)
                            .forEach((name, value) -> contract.put(name.getSimpleName().toString(), value));
                }
            }
            String mode = contract.get("mode").getValue().toString();
            managed = "MANAGED".equals(mode) || "AUTO".equals(mode) && managedOwner;
            missingPartSupplier = managed && managedOwner && !owner.getModifiers().contains(Modifier.ABSTRACT)
                    && !isSubtype(owner.asType(), CHANGEABLE_PART + ".IChangeablePartSupplier");
            failingAfterCheck = managed && managedOwner ? findFailingAfterCheck(owner, controller) : null;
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
            NewClassTree constructor = chain(layoutExpression(), LAYER_STRUCTURE, calls);
            arguments(constructor, constructor.getArguments(), 1);
            ExpressionTree axisArgument = unwrap(constructor.getArguments().get(0));
            Element axisConstant = elementOf(axisArgument);
            if (axisConstant == null || axisConstant.getKind() != ElementKind.ENUM_CONSTANT
                    || !sameType(axisConstant.asType(), STRUCTURE_AXIS)) {
                fail(axisArgument, "use a StructureContext.Axis enum constant directly");
            }
            axis = Axis.valueOf(axisConstant.getSimpleName().toString());
            for (MethodInvocationTree call : calls) readLayoutCall(call);
            boolean expandable = validateLayout();
            if (!expandable) {
                validateGeometry(1, "fixed layout", skyDirections);
            } else {
                if (managed) validateGeometry(0, "zero repeats", skyDirections);
                validateGeometry(1, "default repeats", skyDirections);
                validateGeometry(-1, "maximum repeats", skyDirections);
                if (managed) validateManagedExpansion(skyDirections);
            }
            if (failingAfterCheck != null) {
                trees.printMessage(Diagnostic.Kind.ERROR, prefix() + "afterManagedStructureCheck always returns false",
                        failingAfterCheck.getLeaf(), failingAfterCheck.getCompilationUnit());
            }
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
            switch (methodName(call)) {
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
                    NewClassTree constructor = chain(expandableInitializer(args.get(1)), EXPANDABLE_LAYER, variations);
                    arguments(constructor, constructor.getArguments(), 1);
                    int maximum = integer(constructor.getArguments().get(0));
                    if (maximum < 1 || variations.isEmpty()) {
                        fail(constructor, "an expandable layer needs a maximum of at least one and at least one variation");
                    }
                    List<Slice> slices = new ArrayList<>();
                    for (MethodInvocationTree variation : variations) {
                        if (!"variation".equals(methodName(variation))) fail(variation, "use variation with inline rows");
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

        private ExpressionTree expandableInitializer(ExpressionTree expression) {
            ExpressionTree value = unwrap(expression);
            if (!(value instanceof IdentifierTree)) return expression;
            Element field = elementOf(value);
            if (field == null || field.getKind() != ElementKind.FIELD
                    || !field.getModifiers().contains(Modifier.PRIVATE) || !field.getModifiers().contains(Modifier.FINAL)) {
                return expression;
            }
            TreePath fieldPath = trees.getPath(field);
            if (fieldPath == null || fieldPath.getParentPath().getLeaf() != ownerPath.getLeaf()) return expression;
            ExpressionTree initializer = ((VariableTree) fieldPath.getLeaf()).getInitializer();
            return initializer == null ? expression : initializer;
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
                NewClassTree constructor = chain(args.get(0), FIXED_LAYER, calls);
                arguments(constructor, constructor.getArguments(), 0);
                if (calls.size() != 1 || !"blockRule".equals(methodName(calls.get(0)))) {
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
                Element method = elementOf(call.getMethodSelect());
                if (method != null && method.getSimpleName().contentEquals("allowShare")
                        && (sameType(method.getEnclosingElement().asType(), PART)
                        || sameType(method.getEnclosingElement().asType(), CHANGEABLE_PART))
                        && call.getMethodSelect() instanceof MemberSelectTree) {
                    value = unwrap(((MemberSelectTree) call.getMethodSelect()).getExpression());
                }
            }
            if (value instanceof NewClassTree) {
                NewClassTree constructor = (NewClassTree) value;
                TypeMirror type = typeOf(constructor);
                if (sameType(type, PART)) {
                    List<? extends ExpressionTree> options = constructor.getArguments();
                    if (options.isEmpty() || options.stream().anyMatch(this::hasMissingOption)) {
                        fail(expression, "PartPredicate needs at least one part option and no null options");
                    }
                    return Kind.PART;
                }
                if (managed && isSubtype(type, PART)) return Kind.PART;
                if (sameType(type, CHANGEABLE_PART) || managed && isSubtype(type, CHANGEABLE_PART)) {
                    if (missingPartSupplier) {
                        fail(expression, "a managed controller using ChangeablePartPredicate must implement IChangeablePartSupplier");
                    }
                    return Kind.PART;
                }
                String controller = PREDICATE_PACKAGE + "ControllerPredicate";
                if (sameType(type, controller) || managed && isSubtype(type, controller)) return Kind.CONTROLLER;
                if (sameType(type, PREDICATE_PACKAGE + "AirPredicate")) return Kind.AIR;
                if (sameType(type, PREDICATE_PACKAGE + "SkyPredicate")) return Kind.SKY;
                if (!managed && (sameType(type, PREDICATE_PACKAGE + "BlockPredicate")
                        || sameType(type, PREDICATE_PACKAGE + "OpaqueCubePredicate"))) return Kind.BLOCK;
            }
            if (!managed && !isNull(expression)) return Kind.OTHER;
            fail(expression, managed ? "use an inline predicate supported by managed structures" : "a predicate cannot be null");
            throw new AssertionError();
        }

        private boolean hasMissingOption(ExpressionTree expression) {
            ExpressionTree option = unwrapCasts(expression);
            if (option instanceof NewArrayTree) {
                List<? extends ExpressionTree> values = ((NewArrayTree) option).getInitializers();
                return values == null || values.isEmpty() || values.stream().anyMatch(this::isNull);
            }
            return isNull(option);
        }

        private boolean isNull(ExpressionTree expression) {
            return unwrapCasts(expression).getKind() == Tree.Kind.NULL_LITERAL;
        }

        private TypeMirror typeOf(Tree tree) {
            return trees.getTypeMirror(TreePath.getPath(ownerPath, tree));
        }

        private Element elementOf(Tree tree) {
            return trees.getElement(TreePath.getPath(ownerPath, tree));
        }

        private boolean sameType(TypeMirror actual, String qualifiedName) {
            TypeElement expected = processingEnv.getElementUtils().getTypeElement(qualifiedName);
            return actual != null && expected != null && processingEnv.getTypeUtils().isSameType(actual, expected.asType());
        }

        private boolean isSubtype(TypeMirror actual, String qualifiedName) {
            TypeElement expected = processingEnv.getElementUtils().getTypeElement(qualifiedName);
            return actual != null && expected != null && processingEnv.getTypeUtils().isSubtype(actual, expected.asType());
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

        private void validateManagedExpansion(Set<SkyDirection> skyDirections) {
            Map<Layer, Integer> prefix = new LinkedHashMap<>();
            int axisIndex = axis.ordinal();
            int managerAxis = manager == null ? 0 : manager[axisIndex];
            int fixedSlices = 0;
            long maximumStart = 0;
            for (char symbol : sequence.toCharArray()) {
                Layer layer = layers.get(symbol);
                int previous = prefix.getOrDefault(layer, 0);
                long previousLength = (long) previous * layer.thickness;
                // For this layer to exist, its earlier occurrences must also repeat at least once.
                long minimumStart = fixedSlices + previousLength;
                long advance = maximumStart - minimumStart + (long) layer.thickness * (layer.maximum - 1);
                BitSet starts = null;
                for (Pattern pattern : layer.patterns) {
                    Cell first = position(pattern, minimumStart + pattern.slice);
                    if (predicates.get(pattern.symbol) == Kind.CONTROLLER) {
                        if (!first.at(0, 0, 0)) {
                            fail(pattern.source, "ControllerPredicate must be at the controller anchor for every repeat setting");
                        }
                        continue;
                    }
                    // Pairwise cell distances are greatest at maximum repeats. An optional cell can
                    // still be farther below a fixed anchor when only its own layer repeats.
                    for (SkyDirection direction : skyDirections) {
                        long height = direction.height(first.y, first.z);
                        if (Math.abs(height) >= 256 || manager != null
                                && Math.abs(height - direction.height(manager[1], manager[2])) >= 256) {
                            fail(pattern.source, "layout cannot fit within world height for some repeat settings facing " + direction);
                        }
                    }
                    long firstAxis = first.coordinate(axis);
                    long lastAxis = firstAxis + advance;
                    boolean checkController = firstAxis <= 0 && lastAxis >= 0 && first.onAxisLine(axis, 0, 0, 0);
                    boolean checkManager = manager != null && firstAxis <= managerAxis && lastAxis >= managerAxis
                            && first.onAxisLine(axis, manager[0], manager[1], manager[2]);
                    if (!checkController && !checkManager) continue;
                    long base = firstAxis - previousLength;
                    if (starts == null) {
                        int limit = Math.max(0, managerAxis) - offset[axisIndex] - fixedSlices;
                        starts = reachablePrefix(prefix, layer, limit);
                    }
                    if (checkController && reachesSlice(starts, Math.toIntExact(-base), layer, previous)) {
                        fail(pattern.source, "cell overlaps the controller for some repeat settings");
                    }
                    if (checkManager && reachesSlice(starts, Math.toIntExact(managerAxis - base), layer, previous)) {
                        fail(pattern.source, "cell overlaps the structure manager for some repeat settings");
                    }
                }
                if (layer.expandable) prefix.merge(layer, 1, Integer::sum);
                else fixedSlices++;
                maximumStart += (long) layer.thickness * layer.maximum;
            }
        }

        private BitSet reachablePrefix(Map<Layer, Integer> prefix, Layer current, int limit) {
            BitSet starts = new BitSet();
            starts.set(0);
            for (Map.Entry<Layer, Integer> entry : prefix.entrySet()) {
                Layer layer = entry.getKey();
                if (layer == current) continue;
                long step = (long) entry.getValue() * layer.thickness;
                if (step > limit) continue;
                int repeats = Math.min(layer.maximum, limit / (int) step);
                // Split the bounded count into groups to add all possible shifts without a Cartesian product.
                for (int group = 1; repeats > 0; group *= 2) {
                    int count = Math.min(group, repeats);
                    int shift = count * (int) step;
                    for (int start = starts.previousSetBit(limit - shift); start >= 0; start = starts.previousSetBit(start - 1)) {
                        starts.set(start + shift);
                    }
                    repeats -= count;
                }
            }
            return starts;
        }

        private boolean reachesSlice(BitSet starts, int target, Layer layer, int previous) {
            if (!layer.expandable) return starts.get(target);
            // With r repeats of this symbol, the current occurrence covers copy numbers
            // previous * r through (previous + 1) * r - 1, including its earlier occurrences.
            int maxStart = Math.toIntExact(target - (long) previous * layer.thickness);
            long lastCopy = (previous + 1L) * layer.maximum - 1;
            long minStart = target - lastCopy * layer.thickness;
            for (int start = starts.previousSetBit(maxStart); start >= 0 && start >= minStart; start = starts.previousSetBit(start - 1)) {
                int delta = target - start;
                if (delta % layer.thickness != 0) continue;
                int copy = delta / layer.thickness;
                int minimumRepeats = copy / (previous + 1) + 1;
                if (minimumRepeats <= layer.maximum && (long) previous * minimumRepeats <= copy) return true;
            }
            return false;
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
            long x = offset[0] + (axis == Axis.X ? slice : axis == Axis.Y ? pattern.row : pattern.col);
            long y = offset[1] + (axis == Axis.Y ? slice : pattern.row);
            long z = offset[2] + (axis == Axis.Z ? slice : pattern.col);
            if (Math.abs(x) >= 60_000_000 || Math.abs(y) >= 60_000_000 || Math.abs(z) >= 60_000_000) {
                fail(pattern.source, "cell lies outside the possible world coordinate range");
            }
            return new Cell((int) x, (int) y, (int) z, pattern);
        }

        private TreePath findFailingAfterCheck(TypeElement owner, TypeElement controller) {
            ExecutableElement contract = ElementFilter.methodsIn(controller.getEnclosedElements()).stream()
                    .filter(member -> member.getSimpleName().contentEquals("afterManagedStructureCheck")).findFirst().orElse(null);
            if (contract == null) return null;
            for (ExecutableElement member : ElementFilter.methodsIn(processingEnv.getElementUtils().getAllMembers(owner))) {
                if (!processingEnv.getElementUtils().overrides(member, contract, owner)) continue;
                TreePath hookPath = trees.getPath(member);
                if (hookPath == null) continue;
                MethodTree hook = (MethodTree) hookPath.getLeaf();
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
                    return TreePath.getPath(hookPath, returns.get(0));
                }
            }
            return null;
        }

        private Set<Character> symbols(String name) {
            Set<Character> result = new HashSet<>();
            for (Object value : (List<?>) contract.get(name).getValue()) {
                result.add((Character) ((AnnotationValue) value).getValue());
            }
            return result;
        }

        private NewClassTree chain(ExpressionTree expression, String type, List<MethodInvocationTree> calls) {
            String name = type.substring(type.lastIndexOf('.') + 1);
            ExpressionTree current = unwrap(expression);
            while (current instanceof MethodInvocationTree) {
                MethodInvocationTree call = (MethodInvocationTree) current;
                if (!(call.getMethodSelect() instanceof MemberSelectTree)) fail(call, "expected an inline " + name + " chain");
                calls.add(call);
                current = unwrap(((MemberSelectTree) call.getMethodSelect()).getExpression());
            }
            if (!(current instanceof NewClassTree) || !sameType(typeOf(current), type)) {
                fail(expression, "expected new " + name + " in the builder chain");
            }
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
            if (value == null && source instanceof ExpressionTree) {
                ExpressionTree expression = unwrap((ExpressionTree) source);
                if (expression instanceof IdentifierTree || expression instanceof MemberSelectTree) {
                    Element element = elementOf(expression);
                    if (element instanceof VariableElement) value = ((VariableElement) element).getConstantValue();
                }
            }
            if (!type.isInstance(value)) fail(source, "expected a " + type.getSimpleName() + " literal or constant variable");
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

    private static String methodName(MethodInvocationTree call) {
        return ((MemberSelectTree) call.getMethodSelect()).getIdentifier().toString();
    }

    private static ExpressionTree unwrap(ExpressionTree tree) {
        while (tree instanceof ParenthesizedTree) tree = ((ParenthesizedTree) tree).getExpression();
        return tree;
    }

    private static ExpressionTree unwrapCasts(ExpressionTree tree) {
        tree = unwrap(tree);
        while (tree instanceof TypeCastTree) tree = unwrap(((TypeCastTree) tree).getExpression());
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

    private enum Axis {X, Y, Z}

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

        int coordinate(Axis axis) {return axis == Axis.X ? x : axis == Axis.Y ? y : z;}

        boolean onAxisLine(Axis axis, int x, int y, int z) {
            return (axis == Axis.X || this.x == x) && (axis == Axis.Y || this.y == y) && (axis == Axis.Z || this.z == z);
        }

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
