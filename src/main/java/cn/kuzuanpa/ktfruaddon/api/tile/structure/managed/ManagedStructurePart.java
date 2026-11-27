package cn.kuzuanpa.ktfruaddon.api.tile.structure.managed;

import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import gregapi.block.multitileentity.IMultiTileEntity.IMTE_CanEntityDestroy;
import gregapi.block.multitileentity.IMultiTileEntity.IMTE_OnBlockExploded;
import gregapi.code.ArrayListNoNulls;
import gregapi.network.INetworkHandler;
import gregapi.network.IPacket;
import gregapi.tileentity.multiblocks.ITileEntityMultiBlockController;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.util.UT;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;

import java.util.List;
import java.util.UUID;

/** A GT6 forwarding part that can be installed and protected by a separate structure manager. */
public class ManagedStructurePart extends MultiTileEntityMultiBlockPart implements IMTE_CanEntityDestroy, IMTE_OnBlockExploded {
    static final String NBT_MANAGED = "ktfru.managedPart";
    private UUID owner;
    private ChunkCoordinates managerPos;
    private boolean paid, pending;
    private boolean clientManaged;

    public final boolean isManaged() {return owner != null || clientManaged;}

    final boolean belongsTo(ManagedStructureManager manager, UUID id) {
        return id != null && id.equals(owner) && manager.getCoords().equals(managerPos);
    }

    final boolean matches(TileDesc desc) {
        return getMultiTileEntityRegistryID() == desc.aRegistry.currentID() && getMultiTileEntityID() == desc.aRegistryMeta;
    }

    final boolean assignedTo(IManagedStructureController controller, TileDesc desc) {
        return controller.getCoords().equals(mTargetPos) && mDesign == desc.aDesign && mMode == desc.aUsage;
    }

    final void bind(ManagedStructureManager manager, UUID id, IManagedStructureController controller, TileDesc desc) {
        owner = id;
        managerPos = manager.getCoords();
        mTarget = null;
        mTargetPos = controller.getCoords();
        mDesign = (short) desc.aDesign;
        mMode = desc.aUsage;
    }

    final void beginInstallation() {pending = true;}
    final boolean isInstalled() {return !pending;}
    final void finishInstallation(boolean paid) {
        this.paid = paid;
        pending = false;
    }

    final boolean wasPaid() {return paid && !pending;}

    /**
     * Stateful terminals can veto edits until their local contents are removed.
     * Recovered parts serialize portable data through the usual GT writeItemNBT hook.
     */
    public boolean canRemoveFromManagedStructure() {return !hasCovers();}

    private ManagedStructureManager manager() {
        if (!ManagedStructureManager.isLoaded(worldObj, managerPos)) return null;
        TileEntity tile = worldObj.getTileEntity(managerPos.posX, managerPos.posY, managerPos.posZ);
        return tile instanceof ManagedStructureManager ? (ManagedStructureManager) tile : null;
    }

    @Override public ITileEntityMultiBlockController getTarget(boolean checkValidity) {
        if (!isManaged()) return super.getTarget(checkValidity);
        ManagedStructureManager manager = manager();
        return manager == null ? null : manager.targetFor(this);
    }

    @Override public void setTarget(ITileEntityMultiBlockController target, int design, int mode) {
        if (!isManaged()) super.setTarget(target, design, mode);
    }

    @Override public boolean breakBlock() {return !isManaged() && super.breakBlock();}

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float x, float y, float z) {
        if (isManaged() && player != null && player.isSneaking() && player.getHeldItem() == null) {
            if (worldObj.isRemote) return true;
            ManagedStructureManager manager = manager();
            if (manager != null && manager.selectPortFromWorld(player, this)) return true;
        }
        return super.onBlockActivated3(player, side, x, y, z);
    }

    @Override public boolean removedByPlayer(World world, EntityPlayer player, boolean harvest) {
        return !isManaged() && super.removedByPlayer(world, player, harvest);
    }

    @Override public boolean prepareToMove() {return !isManaged() && super.prepareToMove();}
    @Override public boolean setToAir() {return !isManaged() && super.setToAir();}
    @Override public boolean canEntityDestroy(Entity entity) {return !isManaged();}
    @Override public float getBlockHardness() {return isManaged() ? -1 : super.getBlockHardness();}
    @Override public float getPlayerRelativeBlockHardness(EntityPlayer player, float original) {
        return isManaged() ? 0 : super.getPlayerRelativeBlockHardness(player, original);
    }
    @Override public void onExploded(Explosion explosion) {setToAir();}
    @Override public ArrayListNoNulls<ItemStack> getDrops(int fortune, boolean silkTouch) {
        return isManaged() ? new ArrayListNoNulls<>() : super.getDrops(fortune, silkTouch);
    }

    @Override public NBTTagCompound getWailaNBT(TileEntity tile, NBTTagCompound tag) {
        return isManaged() && getTarget(false) == null ? tag : super.getWailaNBT(tile, tag);
    }

    @Override public List<String> getWailaBody(List<String> lines, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        // GT's Waila implementation rewrites mTargetPos from its client inspection packet.
        return isManaged() ? lines : super.getWailaBody(lines, accessor, config);
    }

    @Override public IPacket getClientDataPacket(boolean sendAll) {
        return getClientDataPacketByteArray(sendAll, (byte) UT.Code.getR(mRGBa),
                (byte) UT.Code.getG(mRGBa), (byte) UT.Code.getB(mRGBa), getVisualData(), (byte) (isManaged() ? 1 : 0));
    }

    @Override public boolean receiveDataByteArray(byte[] data, INetworkHandler network) {
        if (data.length > 4) clientManaged = data[4] != 0;
        return super.receiveDataByteArray(data, network);
    }

    @Override public void readFromNBT2(NBTTagCompound tag) {
        super.readFromNBT2(tag);
        owner = null;
        managerPos = null;
        paid = false;
        pending = false;
        if (!tag.hasKey(NBT_MANAGED, 10)) return;
        NBTTagCompound managed = tag.getCompoundTag(NBT_MANAGED);
        owner = new UUID(managed.getLong("most"), managed.getLong("least"));
        managerPos = new ChunkCoordinates(managed.getInteger("x"), managed.getInteger("y"), managed.getInteger("z"));
        paid = managed.getBoolean("paid");
        pending = managed.getBoolean("pending");
    }

    @Override public void writeToNBT2(NBTTagCompound tag) {
        super.writeToNBT2(tag);
        if (owner == null) return;
        NBTTagCompound managed = new NBTTagCompound();
        managed.setLong("most", owner.getMostSignificantBits());
        managed.setLong("least", owner.getLeastSignificantBits());
        managed.setInteger("x", managerPos.posX);
        managed.setInteger("y", managerPos.posY);
        managed.setInteger("z", managerPos.posZ);
        managed.setBoolean("paid", paid);
        if (pending) managed.setBoolean("pending", true);
        tag.setTag(NBT_MANAGED, managed);
    }

    @Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.managed.part";}
}
