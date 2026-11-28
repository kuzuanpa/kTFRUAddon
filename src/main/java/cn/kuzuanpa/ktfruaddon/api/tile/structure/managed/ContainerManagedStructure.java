package cn.kuzuanpa.ktfruaddon.api.tile.structure.managed;

import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureLayout.Cell;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureLayout.PartEntry;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureManager.EditFailure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureManager.Result;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureManager.Status;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import gregapi.block.multitileentity.MultiTileEntityRegistry;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.ChunkPosition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureManager.coordinates;
import static cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureManager.positionKey;

/** The builder uses ordinary inventory window packets for slots, display fields, and actions. */
public final class ContainerManagedStructure extends Container {
    public enum Action {BUILD, NEXT_LAYER, SHRINK, EXTEND, PREVIOUS_PORT, NEXT_PORT, NEXT_VARIANT, REPLACE, DISMANTLE}
    public enum Field {
        FLAGS, LAYER, LAYERS, REPEATS, MAX_REPEATS, PORT, PORTS, X, Y, Z, VARIANT_ITEM, VARIANT_META, VARIANTS,
        RESULT, CURRENT_ITEM, CURRENT_META, NEEDED_ITEM, NEEDED_META, RETURNED,
        RESULT_POSITION, RESULT_X, RESULT_Y, RESULT_Z, REPLACE_TOKEN
    }

    public static final int LINKED = 1, BUILT = 2, FORMED = 4, CONFIRM_DISMANTLE = 8, WORKING = 16;
    private static int lastReplaceToken;

    private final ManagedStructureManager manager;
    private final EntityPlayer player;
    private final IInventory stock;
    private final int[] display = new int[Field.values().length];
    private final Map<Character, Integer> draft = new HashMap<>();
    private IManagedStructureController controller;
    private Map<Character, Integer> limits = Collections.emptyMap();
    private List<Character> layers = Collections.emptyList();
    private List<Map.Entry<ChunkPosition, Cell>> ports = Collections.emptyList();
    private int revision = -1, layer, port = -1, variant, replaceToken;
    private boolean confirmDismantle;
    private Status result;
    private Result seenJobResult;
    private ItemStack neededMaterial;
    private ChunkCoordinates resultPosition;
    private int returned;

    public ContainerManagedStructure(ManagedStructureManager manager, EntityPlayer player) {
        this.manager = manager;
        this.player = player;
        stock = manager.stock();
        for (int slot = 0; slot < stock.getSizeInventory(); slot++) {
            addSlotToContainer(new Slot(stock, slot, 12 + slot % 9 * 18, 24 + slot / 9 * 18));
        }
        for (int slot = 0; slot < 27; slot++) {
            addSlotToContainer(new Slot(player.inventory, slot + 9, 12 + slot % 9 * 18, 96 + slot / 9 * 18));
        }
        for (int slot = 0; slot < 9; slot++) addSlotToContainer(new Slot(player.inventory, slot, 12 + slot * 18, 154));
    }

    @Override public boolean canInteractWith(EntityPlayer actor) {
        return actor == player && (actor.worldObj.isRemote || manager.canUse(actor));
    }

    @Override public ItemStack slotClick(int slot, int button, int mode, EntityPlayer actor) {
        return canInteractWith(actor) ? super.slotClick(slot, button, mode, actor) : null;
    }

    @Override public ItemStack transferStackInSlot(EntityPlayer actor, int index) {
        if (!canInteractWith(actor) || index < 0 || index >= inventorySlots.size()) return null;
        Slot slot = (Slot) inventorySlots.get(index);
        if (!slot.getHasStack()) return null;
        ItemStack stack = slot.getStack();
        ItemStack original = stack.copy();
        int stockSlots = stock.getSizeInventory();
        if (index < stockSlots) {
            if (!mergeItemStack(stack, stockSlots, inventorySlots.size(), true)) return null;
        } else if (!stock.isItemValidForSlot(0, stack) || !mergeItemStack(stack, 0, stockSlots, false)) {
            return null;
        }
        if (stack.stackSize == 0) slot.putStack(null);
        else slot.onSlotChanged();
        slot.onPickupFromSlot(actor, stack);
        return original;
    }

    @Override public boolean enchantItem(EntityPlayer actor, int button) {
        if (actor.worldObj.isRemote || !canInteractWith(actor) || button < 0 || button >= Action.values().length) return false;
        refreshLayout();
        Action action = Action.values()[button];
        if (action == Action.REPLACE || manager.hasJob() && action != Action.DISMANTLE) return false;
        if (action != Action.DISMANTLE) confirmDismantle = false;
        switch (action) {
            case BUILD:
                if (controller == null) return false;
                Map<Character, Integer> settings = new HashMap<>(manager.getRepeats());
                settings.putAll(draft);
                execute(settings, null, null, false);
                break;
            case NEXT_LAYER:
                if (layers.isEmpty()) return false;
                layer = (layer + 1) % layers.size();
                break;
            case SHRINK:
            case EXTEND:
                if (layers.isEmpty()) return false;
                char symbol = layers.get(layer);
                int repeats = chosenRepeats(symbol);
                if (action == Action.SHRINK && repeats > 0) draft.put(symbol, repeats - 1);
                if (action == Action.EXTEND && repeats < limits.get(symbol)) draft.put(symbol, repeats + 1);
                break;
            case PREVIOUS_PORT:
            case NEXT_PORT:
                if (ports.isEmpty()) return false;
                port = port < 0 ? (action == Action.NEXT_PORT ? 0 : ports.size() - 1)
                        : Math.floorMod(port + (action == Action.NEXT_PORT ? 1 : -1), ports.size());
                variant = 0;
                manager.selectPort(actor, coordinates(ports.get(port).getKey()));
                updateReplaceToken();
                break;
            case NEXT_VARIANT:
                if (port < 0) return false;
                variant = (variant + 1) % (ports.get(port).getValue().alternatives.length);
                updateReplaceToken();
                break;
            case DISMANTLE:
                if (!manager.hasStructure()) return false;
                if (confirmDismantle) {
                    confirmDismantle = false;
                    execute(manager.getRepeats(), null, null, true);
                } else confirmDismantle = true;
                break;
        }
        return true;
    }

    public boolean replaceSelectedPort(EntityPlayer actor, int expectedToken) {
        if (!canInteractWith(actor) || actor.worldObj.isRemote) return false;
        refreshLayout();
        if (port < 0 || expectedToken == 0 || expectedToken != replaceToken || manager.hasJob()) {
            setResult(new Result(Status.STALE_SELECTION, null));
            return false;
        }
        confirmDismantle = false;
        TileDesc replacement = selectedVariant();
        execute(manager.getRepeats(), coordinates(ports.get(port).getKey()),
                replacement.aRegistry.getItem(replacement.aRegistryMeta), false);
        return true;
    }

    private void execute(Map<Character, Integer> settings, ChunkCoordinates position, ItemStack replacement, boolean dismantle) {
        Result outcome = manager.editFromStock(player, settings, position, replacement, dismantle);
        seenJobResult = manager.jobResult();
        setResult(outcome);
        if (outcome.position != null) player.addChatMessage(outcome.message());
        if (result == Status.INVALID_PORT) revision = -1;
    }

    private void setResult(Result outcome) {
        result = outcome.status;
        neededMaterial = outcome.material;
        resultPosition = outcome.position;
        returned = outcome.returned;
    }

    private void refreshLayout() {
        IManagedStructureController current = manager.findController();
        if (current == controller && revision == manager.layoutRevision()) return;
        controller = current;
        revision = manager.layoutRevision();
        draft.clear();
        layer = 0;
        port = -1;
        variant = 0;
        confirmDismantle = false;
        limits = Collections.emptyMap();
        layers = Collections.emptyList();
        try {
            IStringBaseStructure layout = controller == null ? null : controller.managedLayout();
            if (layout != null) {
                limits = layout.getExpansionLimits();
                layers = new ArrayList<>(limits.keySet());
            }
            ports = new ArrayList<>(manager.replaceablePorts(controller).entrySet());
            ChunkCoordinates selectedPos = manager.selectedPort(player);
            ChunkPosition selected = selectedPos == null ? null : positionKey(selectedPos);
            for (int i = 0; i < ports.size(); i++) {
                if (ports.get(i).getKey().equals(selected)) {
                    port = i;
                    break;
                }
            }
        } catch (EditFailure | IllegalArgumentException | UnsupportedOperationException failure) {
            ports = Collections.emptyList();
            setResult(new Result(Status.INVALID_LAYOUT, null));
        }
        updateReplaceToken();
    }

    private void updateReplaceToken() {
        if (port < 0) {
            replaceToken = 0;
        } else {
            if (++lastReplaceToken == 0) ++lastReplaceToken;
            replaceToken = lastReplaceToken;
        }
    }

    private int chosenRepeats(char symbol) {return draft.getOrDefault(symbol, manager.repeats(symbol));}

    private TileDesc selectedVariant() {return ports.get(port).getValue().alternatives[variant];}

    public int get(Field field) {return display[field.ordinal()];}

    @Override public void addCraftingToCrafters(ICrafting listener) {
        super.addCraftingToCrafters(listener);
        for (Field field : Field.values()) sendField(listener, field.ordinal(), get(field));
    }

    @Override public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (player.worldObj.isRemote) return;
        refreshLayout();
        Result outcome = manager.jobResult();
        if (outcome != null && outcome != seenJobResult) {
            seenJobResult = outcome;
            setResult(outcome);
        }
        int flags = (controller == null ? 0 : LINKED) | (manager.hasStructure() ? BUILT : 0)
                | (controller != null && manager.isFormed(controller) ? FORMED : 0)
                | (confirmDismantle ? CONFIRM_DISMANTLE : 0)
                | (manager.hasJob() ? WORKING : 0);
        char symbol = layers.isEmpty() ? 0 : layers.get(layer);
        ChunkCoordinates position = port < 0 ? null : coordinates(ports.get(port).getKey());
        TileDesc replacement = port < 0 ? null : selectedVariant();
        set(Field.FLAGS, flags);
        set(Field.LAYER, symbol);
        set(Field.LAYERS, layers.size());
        set(Field.REPEATS, symbol == 0 ? 0 : chosenRepeats(symbol));
        set(Field.MAX_REPEATS, symbol == 0 ? 0 : limits.get(symbol));
        set(Field.PORT, port + 1);
        set(Field.PORTS, ports.size());
        set(Field.X, position == null ? 0 : position.posX);
        set(Field.Y, position == null ? 0 : position.posY);
        set(Field.Z, position == null ? 0 : position.posZ);
        set(Field.VARIANT_ITEM, replacement == null ? 0 : Item.getIdFromItem(Item.getItemFromBlock(replacement.aRegistry.mBlock)));
        set(Field.VARIANT_META, replacement == null ? 0 : replacement.aRegistryMeta);
        set(Field.VARIANTS, replacement == null ? 0 : ports.get(port).getValue().alternatives.length);
        set(Field.RESULT, result == null ? 0 : result.ordinal() + 1);
        PartEntry current = port < 0 ? null : ports.get(port).getValue().installed;
        MultiTileEntityRegistry registry = current == null ? null : MultiTileEntityRegistry.getRegistry(current.registry);
        set(Field.CURRENT_ITEM, registry == null ? 0 : Item.getIdFromItem(Item.getItemFromBlock(registry.mBlock)));
        set(Field.CURRENT_META, current == null ? 0 : current.id);
        set(Field.NEEDED_ITEM, neededMaterial == null ? 0 : Item.getIdFromItem(neededMaterial.getItem()));
        set(Field.NEEDED_META, neededMaterial == null ? 0 : neededMaterial.getItemDamage());
        set(Field.RETURNED, returned);
        set(Field.RESULT_POSITION, resultPosition == null ? 0 : 1);
        set(Field.RESULT_X, resultPosition == null ? 0 : resultPosition.posX);
        set(Field.RESULT_Y, resultPosition == null ? 0 : resultPosition.posY);
        set(Field.RESULT_Z, resultPosition == null ? 0 : resultPosition.posZ);
        set(Field.REPLACE_TOKEN, replaceToken);
    }

    private void set(Field field, int value) {
        int index = field.ordinal();
        if (display[index] == value) return;
        display[index] = value;
        for (Object listener : crafters) sendField((ICrafting) listener, index, value);
    }

    // Window properties are shorts on the wire. World coordinates and repeat counts are ints.
    private void sendField(ICrafting listener, int index, int value) {
        listener.sendProgressBarUpdate(this, index * 2, value & 0xffff);
        listener.sendProgressBarUpdate(this, index * 2 + 1, value >>> 16);
    }

    @Override public void updateProgressBar(int id, int value) {
        int index = id / 2;
        if (id < 0 || index >= display.length) return;
        int shift = (id & 1) * 16;
        display[index] = (display[index] & ~(0xffff << shift)) | ((value & 0xffff) << shift);
    }
}
