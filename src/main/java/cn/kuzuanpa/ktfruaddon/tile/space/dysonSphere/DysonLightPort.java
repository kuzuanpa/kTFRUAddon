package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.IIconContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import java.util.List;
import static gregapi.data.CS.SIDE_ANY;

/** Pulls only accepted whole LU packets from the core's shared production budget. No independent storage. */
public final class DysonLightPort extends DysonMachine {
    private static final long PACKET = 256, LIMIT = 131072;
    private long exportTick = -1, exported;
    private long room(DysonProjects projects) {return LIMIT - (exportTick == projects.clock() ? exported : 0);}
    private void record(DysonProjects projects, long amount) {if (exportTick != projects.clock()) {exportTick = projects.clock(); exported = 0;} exported += amount;}
    private static final IIconContainer FRONT = new Textures.BlockIcons.CustomIcon("machines/dyson/receiver");
    @Override protected IIconContainer frontTexture() {return FRONT;}
    @Override protected long capacity() {return 0;}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.space.dyson.lightport";}
    @Override public boolean canDrop(int slot) {return false;}

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float x, float y, float z) {
        if (!isServerSide() || MachineControl.onFishRightClick(this, player)) return true;
        DysonProjects projects = projects();
        if (projects != null) {
            DysonProjects.Result result = bind(player, projects, localStar(), projects.revision(localStar()), DysonResearch.OPERATIONS);
            player.addChatMessage(new ChatComponentTranslation("ktfru.dyson.result." + result.name().toLowerCase(java.util.Locale.ROOT)));
        }
        return true;
    }

    @Override public void onTick2(long timer, boolean server) {
        super.onTick2(timer, server);
        if (!server) return;
        running = ready = false;
        DysonProjects projects = projects();
        if (!getStateOnOff() || !authorized(projects, DysonResearch.OPERATIONS)) return;
        long packets = (long) projects.localLight(worldObj, xCoord, yCoord, zCoord, room(projects), false) / PACKET;
        ready = packets > 0;
        if (ready) {
            long accepted = projects.emitLocalLight(worldObj, xCoord, yCoord, zCoord, PACKET, packets,
                offered -> meter.emitEnergyToSide(TD.Energy.LU, mFacing, PACKET, offered, this));
            record(projects, accepted * PACKET);
            running = accepted > 0;
        }
    }

    @Override public long doExtract(TagData type, byte side, long size, long amount, boolean commit) {
        if (!isEnergyEmittingTo(type, side, false) || size <= 0 || size > LIMIT || amount <= 0) return 0;
        DysonProjects projects = projects();
        double available = projects.localLight(worldObj, xCoord, yCoord, zCoord, room(projects), false);
        long accepted = Math.min(amount, (long) available / size);
        if (commit && accepted > 0) {
            projects.localLight(worldObj, xCoord, yCoord, zCoord, accepted * size, true);
            record(projects, accepted * size);
            meter.emitted(type, size, accepted);
        }
        return accepted;
    }

    @Override public long getEnergyOffered(TagData type, byte side, long size) {
        return isEnergyEmittingTo(type, side, false) ? (long) projects().localLight(worldObj, xCoord, yCoord, zCoord, room(projects()), false) : 0;
    }
    @Override public boolean isEnergyType(TagData type, byte side, boolean emitting) {return emitting && type == TD.Energy.LU;}
    @Override public boolean isEnergyEmittingTo(TagData type, byte side, boolean theoretical) {
        return isEnergyType(type, side, true) && (side == mFacing || side == SIDE_ANY)
                && (theoretical || getStateOnOff() && authorized(projects(), DysonResearch.OPERATIONS));
    }
    @Override public long getEnergySizeOutputMin(TagData type, byte side) {return 1;}
    @Override public long getEnergySizeOutputRecommended(TagData type, byte side) {return PACKET;}
    @Override public long getEnergySizeOutputMax(TagData type, byte side) {return LIMIT;}
    @Override public java.util.Collection<TagData> getEnergyTypes(byte side) {return TD.Energy.LU.AS_LIST;}
    @Override public void addToolTips(List<String> lines, ItemStack stack, boolean debug) {
        super.addToolTips(lines, stack, debug); lines.add(LH.get("ktfru.dyson.lightport.tooltip"));
    }
}
