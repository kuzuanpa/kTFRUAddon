package cn.kuzuanpa.ktfruaddon.client.gui;

import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.DysonLaunchStation;
import gregapi.gui.ContainerCommon;
import gregapi.gui.Slot_Normal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.concurrent.atomic.AtomicLong;

public final class ContainerCommonDysonLaunch extends ContainerCommon {
    private static final AtomicLong TOKENS = new AtomicLong();
    private final long session = TOKENS.incrementAndGet();
    private final DysonLaunchStation station;

    private long sentRevision = -1;
    private int sentStar = -2;

    public ContainerCommonDysonLaunch(InventoryPlayer inventory, DysonLaunchStation station, int id) {
        super(inventory, station, id, 0, 3);
        this.station = station;
    }

    @Override public int addSlots(InventoryPlayer inventory) {
        for (int i = 0; i < 3; i++) addSlotToContainer(new Slot_Normal(mTileEntity, i, 19 + i * 55, 34));
        return 146;
    }

    @Override public int getShiftClickSlotCount() {return 2;}
    @Override public int getSlotCount() {return 3;}

    @Override public boolean canInteractWith(EntityPlayer player) {
        return station != null && player == mInventoryPlayer.player && station.getWorldObj() == player.worldObj
                && super.canInteractWith(player) && player.worldObj.blockExists(station.xCoord, station.yCoord, station.zCoord)
                && player.worldObj.getTileEntity(station.xCoord, station.yCoord, station.zCoord) == station;
    }

    @Override public ItemStack slotClick(int index, int mouse, int mode, EntityPlayer player) {
        if (index >= 0 && index < 3 && station.locked()) return null;
        return super.slotClick(index, mouse, mode, player);
    }

    @Override public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (!(mInventoryPlayer.player instanceof EntityPlayerMP) || !canInteractWith(mInventoryPlayer.player)) return;
        EntityPlayerMP player = (EntityPlayerMP) mInventoryPlayer.player;
        if (player.openContainer != this || !DysonMonitorNetwork.isAvailable()) return;
        DysonProjects projects = DysonProjects.get();
        if (projects != null && projects.isReady()) send(player, projects, DysonProjects.Result.OK, false);
    }

    public void handle(EntityPlayerMP player, DysonMonitorNetwork.Request request) {
        if (request.session != session || request.operation == null || !canInteractWith(player)) return;
        DysonProjects projects = DysonProjects.get();
        if (projects == null || !projects.isReady()) return;
        send(player, projects, station.handle(player, projects, request), true);
    }

    private void send(EntityPlayerMP player, DysonProjects projects, DysonProjects.Result result, boolean reply) {
        int star = station.localStar();
        long revision = projects.revision(star);
        if (!reply && sentRevision == revision && sentStar == star && projects.clock() % 10 != 0) return;
        NBTTagCompound view = station.view(projects);
        boolean allowed = star >= 0 && projects.canLaunch(star, player.getUniqueID());
        sentRevision = revision;
        sentStar = star;
        DysonMonitorNetwork.snapshot(player, new DysonMonitorNetwork.Snapshot(windowId, session, star, revision, allowed,
                false, result, 0, reply, view));
    }
}
