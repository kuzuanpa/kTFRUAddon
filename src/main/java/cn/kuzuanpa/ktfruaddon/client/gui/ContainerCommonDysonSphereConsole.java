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
import cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.DysonSphereConsole;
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

public class ContainerCommonDysonSphereConsole extends ContainerCommon {
    private static final AtomicLong tokens = new AtomicLong();
    private final long session = tokens.incrementAndGet();
    private final EntityPlayer player;
    private final DysonSphereConsole console;
    private int selectedStar = -1;
    private int sentStar = -2;
    private long sentRevision = -1;
    private boolean sentPlan, sentRetire;
    private NBTTagCompound lastSnapshot;
    private long confirmation, confirmationRevision, confirmationExpiry;
    private DysonProjects.Operation confirmationAction;
    private int confirmationX, confirmationY;

    public ContainerCommonDysonSphereConsole(InventoryPlayer inventory, DysonSphereConsole console, int guiId) {
        super(inventory, console, guiId, 0, 0);
        this.console = console;
        player = inventory.player;
    }

    @Override public boolean doesBindPlayerInventory() {return false;}
    @Override public int getStartIndex() {return 0;}
    @Override public int getSlotCount() {return 0;}
    @Override public int getShiftClickStartIndex() {return 0;}
    @Override public int getShiftClickSlotCount() {return 0;}

    @Override public boolean canInteractWith(EntityPlayer candidate) {
        return candidate == player && console.getWorldObj() != null && candidate.worldObj == console.getWorldObj()
                && super.canInteractWith(candidate)
                && candidate.getDistanceSq(console.xCoord + 0.5, console.yCoord + 0.5, console.zCoord + 0.5) <= 36
                && console.getWorldObj().blockExists(console.xCoord, console.yCoord, console.zCoord)
                && console.getWorldObj().getTileEntity(console.xCoord, console.yCoord, console.zCoord) == console;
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
            int local = console.localStar();
            int available = dimensions.getStar(local) != null ? local : dimensions.getStarIds().stream().min(Integer::compare).orElse(-1);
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

        boolean service = false;
        switch (request.operation) {
            case BIND:
            case RESUME_ASSEMBLY:
            case TOGGLE_NODE:
                confirmation = 0;
                send(candidate, projects, console.handle(candidate, projects, request), true);
                return;
            case REPAIR:
            case CANCEL_REPAIR:
            case SET_PRIORITY:
            case ARM_RETIRE_NODE:
            case RETIRE_NODE:
                service = true;
                break;
            case CREATE:
            case SET_NODE:
            case CLEAR_NODE:
            case ARM_RETIRE:
            case RETIRE:
                break;
            default:
                send(candidate, projects, INVALID, true);
                return;
        }
        boolean confirmed = confirmation != 0 && request.operation == confirmationAction
                && request.x == confirmationX && request.y == confirmationY
                && confirmation == request.confirmation && confirmationRevision == request.revision
                && projects.clock() <= confirmationExpiry;
        confirmation = 0;
        DysonProjects.Result result;
        if (service) {
            if (selectedStar != console.localStar() || selectedStar != console.star()) result = NO_STAR;
            else if (!console.getStateOnOff() && (request.operation == REPAIR || request.operation == RETIRE_NODE)) result = BUSY;
            else result = projects.manageNode(selectedStar, candidate.getUniqueID(), console.stationId(),
                    IResearchDatabase.isResearchUnlockedAdjacent(console, DysonResearch.STRUCTURE)
                            && IResearchDatabase.isResearchUnlockedAdjacent(console, DysonResearch.OPERATIONS),
                    request.revision, request.operation, request.x, request.y, request.level, confirmed);
        } else {
            int requirement = request.operation == SET_NODE ? DysonResearch.nodeRequirement(request.type) : DysonResearch.STRUCTURE;
            boolean researched = requirement >= 0 && IResearchDatabase.isResearchUnlockedAdjacent(console, requirement);
            result = projects.edit(selectedStar, candidate.getUniqueID(), researched,
                    request.revision, request.operation, request.x, request.y, request.level, request.type, confirmed);
        }
        if ((request.operation == ARM_RETIRE || request.operation == ARM_RETIRE_NODE) && result == CONFIRM) {
            confirmation = tokens.incrementAndGet();
            confirmationAction = request.operation == ARM_RETIRE_NODE ? RETIRE_NODE : RETIRE;
            confirmationX = request.x;
            confirmationY = request.y;
            confirmationRevision = request.revision;
            confirmationExpiry = projects.clock() + (confirmationAction == RETIRE_NODE ? 600 : 200);
        }
        send(candidate, projects, result, true);
    }

    private void send(EntityPlayerMP candidate, DysonProjects projects, DysonProjects.Result result, boolean reply) {
        long revision = projects.revision(selectedStar);
        UUID id = candidate.getUniqueID();
        boolean researched = selectedStar != -1 && IResearchDatabase.isResearchUnlockedAdjacent(console, DysonResearch.STRUCTURE);
        boolean canPlan = researched && projects.canPlan(selectedStar, id);
        boolean canRetire = researched && projects.canRetire(selectedStar, id);
        boolean expired = confirmation != 0 && (confirmationRevision != revision || projects.clock() > confirmationExpiry || !canRetire);
        if (expired) confirmation = 0;
        NBTTagCompound snapshot = selectedStar == -1 ? new NBTTagCompound() : projects.snapshot(selectedStar);
        if (selectedStar != -1) {
            snapshot.setLong("sailLifetimeMillis", DysonProjects.sailLifetimeMillis());
            NBTTagCompound assembly = new NBTTagCompound();
            console.writeAssemblyStatus(projects, selectedStar, assembly);
            snapshot.setTag("assembly", assembly);
            if (confirmation != 0 && confirmationAction == RETIRE_NODE) {
                if (!assembly.getBoolean("bound") || !assembly.getBoolean("operations")) {
                    confirmation = 0;
                    expired = true;
                } else snapshot.setTag("retirement", projects.retirementView(selectedStar, confirmationX, confirmationY));
            }
        }
        snapshot.setInteger("maxNodeType", IResearchDatabase.isResearchUnlockedAdjacent(console, DysonResearch.RESIDENCE) ? 5 : IResearchDatabase.isResearchUnlockedAdjacent(console, DysonResearch.OPERATIONS) ? 3 : 0);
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
