package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.api.tile.IResearchDatabase;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerClientDysonNodeStation;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerCommonDysonNodeStation;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;

import java.util.UUID;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Result.*;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.readUuid;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.writeUuid;

public abstract class DysonNodeStation extends DysonMachine {
    protected UUID station;

    public abstract boolean isAssembly();
    @Override public ItemStack[] getDefaultInventory(NBTTagCompound tag) {return new ItemStack[0];}
    @Override public boolean canDrop(int slot) {return false;}
    public UUID stationId() {return station;}
    public boolean allowed(DysonProjects projects, int target, UUID player) {
        return isAssembly() ? projects.canPlan(target, player) : projects.canLaunch(target, player);
    }

    @Override public void readFromNBT2(NBTTagCompound tag) {
        super.readFromNBT2(tag);
        station = readUuid(tag, "dysonStation");
    }

    @Override public void writeToNBT2(NBTTagCompound tag) {
        super.writeToNBT2(tag);
        if (station != null) writeUuid(tag, "dysonStation", station);
    }

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float x, float y, float z) {
        if (!isServerSide() || MachineControl.onFishRightClick(this, player)) return true;
        if (DysonMonitorNetwork.isAvailable()) openGUI(player, side);
        else player.addChatMessage(new ChatComponentTranslation("ktfru.dyson.missing_ar"));
        return true;
    }

    @Override public Object getGUIServer2(int id, EntityPlayer player) {
        return new ContainerCommonDysonNodeStation(player.inventory, this, id);
    }

    @Override public Object getGUIClient2(int id, EntityPlayer player) {
        return new ContainerClientDysonNodeStation(player.inventory, this, id);
    }

    public DysonProjects.Result handle(EntityPlayerMP player, DysonProjects projects, DysonMonitorNetwork.Request request) {
        int target = localStar();
        UUID actor = player.getUniqueID();
        if (target < 0 || request.starId != target) return NO_STAR;
        if (request.revision != projects.revision(target)) return STALE;
        if (!allowed(projects, target, actor)) return NO_PERMISSION;
        if (!IResearchDatabase.isResearchUnlockedAdjacent(this, DysonResearch.STRUCTURE)) return NO_RESEARCH;
        if (request.operation == DysonProjects.Operation.BIND) {
            star = target;
            operator = actor;
            if (station == null) station = UUID.randomUUID();
            markDirty();
            return OK;
        }
        if (station == null || star != target) return NO_RESEARCH;
        if ((request.operation == DysonProjects.Operation.MAINTAIN || request.operation == DysonProjects.Operation.REPAIR)
                && !IResearchDatabase.isResearchUnlockedAdjacent(this, DysonResearch.OPERATIONS)) return NO_RESEARCH;
        switch (request.operation) {
            case MAINTAIN:
                if (isAssembly() && getStateOnOff()) return projects.maintain(star, request.x, request.y, actor, this::payService);
                break;
            case REPAIR:
                if (isAssembly() && getStateOnOff()) return projects.repair(star, request.x, request.y, actor, station);
                break;
            case RESUME_ASSEMBLY:
                if (!IResearchDatabase.isResearchUnlockedAdjacent(this, projects.assemblyRequirement(star))) return NO_RESEARCH;
                if (isAssembly()) return projects.resumeAssembly(star, actor, station);
                break;
            case TOGGLE_NODE:
                if (isAssembly()) return projects.toggleNode(star, request.x, request.y, actor);
                break;
            case DEPART:
                if (this instanceof DysonDockingStation && getStateOnOff()) {
                    return projects.depart(star, request.x, request.y, player, (DysonDockingStation) this);
                }
                break;
            default: break;
        }
        return INVALID;
    }

    protected boolean payService(UUID service) {return false;}

    protected int rotation() {
        switch (mFacing) {
            case 3: return 2;
            case 4: return 3;
            case 5: return 1;
            default: return 0;
        }
    }

    public NBTTagCompound view(DysonProjects projects) {
        int target = localStar();
        boolean bound = station != null && star == target;
        NBTTagCompound tag = projects.constructionView(target, isAssembly() && bound ? station : null);
        tag.setBoolean("bound", bound);
        tag.setBoolean("operations", IResearchDatabase.isResearchUnlockedAdjacent(this, DysonResearch.OPERATIONS));
        tag.setLong("energy", energy);
        return tag;
    }
}
