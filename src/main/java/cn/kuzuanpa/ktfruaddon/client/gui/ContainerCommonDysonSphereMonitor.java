/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.

 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 *
 */


package cn.kuzuanpa.ktfruaddon.client.gui;

import cn.kuzuanpa.ktfruaddon.api.tile.IResearchDatabase;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.dysonSphereMonitor;
import gregapi.gui.ContainerCommon;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.nbt.NBTTagCompound;
import zmaster587.advancedRocketry.dimension.DimensionManager;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Operation.*;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Result.*;

public class ContainerCommonDysonSphereMonitor extends ContainerCommon {
    private static final AtomicLong tokens = new AtomicLong();
    private final long session = tokens.incrementAndGet();
    private final EntityPlayer player;
    private final dysonSphereMonitor monitor;
    private int selectedStar = -1;
    private int sentStar = -2;
    private long sentRevision = -1;
    private boolean sentPlan, sentRetire;
    private NBTTagCompound lastSnapshot;
    private long confirmation, confirmationRevision, confirmationExpiry;

    public ContainerCommonDysonSphereMonitor(InventoryPlayer inventory, dysonSphereMonitor monitor, int guiId) {
        super(inventory, monitor, guiId, 0, 0);
        this.monitor = monitor;
        player = inventory.player;
    }

    @Override public boolean doesBindPlayerInventory() {return false;}
    @Override public int getStartIndex() {return 0;}
    @Override public int getSlotCount() {return 0;}
    @Override public int getShiftClickStartIndex() {return 0;}
    @Override public int getShiftClickSlotCount() {return 0;}

    @Override public boolean canInteractWith(EntityPlayer candidate) {
        return candidate == player && monitor.getWorldObj() != null && candidate.worldObj == monitor.getWorldObj()
                && super.canInteractWith(candidate)
                && monitor.getWorldObj().blockExists(monitor.xCoord, monitor.yCoord, monitor.zCoord)
                && monitor.getWorldObj().getTileEntity(monitor.xCoord, monitor.yCoord, monitor.zCoord) == monitor;
    }

    private boolean live(EntityPlayerMP candidate) {
        return candidate.openContainer == this && canInteractWith(candidate);
    }

    @Override public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (!(player instanceof EntityPlayerMP) || !live((EntityPlayerMP) player)) return;
        DysonProjects projects = DysonProjects.get();
        if (projects == null || !projects.isReady()) return;
        DimensionManager dimensions = DimensionManager.getInstance();
        if (dimensions.getStar(selectedStar) == null) {
            int available = dimensions.getStarIds().stream().min(Integer::compare).orElse(-1);
            if (available != selectedStar) confirmation = 0;
            selectedStar = available;
        }
        if (sentStar == selectedStar && sentRevision == projects.revision(selectedStar) && projects.clock() % 10 != 0) return;
        send((EntityPlayerMP) player, projects, OK, false);
    }

    public void handle(EntityPlayerMP candidate, DysonMonitorNetwork.Request request) {
        if (request.session != session || request.operation == null || !live(candidate)) return;
        DysonProjects projects = DysonProjects.get();
        if (projects == null || !projects.isReady()) return;
        if (DimensionManager.getInstance().getStar(request.starId) == null) {
            send(candidate, projects, NO_STAR, true);
            return;
        }
        if (request.operation == SELECT) {
            selectedStar = request.starId;
            confirmation = 0;
            send(candidate, projects, OK, true);
            return;
        }
        if (request.starId != selectedStar) {
            send(candidate, projects, STALE, true);
            return;
        }

        if (request.operation.ordinal() >= BIND.ordinal()) {
            send(candidate, projects, INVALID, true);
            return;
        }
        boolean confirmed = request.operation == RETIRE && confirmation != 0
                && confirmation == request.confirmation && confirmationRevision == request.revision
                && projects.clock() <= confirmationExpiry;
        confirmation = 0;
        int requirement = request.operation == SET_NODE ? DysonResearch.nodeRequirement(request.type) : DysonResearch.STRUCTURE;
        boolean researched = requirement >= 0 && IResearchDatabase.isResearchUnlockedAdjacent(monitor, requirement);
        DysonProjects.Result result = projects.edit(selectedStar, candidate.getUniqueID(), researched,
                request.revision, request.operation, request.x, request.y, request.level, request.type, confirmed);
        if (request.operation == ARM_RETIRE && result == CONFIRM) {
            confirmation = tokens.incrementAndGet();
            confirmationRevision = request.revision;
            confirmationExpiry = projects.clock() + 200;
        }
        send(candidate, projects, result, true);
    }

    private void send(EntityPlayerMP candidate, DysonProjects projects, DysonProjects.Result result, boolean reply) {
        long revision = projects.revision(selectedStar);
        UUID id = candidate.getUniqueID();
        boolean researched = selectedStar != -1 && IResearchDatabase.isResearchUnlockedAdjacent(monitor, DysonResearch.STRUCTURE);
        boolean canPlan = researched && projects.canPlan(selectedStar, id);
        boolean canRetire = researched && projects.canRetire(selectedStar, id);
        boolean expired = confirmation != 0 && (confirmationRevision != revision || projects.clock() > confirmationExpiry || !canRetire);
        if (expired) confirmation = 0;
        NBTTagCompound snapshot = selectedStar == -1 ? new NBTTagCompound() : projects.snapshot(selectedStar);
        snapshot.setInteger("maxNodeType", IResearchDatabase.isResearchUnlockedAdjacent(monitor, DysonResearch.RESIDENCE) ? 5 : IResearchDatabase.isResearchUnlockedAdjacent(monitor, DysonResearch.OPERATIONS) ? 3 : 0);
        if (!reply && !expired && sentStar == selectedStar && sentRevision == revision && sentPlan == canPlan
                && sentRetire == canRetire && snapshot.equals(lastSnapshot)) return;
        lastSnapshot = snapshot;

        sentStar = selectedStar;
        sentRevision = revision;
        sentPlan = canPlan;
        sentRetire = canRetire;
        DysonMonitorNetwork.snapshot(candidate, new DysonMonitorNetwork.Snapshot(windowId, session, selectedStar, revision,
                canPlan, canRetire, result, confirmation, reply, snapshot));
    }
}
