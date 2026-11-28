package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine;

import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControlComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.storage.DustForms;
import cn.kuzuanpa.ktfruaddon.api.tile.storage.MaterialStorage;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.layerType.ExpandableLayer;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ControllerPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import gregapi.oredict.OreDictItemData;
import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictMaterialStack;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.tileentity.multiblocks.TileEntityBase10MultiBlockBase;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.StatCollector;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static gregapi.data.CS.*;

/** Extensible dust silo. Selected output forms share the same GT material balance. */
public class DustStorage extends TileEntityBase10MultiBlockBase implements IWailaTile, IMachineStatus, ITileEntitySwitchableOnOff {
    private static final String CONTENTS = "ktfru.dust.materials";
    private static final String EXPOSED_FORMS = "ktfru.dust.exposed_forms";
    private static final String TARGET_LAYERS = "ktfru.dust.target_layers";
    private static final int EXTRA_FORM_MASK = ((1 << DustForms.COUNT) - 1) & ~(1 << DustForms.NORMAL);
    private static final int INVENTORY_SIZE = 1 + MaterialStorage.MAX_TYPES * DustForms.COUNT;
    private final MaterialStorage storage = new MaterialStorage();
    // Per-material settings survive an empty balance, independently of the occupied storage slots.
    private final Map<Short, Integer> exposedForms = new HashMap<>();
    private final View[] views = new View[INVENTORY_SIZE];
    private int layerCount;
    private boolean committingViews;

    private final ExpandableLayer storageLayers = new ExpandableLayer(MaterialStorage.MAX_LAYERS)
            .variation(
                    "PPP",
                    "PDP",
                    "PDP",
                    "PDP",
                    "PPP");

    @CheckStringLayout
    private final IStringBaseStructure structure = new LayerStructure(StructureContext.Axis.Y).layerRule("BSC")
            .fixedLayer('B',
                    "PPP",
                    "PPP",
                    "XPP",
                    "PPP",
                    "PPP")
            .layer('S', storageLayers)
            .fixedLayer('C',
                    "PPP",
                    "PPP",
                    "PPP",
                    "PPP",
                    "PPP")
            .where('X', new ControllerPredicate())
            .where('P', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .where('D', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31209)))
            .setOffset(-2, 0, 0);

    public DustStorage() { storageLayers.setExtraData("1"); }

    @Override public byte getDefaultSide() { return SIDE_FRONT; }
    @Override public boolean[] getValidSides() { return SIDES_HORIZONTAL; }
    @Override public String getTileEntityName() { return "ktfru.multitileentity.multiblock.storage.dust"; }

    public int getMaterialCapacity() { return layerCount * MaterialStorage.TYPES_PER_LAYER; }
    public int getStoredMaterialCount() { return storage.size(); }
    public boolean isStorageAvailable() { return getStateOnOff() && isServerSide() && !isDead() && checkStructure(false) && layerCount > 0; }
    public Map<Short, Long> getStoredMaterials() { commitViews(); return storage.contents(); }

    /** Count is in items of the supplied form; multiplication is bounded before it is performed. */
    public long insertDust(ItemStack stack, long count, boolean simulate) {
        commitViews();
        OreDictItemData data = DustForms.data(stack);
        if (data == null || !isStorageAvailable()) return 0;
        long inserted = storage.insert(data.mMaterial.mMaterial.mID, data.mPrefix.mAmount, count, getMaterialCapacity(), simulate);
        if (!simulate && inserted > 0) changed();
        return inserted;
    }

    public long extractDust(ItemStack stack, long count, boolean simulate) {
        commitViews();
        OreDictItemData data = DustForms.data(stack);
        if (data == null || !isStorageAvailable()) return 0;
        long extracted = storage.extract(data.mMaterial.mMaterial.mID, data.mPrefix.mAmount, count, simulate);
        if (!simulate && extracted > 0) changed();
        return extracted;
    }

    private void changed() { super.markDirty(); }

    private boolean isFormExposed(short material, int form) {
        return form == DustForms.NORMAL || (exposedForms.getOrDefault(material, 0) & (1 << form)) != 0;
    }

    /** Returns the toggled form, or -1 when the held item is not an extra dust form. */
    private int toggleExposure(ItemStack held) {
        OreDictItemData data = DustForms.data(held);
        if (data == null || held.stackSize <= 0 || data.mPrefix == DustForms.PREFIXES[DustForms.NORMAL]) return -1;
        for (int form = 0; form < DustForms.COUNT; form++) if (data.mPrefix == DustForms.PREFIXES[form]) {
            commitViews();
            short material = data.mMaterial.mMaterial.mID;
            int mask = exposedForms.getOrDefault(material, 0) ^ (1 << form);
            if (mask == 0) exposedForms.remove(material);
            else exposedForms.put(material, mask);
            for (int slot = 1; slot < views.length; slot++) {
                View view = views[slot];
                if (view != null && view.material == material && view.form == form) views[slot] = null;
            }
            changed();
            causeBlockUpdate();
            return form;
        }
        return -1;
    }

    @Override public void readFromNBT2(NBTTagCompound nbt) {
        control.readFromNBT(nbt);
        super.readFromNBT2(nbt);
        int targetLayers = nbt.hasKey(TARGET_LAYERS) ? nbt.getInteger(TARGET_LAYERS) : 1;
        structure.setExtraData('S', String.valueOf(Math.max(1, Math.min(MaterialStorage.MAX_LAYERS, targetLayers))));
        storage.clear();
        exposedForms.clear();
        NBTTagList settings = nbt.getTagList(EXPOSED_FORMS, 10);
        for (int i = 0; i < settings.tagCount(); i++) {
            NBTTagCompound entry = settings.getCompoundTagAt(i);
            short id = entry.getShort("i");
            int mask = entry.getByte("f") & EXTRA_FORM_MASK;
            if (id >= 0 && id < OreDictMaterial.MATERIAL_ARRAY.length && mask != 0) exposedForms.put(id, mask);
        }
        NBTTagList list = nbt.getTagList(CONTENTS, 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            short id = entry.getShort("i");
            // Retain unknown IDs too: temporarily removing an addon must not erase its material balance.
            if (id >= 0 && id < OreDictMaterial.MATERIAL_ARRAY.length)
                storage.insert(id, 1, entry.getLong("a"), MaterialStorage.MAX_TYPES, false);
        }
        layerCount = 0; // Always revalidate the world before exposing contents after a load or placement.
        mStructureOkay = false;
        mStructureChanged = true;
        Arrays.fill(views, null);
    }

    private void writeContents(NBTTagCompound nbt) {
        commitViews();
        NBTTagList list = new NBTTagList();
        for (Map.Entry<Short, Long> entry : storage.contents().entrySet()) {
            OreDictMaterial material = OreDictMaterial.MATERIAL_ARRAY[entry.getKey()];
            NBTTagCompound tag;
            if (material != null) tag = new OreDictMaterialStack(material, entry.getValue()).save();
            else {
                tag = new NBTTagCompound();
                tag.setShort("i", entry.getKey());
                tag.setLong("a", entry.getValue());
            }
            list.appendTag(tag);
        }
        nbt.setTag(CONTENTS, list);
        NBTTagList settings = new NBTTagList();
        for (Map.Entry<Short, Integer> entry : exposedForms.entrySet()) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setShort("i", entry.getKey());
            tag.setByte("f", entry.getValue().byteValue());
            settings.appendTag(tag);
        }
        nbt.setTag(EXPOSED_FORMS, settings);
        nbt.setInteger(TARGET_LAYERS, storageLayers.extraData);
    }

    @Override public void writeToNBT2(NBTTagCompound nbt) {
        control.writeToNBT(nbt); super.writeToNBT2(nbt); writeContents(nbt); }
    @Override public NBTTagCompound writeItemNBT2(NBTTagCompound nbt) {
        nbt = super.writeItemNBT2(nbt);
        writeContents(nbt);
        return nbt;
    }
    // The real input buffer travels with the controller, just like the material map.
    @Override public boolean keepSlot(int slot) { return slot == 0; }
    @Override public boolean canDrop(int slot) { return false; }

    @Override public boolean checkStructure2(ChunkCoordinates clicked, Entity player, IInventory inventory) {
        for (int x : new int[]{-2, 2}) for (int z : new int[]{0, 2}) {
            int[] pos = StructureContext.convertCoord(mFacing, xCoord, yCoord, zCoord, x, 0, z);
            if (!worldObj.blockExists(pos[0], pos[1], pos[2])) return mStructureOkay;
        }
        if (player != null || inventory != null) {
            checkStorageStructure(new StructureContext(this, StructureContext.StringBaseMode.SET, worldObj, xCoord, yCoord, zCoord, mFacing, player, inventory));
        }
        // SET can stop early when building materials run out. Capacity always comes from a real check.
        return checkStorageStructure(new StructureContext(this, StructureContext.StringBaseMode.CHECK,
                worldObj, xCoord, yCoord, zCoord, mFacing, null, null)) == null;
    }

    private ChunkCoordinates checkStorageStructure(StructureContext context) {
        int previousRepeatCount = storageLayers.repeatCount;
        boolean checking = context.mode == StructureContext.StringBaseMode.CHECK
                || context.mode == StructureContext.StringBaseMode.CHECK_ASYNC;
        try {
            ChunkCoordinates failed = structure.checkStructure(context);
            // ExpandableLayer otherwise accepts a shorter valid prefix. A selected height is exact.
            if (checking && failed == null && storageLayers.repeatCount != storageLayers.extraData)
                failed = context.failedPos;
            if (checking) layerCount = failed == null ? storageLayers.repeatCount : 0;
            return failed;
        } finally {
            if (!checking) storageLayers.repeatCount = previousRepeatCount;
        }
    }

    @Override public long onToolClick2(String tool, long durability, long quality, Entity player, List<String> chat,
                                      IInventory inventory, boolean sneaking, ItemStack stack, byte side, float hitX, float hitY, float hitZ) {
        if (TOOL_screwdriver.equals(tool)) {
            if (!isServerSide()) return 0;
            int target = Math.max(1, Math.min(MaterialStorage.MAX_LAYERS, storageLayers.extraData + (sneaking ? -1 : 1)));
            if (target != storageLayers.extraData) {
                structure.setExtraData('S', String.valueOf(target));
                layerCount = 0;
                onStructureChange();
                changed();
                causeBlockUpdate();
            }
            if (chat != null) chat.add(StatCollector.translateToLocalFormatted("ktfru.dust_storage.target", target));
            return 1000;
        }
        return super.onToolClick2(tool, durability, quality, player, chat, inventory, sneaking, stack, side, hitX, hitY, hitZ);
    }

    @Override public boolean isInsideStructure(int x, int y, int z) { return structure.isInsideStructure(this, mFacing, x, y, z); }

    @Override public void onTick2(long timer, boolean server) {
        super.onTick2(timer, server);
        if (!server) return;
        commitViews();
        ItemStack input = slot(0);
        if (input != null) {
            int inserted = (int)insertDust(input, input.stackSize, false);
            if (inserted > 0) {
                input.stackSize -= inserted;
                if (input.stackSize <= 0) slot(0, null);
                super.markDirty();
            }
        }
    }

    @Override public ItemStack[] getDefaultInventory(NBTTagCompound nbt) { return new ItemStack[INVENTORY_SIZE]; }
    @Override public boolean canSave(int slot) { return slot == 0; }
    @Override public int getSizeInventory() { return INVENTORY_SIZE; }
    @Override public int[] getAccessibleSlotsFromSide2(byte side) {
        return isStorageAvailable() ? gregapi.util.UT.Code.getAscendingArray(INVENTORY_SIZE) : new int[0];
    }
    @Override public boolean canInsertItem2(int slot, ItemStack stack, byte side) {
        return slot == 0 && DustForms.data(stack) != null && insertDust(stack, 1, true) > 0;
    }
    @Override public boolean isItemValidForSlot(int slot, ItemStack stack) { return canInsertItem2(slot, stack, SIDE_ANY); }
    @Override public boolean canExtractItem2(int slot, ItemStack stack, byte side) {
        if (slot == 0) return true; // Allow a blocked buffer to be recovered.
        if (slot < 1 || slot >= INVENTORY_SIZE || !isStorageAvailable()) return false;
        OreDictItemData data = DustForms.data(stack);
        return data != null && data.mMaterial.mMaterial.mID == storage.materialAt((slot - 1) / DustForms.COUNT)
                && isFormExposed(data.mMaterial.mMaterial.mID, (slot - 1) % DustForms.COUNT)
                && data.mPrefix == DustForms.PREFIXES[(slot - 1) % DustForms.COUNT];
    }

    private static final class View {
        final short material;
        final int form;
        ItemStack stack;
        int size;
        View(short material, int form, ItemStack stack) {
            this.material = material; this.form = form; this.stack = stack; this.size = stack == null ? 0 : stack.stackSize;
        }
    }

    /** Some pipes edit the returned ItemStack in place, then call markDirty instead of a setter. */
    private void commitViews() {
        if (committingViews) return;
        committingViews = true;
        boolean changed = false;
        try {
            for (View view : views) if (view != null && view.stack != null && view.stack.stackSize < view.size) {
                long removed = storage.extract(view.material, DustForms.PREFIXES[view.form].mAmount,
                        view.size - Math.max(0, view.stack.stackSize), false);
                view.size = Math.max(0, view.stack.stackSize);
                changed |= removed > 0;
            }
            if (changed) changed();
        } finally { committingViews = false; }
    }

    @Override public void markDirty() { commitViews(); super.markDirty(); }

    @Override public ItemStack getStackInSlot(int slot) {
        if (slot == 0) return super.getStackInSlot(slot);
        if (slot < 1 || slot >= INVENTORY_SIZE) return null;
        commitViews();
        short material = storage.materialAt((slot - 1) / DustForms.COUNT);
        int form = (slot - 1) % DustForms.COUNT;
        ItemStack stack = isFormExposed(material, form) && isStorageAvailable() ? DustForms.stack(material, form) : null;
        if (stack != null) {
            // Like GT mass storage, advertise the full count that the vanilla int interface can carry.
            // The underlying long balance can be larger; extracting makes the remaining window visible.
            stack.stackSize = (int)Math.min(Integer.MAX_VALUE, storage.amount(material) / DustForms.PREFIXES[form].mAmount);
            if (stack.stackSize <= 0) stack = null;
        }
        views[slot] = new View(material, form, stack);
        return stack;
    }

    @Override public ItemStack decrStackSize(int slot, int count) {
        if (slot == 0) return super.decrStackSize(slot, count);
        ItemStack stack = getStackInSlot(slot);
        if (stack == null || count <= 0) return null;
        int extracted = (int)extractDust(stack, Math.min(count, stack.stackSize), false);
        if (extracted == 0) return null;
        View view = views[slot];
        view.size -= extracted;
        view.stack = view.size == 0 ? null : gregapi.util.ST.amount(view.size, stack);
        return gregapi.util.ST.amount(extracted, stack);
    }

    @Override public void setInventorySlotContents(int slot, ItemStack stack) {
        if (slot == 0) {
            if (stack == null || DustForms.data(stack) != null) super.setInventorySlotContents(slot, stack);
            return;
        }
        if (slot < 1 || slot >= INVENTORY_SIZE) return;
        View view = views[slot];
        if (view == null) { getStackInSlot(slot); view = views[slot]; }
        if (view.material < 0 || !isFormExposed(view.material, view.form)) return;
        OreDictItemData data = DustForms.data(stack);
        if (stack != null && (data == null || data.mMaterial.mMaterial.mID != view.material
                || data.mPrefix != DustForms.PREFIXES[view.form])) return;
        int newSize = stack == null ? 0 : Math.max(0, stack.stackSize);
        int difference = newSize - view.size;
        // Output writes only replace the exposed window. An increase is used by hopper rollback.
        if (difference < 0) storage.extract(view.material, DustForms.PREFIXES[view.form].mAmount, -(long)difference, false);
        else if (difference > 0) storage.insert(view.material, DustForms.PREFIXES[view.form].mAmount,
                difference, MaterialStorage.MAX_TYPES, false);
        view.stack = stack;
        view.size = newSize;
        if (difference != 0) changed();
    }

    @Override public ItemStack getStackInSlotOnClosing(int slot) { return decrStackSize(slot, Integer.MAX_VALUE); }

    @Override public void addToolTips(List<String> list, ItemStack stack, boolean f3) {
        super.addToolTips(list, stack, f3);
        for (String suffix : new String[]{"forms", "capacity", "structure", "target_hint", "io", "exposure", "shared", "retained"})
            list.add(StatCollector.translateToLocal("ktfru.dust_storage." + suffix));
    }

    @Override public void onMagnifyingGlass2(List<String> list) {
        list.add(StatCollector.translateToLocalFormatted("ktfru.dust_storage.target", storageLayers.extraData));
        list.add(StatCollector.translateToLocalFormatted("ktfru.dust_storage.status", layerCount, storage.size(), getMaterialCapacity()));
    }

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        if (!isServerSide()) return true;
        ItemStack held = player.getCurrentEquippedItem();
        int toggledForm = toggleExposure(held);
        if (toggledForm >= 0) {
            short material = DustForms.data(held).mMaterial.mMaterial.mID;
            player.addChatMessage(new ChatComponentText(StatCollector.translateToLocalFormatted(
                    isFormExposed(material, toggledForm) ? "ktfru.dust_storage.exposure_enabled" : "ktfru.dust_storage.exposure_disabled",
                    held.getDisplayName())));
            return true;
        }
        if (held != null && held.getItem() instanceof ItemProjector) {
            checkStorageStructure(new StructureContext(this, StructureContext.StringBaseMode.PROJECT,
                    worldObj, xCoord, yCoord, zCoord, mFacing, player, null));
        } else {
            checkStructure(true);
            player.addChatMessage(new ChatComponentText(StatCollector.translateToLocalFormatted(
                    "ktfru.dust_storage.target", storageLayers.extraData)));
            player.addChatMessage(new ChatComponentText(StatCollector.translateToLocalFormatted(
                    "ktfru.dust_storage.status", layerCount, storage.size(), getMaterialCapacity())));
        }
        return true;
    }

    @Override public NBTTagCompound getWailaNBT(TileEntity te, NBTTagCompound nbt) {
        IWailaTile.super.getWailaNBT(te, nbt);
        nbt.setInteger("dust.layers", layerCount);
        nbt.setInteger("dust.types", storage.size());
        nbt.setInteger("dust.target_layers", storageLayers.extraData);
        return nbt;
    }
    @Override public List<String> getWailaBody(List<String> tip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        IWailaTile.super.getWailaBody(tip, accessor, config);
        int layers = accessor.getNBTData().getInteger("dust.layers");
        tip.add(StatCollector.translateToLocalFormatted("ktfru.dust_storage.target",
                accessor.getNBTData().getInteger("dust.target_layers")));
        tip.add(StatCollector.translateToLocalFormatted("ktfru.dust_storage.status", layers,
                accessor.getNBTData().getInteger("dust.types"), layers * MaterialStorage.TYPES_PER_LAYER));
        return tip;
    }

    @Override public void onMagnifyingGlass(List<String> aChatReturn) {
        super.onMagnifyingGlass(aChatReturn);
        MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
    }


    public final MachineControlComponent control = new MachineControlComponent(this, this::updateClientData);
    @Override public boolean getStateOnOff() {return control.getStateOnOff();}
    @Override public boolean setStateOnOff(boolean on) {control.setStateOnOff(on); markDirty(); return getStateOnOff();}


    @Override public boolean isRunningPossible() {return slotHas(0);}
    @Override public boolean isRunning() {return getStateOnOff() && (slotHas(0) && isStorageAvailable());}

}
