/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.machine;

import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregtech.tileentity.energy.reactors.MultiTileEntityReactorCore;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidTank;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static gregapi.data.CS.SIDE_ANY;
import static gregapi.data.CS.SIDE_FRONT;
import static gregapi.data.CS.ZL_FT;

public class NuclearAttachmentNeutronConverter extends MultiTileEntityReactorCore implements ITileEntityEnergy {
    public static final int ID = 9971;
    private static final long PACKET = 8192L;
    private static final long CAPACITY = PACKET * 32;
    private static final long OUTPUT_PACKETS = 8;
    private static final String NBT_NEUTRONS = "ktfru.neutronConverter.stored";
    private static final IIconContainer BASE = new Textures.BlockIcons.CustomIcon("machines/research/monitor/base");
    private static final IIconContainer OUTPUT = new Textures.BlockIcons.CustomIcon("machines/research/table/fill/front");
    private volatile long stored;

    static {
        LH.add("ktfru.neutron_converter.input", "Attach horizontally to a fission reactor. Absorbs unmoderated neutrons, one NU per neutron.");
        LH.add("ktfru.neutron_converter.output", "Outputs 8,192 NU packets from the primary facing.");
    }

    // Reactor bridge and storage
    @Override
    public void readFromNBT2(NBTTagCompound tag) {
        super.readFromNBT2(tag);
        stored = Math.max(0, Math.min(CAPACITY, tag.getLong(NBT_NEUTRONS)));
    }

    @Override
    public void writeToNBT2(NBTTagCompound tag) {
        super.writeToNBT2(tag);
        tag.setLong(NBT_NEUTRONS, stored);
    }

    @Override
    public synchronized int getReactorRodNeutronReflection(int slot, int neutrons, boolean moderated) {
        if (!mStopped && !moderated && neutrons > 0 && stored < CAPACITY) {
            stored = Math.min(CAPACITY, stored + neutrons);
            saveBuffer();
        }
        return 0;
    }

    @Override
    public synchronized void onServerTickPost(boolean first) {
        if (first) return;
        long offered = getEnergyOffered(TD.Energy.NU, mFacing, PACKET);
        if (offered <= 0) return;
        long emitted = Util.emitEnergyToNetwork(TD.Energy.NU, PACKET, offered, this);
        if (emitted > 0) {
            stored -= emitted * PACKET;
            saveBuffer();
        }
    }

    // GT energy output
    @Override public boolean isEnergyType(TagData type, byte side, boolean emitting) {
        return emitting && type == TD.Energy.NU && (side == SIDE_ANY || side == mFacing);
    }

    @Override public Collection<TagData> getEnergyTypes(byte side) {
        return isEnergyType(TD.Energy.NU, side, true) ? TD.Energy.NU.AS_LIST : Collections.emptyList();
    }

    @Override public boolean isEnergyEmittingTo(TagData type, byte side, boolean theoretical) {
        return isEnergyType(type, side, true) && (theoretical || !mStopped);
    }

    @Override public long getEnergyOffered(TagData type, byte side, long size) {
        return size == PACKET && isEnergyEmittingTo(type, side, false) ? Math.min(OUTPUT_PACKETS, stored / PACKET) : 0;
    }

    @Override
    public synchronized long doEnergyExtraction(TagData type, byte side, long size, long amount, boolean commit) {
        if (amount <= 0 || !isServerSide()) return 0;
        long extracted = Math.min(amount, getEnergyOffered(type, side, size));
        if (commit && extracted > 0) {
            stored -= extracted * PACKET;
            saveBuffer();
        }
        return extracted;
    }

    @Override public long getEnergySizeOutputMin(TagData type, byte side) {return isEnergyType(type, side, true) ? PACKET : 0;}
    @Override public long getEnergySizeOutputRecommended(TagData type, byte side) {return getEnergySizeOutputMin(type, side);}
    @Override public long getEnergySizeOutputMax(TagData type, byte side) {return getEnergySizeOutputMin(type, side);}

    private void saveBuffer() {
        if (worldObj != null && !worldObj.isRemote) worldObj.markTileEntityChunkModified(xCoord, yCoord, zCoord, this);
    }

    // Attachment interaction
    @Override public byte getDefaultSide() {return SIDE_FRONT;}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.neutron_converter";}
    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float x, float y, float z) {return false;}
    @Override protected IFluidTank getFluidTankFillable2(byte side, FluidStack fluid) {return null;}
    @Override protected IFluidTank getFluidTankDrainable2(byte side, FluidStack fluid) {return null;}
    @Override protected IFluidTank[] getFluidTanks2(byte side) {return ZL_FT;}
    @Override public int funnelFill(byte side, FluidStack fluid, boolean commit) {return 0;}
    @Override public FluidStack tapDrain(byte side, int amount, boolean commit) {return null;}

    @Override
    public void addToolTips(List<String> tips, ItemStack stack, boolean debug) {
        tips.add(LH.get("ktfru.neutron_converter.input"));
        tips.add(LH.get("ktfru.neutron_converter.output"));
    }

    @Override
    public ITexture getTexture2(Block block, int pass, byte side, boolean[] visible) {
        if (!visible[side]) return null;
        ITexture base = BlockTextureDefault.get(BASE, mRGBa);
        return side == mFacing ? BlockTextureMulti.get(base, BlockTextureDefault.get(OUTPUT)) : base;
    }
}
