package cn.kuzuanpa.ktfruaddon.tile.multiblock.example;

import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.IManagedStructureController;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.layerType.ExpandableLayer;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cn.kuzuanpa.ktfruaddon.ktfruaddon;
import gregapi.block.multitileentity.MultiTileEntityRegistry;
import gregapi.code.TagData;
import gregapi.data.TD;
import gregapi.tileentity.multiblocks.IMultiBlockEnergy;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.tileentity.multiblocks.TileEntityBase10MultiBlockBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;

import java.util.Collection;
import java.util.Collections;

import static gregapi.data.CS.*;

/** Creative-tab example. The main block is a small EU buffer and does not implement the manager's UI. */
public class ExampleManagedStructure extends TileEntityBase10MultiBlockBase implements IManagedStructureController, IMultiBlockEnergy {
    public static final int MAIN = 30118, WALL = 31125, INPUT = 31126, OUTPUT = 31127;
    private static final long CAPACITY = 4096;
    private static IStringBaseStructure layout;
    private long energy;

    @CheckStringLayout
    private static IStringBaseStructure createLayout(MultiTileEntityRegistry registry) {
        return new LayerStructure(StructureContext.Axis.Y).layerRule("BE")
                .fixedLayer('B', "PP", " W", "PP")
                .layer('E', new ExpandableLayer(4).variation(" W", " P", " W"))
                .where('W', new PartPredicate(new TileDesc(registry, WALL)))
                .where('P', new PartPredicate(
                        new TileDesc(registry, INPUT, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN),
                        new TileDesc(registry, OUTPUT, MultiTileEntityMultiBlockPart.ONLY_ENERGY_OUT)))
                .setOffset(-1, 0, 0);
    }

    @Override public IStringBaseStructure managedLayout() {
        if (layout == null) layout = createLayout(ktfruaddon.kTileRegistry0);
        return layout;
    }
    @Override public Character managedInteractionLayer() {return 'E';}
    @Override public boolean isInsideStructure(int x, int y, int z) {return isInsideManagedStructure(x, y, z);}
    @Override public boolean checkStructure2(ChunkCoordinates pos, Entity player, IInventory inventory) {
        return isClientSide() ? mStructureOkay : checkManagedStructure(true);
    }
    @Override public boolean checkStructure(boolean force) {
        if (isClientSide()) return mStructureOkay;
        boolean okay = checkManagedStructure(force);
        if (okay != mStructureOkay) {
            mStructureOkay = okay;
            updateClientData();
        }
        return okay;
    }

    @Override public String getFacingTool() {return hasManagedStructure() ? null : super.getFacingTool();}
    @Override public void setPrimaryFacing(byte facing) {if (!hasManagedStructure()) super.setPrimaryFacing(facing);}

    @Override public Collection<TagData> getEnergyTypes(byte side) {return Collections.singleton(TD.Energy.EU);}
    @Override public boolean isEnergyType(TagData type, byte side, boolean emitting) {return type == TD.Energy.EU;}
    @Override public long getEnergyDemanded(TagData type, byte side, long size) {
        return type == TD.Energy.EU && size > 0 && size <= 64 ? (CAPACITY - energy) / size : 0;
    }
    @Override public long getEnergyOffered(TagData type, byte side, long size) {
        return type == TD.Energy.EU && size > 0 && size <= 64 ? energy / size : 0;
    }
    @Override public long getEnergySizeInputRecommended(TagData type, byte side) {return 32;}
    @Override public long getEnergySizeInputMin(TagData type, byte side) {return 1;}
    @Override public long getEnergySizeOutputRecommended(TagData type, byte side) {return 32;}
    @Override public long getEnergySizeOutputMin(TagData type, byte side) {return 1;}
    @Override public long doInject(TagData type, byte side, long size, long amount, boolean inject) {
        if (size <= 0 || size > 64 || amount <= 0) return 0;
        long accepted = Math.min(amount, (CAPACITY - energy) / size);
        if (inject && accepted > 0) {
            energy += accepted * size;
            markDirty();
        }
        return accepted;
    }
    @Override public long doExtract(TagData type, byte side, long size, long amount, boolean extract) {
        if (size <= 0 || size > 64 || amount <= 0) return 0;
        long sent = Math.min(amount, energy / size);
        if (extract && sent > 0) {
            energy -= sent * size;
            markDirty();
        }
        return sent;
    }

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float x, float y, float z) {
        if (player.getHeldItem() != null) return false;
        if (isServerSide()) player.addChatMessage(new ChatComponentTranslation("ktfru.managed.example.energy", energy, CAPACITY));
        return true;
    }

    @Override public void readFromNBT2(NBTTagCompound tag) {
        super.readFromNBT2(tag);
        energy = Math.max(0, Math.min(CAPACITY, tag.getLong(NBT_ENERGY)));
    }
    @Override public void writeToNBT2(NBTTagCompound tag) {
        super.writeToNBT2(tag);
        tag.setLong(NBT_ENERGY, energy);
    }

    @Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.managed.example";}
}
