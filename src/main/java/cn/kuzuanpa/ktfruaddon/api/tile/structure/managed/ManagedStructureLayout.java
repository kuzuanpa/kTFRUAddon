package cn.kuzuanpa.ktfruaddon.api.tile.structure.managed;

import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.AirPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ChangeablePartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ControllerPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.IStructurePredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.SkyPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import gregapi.block.multitileentity.MultiTileEntityClassContainer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.ChunkPosition;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureManager.*;

final class ManagedStructureLayout {
    static final int MAX_CELLS = 100_000;
    private static final TileDesc[] NO_OPTIONS = new TileDesc[0];
    final Map<ChunkPosition, Cell> cells = new LinkedHashMap<>();
    private final Map<ChunkPosition, IStructurePredicate> conditions = new LinkedHashMap<>();
    final StructureContext context;
    private IStringBaseStructure.LayoutCursor cursor;

    static ManagedStructureLayout open(ManagedStructureManager manager, IManagedStructureController controller,
                                       Map<Character, Integer> repeats, Map<ChunkPosition, PartEntry> previous) {
        ManagedStructureLayout layout = new ManagedStructureLayout(manager, controller);
        IStringBaseStructure blueprint = controller.managedLayout();
        if (blueprint == null) throw new EditFailure(Status.INVALID_LAYOUT, controller.getCoords());
        ChunkPosition main = positionKey(controller.getCoords());
        ChunkPosition builder = positionKey(manager.getCoords());
        Map<Character, TileDesc[]> fixedOptions = new HashMap<>();
        layout.cursor = blueprint.openLayout(layout.context, repeats, (symbol, predicate, x, y, z) -> {
            ChunkPosition pos = new ChunkPosition(x, y, z);
            // The GT controller is the anchor. Older blueprints may still name it explicitly.
            if (pos.equals(main)) return;
            if (layout.cells.size() + layout.conditions.size() >= MAX_CELLS || layout.cells.containsKey(pos)
                    || layout.conditions.containsKey(pos) || pos.equals(builder)
                    || predicate instanceof ControllerPredicate) throw new EditFailure(Status.INVALID_LAYOUT, coordinates(pos));
            if (!isWorldPosition(manager.getWorld(), x, y, z)) throw new EditFailure(Status.INVALID_LAYOUT, coordinates(pos));
            TileDesc[] options = partOptions(controller, symbol, predicate, pos, fixedOptions);
            if (options.length == 0) layout.conditions.put(pos, predicate);
            else layout.cells.put(pos, new Cell(symbol, options, previous.get(pos), false));
        });
        return layout;
    }

    boolean advance(int budget) {
        if (cursor == null) return true;
        for (int i = 0; i < budget; i++) {
            if (cursor.advance()) continue;
            cursor = null;
            if (cells.isEmpty()) throw new EditFailure(Status.INVALID_LAYOUT, null);
            return true;
        }
        return false;
    }

    void checkConditions() {
        conditions.forEach((pos, predicate) -> {
            ChunkCoordinates coords = coordinates(pos);
            if (!isLoaded(context.world, coords)) throw new EditFailure(Status.NOT_LOADED, coords);
            if (!predicate.check(context, pos.chunkPosX, pos.chunkPosY, pos.chunkPosZ)) {
                throw new EditFailure(Status.CONDITION, coords);
            }
        });
    }

    static ManagedStructureLayout replacement(ManagedStructureManager manager, IManagedStructureController controller,
                                              ChunkCoordinates pos, PartEntry installed, ItemStack item) {
        ManagedStructureLayout layout = new ManagedStructureLayout(manager, controller);
        ChunkPosition key = positionKey(pos);
        Cell port = port(controller, key, installed);
        if (port == null || !port.select(item)) throw new EditFailure(Status.INVALID_PORT, pos);
        layout.cells.put(key, port);
        return layout;
    }

    static Cell port(IManagedStructureController controller, ChunkPosition pos, PartEntry installed) {
        if (installed == null || controller == null) return null;
        return port(controller, controller.managedLayout(), pos, installed, new HashMap<>());
    }

    static Cell port(IManagedStructureController controller, IStringBaseStructure blueprint, ChunkPosition pos,
                     PartEntry installed, Map<Character, TileDesc[]> fixedOptions) {
        if (blueprint == null) return null;
        IStructurePredicate predicate = blueprint.getPredicates().get(installed.symbol);
        if (!(predicate instanceof PartPredicate || predicate instanceof ChangeablePartPredicate)) return null;
        if (predicate instanceof PartPredicate && !((PartPredicate) predicate).hasAlternatives()) return null;
        TileDesc[] options = partOptions(controller, installed.symbol, predicate, pos, fixedOptions);
        Cell port = new Cell(installed.symbol, options, installed, true);
        return port.alternatives.length == 0 ? null : port;
    }

    ManagedStructureLayout(ManagedStructureManager manager, IManagedStructureController controller) {
        int facing = controller.getFacing();
        if (facing < 0 || facing >= 6) throw new EditFailure(Status.INVALID_LAYOUT, controller.getCoords());
        context = new StructureContext(controller, StructureContext.StringBaseMode.CHECK, manager.getWorld(),
                controller.getX(), controller.getY(), controller.getZ(), (byte) facing);
    }

    private static TileDesc[] partOptions(IManagedStructureController controller, char symbol, IStructurePredicate predicate,
                                          ChunkPosition pos, Map<Character, TileDesc[]> fixedOptions) {
        if (predicate instanceof PartPredicate) {
            return fixedOptions.computeIfAbsent(symbol, key -> partOptions(controller, key, predicate, pos));
        }
        return partOptions(controller, symbol, predicate, pos);
    }

    private static TileDesc[] partOptions(IManagedStructureController controller, char symbol, IStructurePredicate predicate, ChunkPosition pos) {
        Class<?> type = predicate.getClass();
        if (type == AirPredicate.class || type == SkyPredicate.class) return NO_OPTIONS;
        TileDesc[] options;
        if (predicate instanceof PartPredicate) options = ((PartPredicate) predicate).getPartOptions();
        else if (predicate instanceof ChangeablePartPredicate) options = ChangeablePartPredicate.getPartOptions(controller, symbol);
        else throw new EditFailure(Status.UNSUPPORTED_PREDICATE, coordinates(pos));
        if (options == null || options.length == 0) throw new EditFailure(Status.INVALID_LAYOUT, coordinates(pos));
        TileDesc[] result = new TileDesc[options.length];
        Set<String> variants = new HashSet<>();
        for (int i = 0; i < options.length; i++) {
            TileDesc option = options[i];
            if (option == null || option.aRegistry == null || option.aDesign < 0 || option.aDesign > 255) {
                throw new EditFailure(Status.INVALID_LAYOUT, coordinates(pos));
            }
            if (!variants.add(option.aRegistry.mNameInternal + "/" + option.aRegistryMeta)) {
                throw new EditFailure(Status.INVALID_LAYOUT, coordinates(pos));
            }
            MultiTileEntityClassContainer registered = option.aRegistry.getClassContainer(option.aRegistryMeta);
            if (registered == null || !(registered.mCanonicalTileEntity instanceof ManagedStructurePart)) {
                throw new EditFailure(Status.NOT_MANAGED_PART, coordinates(pos));
            }
            result[i] = new TileDesc(option.aRegistry, option.aRegistryMeta, option.aUsage, option.aDesign);
        }
        return result;
    }

    Map<ChunkPosition, PartEntry> manifest() {
        Map<ChunkPosition, PartEntry> result = new LinkedHashMap<>();
        cells.forEach((pos, cell) -> {
            if (cell.chosen != null) result.put(pos, new PartEntry(cell.symbol, cell.chosen.aRegistry.mNameInternal, cell.chosen.aRegistryMeta,
                    cell.chosen.aUsage, cell.chosen.aDesign));
        });
        return result;
    }

    static final class Cell {
        final char symbol;
        final TileDesc[] alternatives;
        final PartEntry installed;
        TileDesc chosen;

        Cell(char symbol, TileDesc[] options, PartEntry previous, boolean forPort) {
            this.symbol = symbol;
            installed = previous != null && previous.symbol == symbol ? previous : null;
            alternatives = !forPort ? NO_OPTIONS : installed == null ? options : Arrays.stream(options)
                    .filter(option -> !installed.matches(option)).toArray(TileDesc[]::new);
            chosen = options[0];
            if (installed == null) return;
            for (TileDesc option : options) {
                if (installed.matches(option)) {
                    chosen = option;
                    break;
                }
            }
        }

        boolean select(ItemStack item) {
            if (item == null || item.stackSize <= 0) return false;
            for (TileDesc option : alternatives) {
                if (item.getItem() == Item.getItemFromBlock(option.aRegistry.mBlock)
                        && item.getItemDamage() == option.aRegistryMeta) {
                    chosen = option;
                    return true;
                }
            }
            return false;
        }
    }

    static final class PartEntry {
        final char symbol;
        final String registry;
        final short id;
        final Integer usage;
        final int design;

        PartEntry(char symbol, String registry, short id, Integer usage, int design) {
            this.symbol = symbol;
            this.registry = registry;
            this.id = id;
            this.usage = usage;
            this.design = design;
        }

        boolean samePlacement(Cell cell) {
            return cell != null && cell.chosen != null && symbol == cell.symbol && matches(cell.chosen)
                    && (usage == null || usage == cell.chosen.aUsage && design == cell.chosen.aDesign);
        }

        boolean matches(TileDesc desc) {return id == desc.aRegistryMeta && registry.equals(desc.aRegistry.mNameInternal);}
    }
}
