package cn.kuzuanpa.ktfruaddon.client.gui;

import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.DysonNodeStation;
import gregapi.gui.ContainerCommon;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;

import java.util.concurrent.atomic.AtomicLong;

public final class ContainerCommonDysonNodeStation extends ContainerCommon {
    private static final AtomicLong TOKENS = new AtomicLong();
    private final long session = TOKENS.incrementAndGet();
    private final DysonNodeStation station;
    private long revisionSent = -1;

    public ContainerCommonDysonNodeStation(InventoryPlayer inventory, DysonNodeStation station, int id) {
        super(inventory, station, id, 0, 0);
        this.station = station;
    }

    @Override public boolean doesBindPlayerInventory() {return false;}
    @Override public int getStartIndex() {return 0;}
    @Override public int getSlotCount() {return 0;}
    @Override public int getShiftClickStartIndex() {return 0;}
    @Override public int getShiftClickSlotCount() {return 0;}

    @Override public boolean canInteractWith(EntityPlayer player) {
        return station != null && player == mInventoryPlayer.player && station.getWorldObj() == player.worldObj
                && super.canInteractWith(player) && player.getDistanceSq(station.xCoord + 0.5, station.yCoord + 0.5, station.zCoord + 0.5) <= 36
                && player.worldObj.blockExists(station.xCoord, station.yCoord, station.zCoord)
                && player.worldObj.getTileEntity(station.xCoord, station.yCoord, station.zCoord) == station;
    }

    @Override public void detectAndSendChanges() {
        super.detectAndSendChanges();
        EntityPlayer player = mInventoryPlayer.player;
        if (!(player instanceof EntityPlayerMP) || player.openContainer != this || !canInteractWith(player)) return;
        DysonProjects projects = DysonProjects.get();
        if (projects == null || !projects.isReady()) return;
        if (revisionSent == projects.revision(station.localStar()) && projects.clock() % 20 != 0) return;
        send((EntityPlayerMP) player, projects, DysonProjects.Result.OK, false);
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
        revisionSent = revision;
        DysonMonitorNetwork.snapshot(player, new DysonMonitorNetwork.Snapshot(windowId, session, star, revision,
                star >= 0 && station.allowed(projects, star, player.getUniqueID()), false, result, 0, reply, station.view(projects)));
    }
}
