package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.IIconContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import java.util.List;

/** Powered core services can start from transported batteries or an ordinary GT grid. */
abstract class DysonPoweredService extends DysonMachine {
    static final long EU_PER_TICK = 32;
    private MachineStatus status;
    private static final IIconContainer FRONT = new Textures.BlockIcons.CustomIcon("machines/dyson/receiver");
    @Override protected IIconContainer frontTexture() {return FRONT;}
    @Override protected long capacity() {return 32768;}
    @Override public boolean canDrop(int slot) {return false;}
    protected abstract boolean service(DysonProjects projects);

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
        ready = running = false; status = null;
        if (!getStateOnOff()) return;
        DysonProjects projects = projects();
        if (!authorized(projects, DysonResearch.OPERATIONS)) {status = MachineStatus.CUSTOM; return;}
        if (energy < EU_PER_TICK) {ready = true; status = MachineStatus.ENERGY_SHORTAGE; return;}
        running = service(projects); ready = running;
        if (running) {energy -= EU_PER_TICK; markDirty();}
    }
    @Override public MachineStatus getStatusOverride() {return getStateOnOff() ? status : null;}
    @Override public String getStatusDetail() {return status == MachineStatus.CUSTOM ? LH.get("ktfru.dyson.service.blocked") : null;}
    @Override public boolean isEnergyType(TagData type, byte side, boolean emitting) {return !emitting && type == TD.Energy.EU;}
    @Override public boolean isEnergyAcceptingFrom(TagData type, byte side, boolean theoretical) {return isEnergyType(type, side, false) && (theoretical || energy < capacity());}
    @Override public long getEnergySizeInputMin(TagData type, byte side) {return 1;}
    @Override public long getEnergySizeInputRecommended(TagData type, byte side) {return 128;}
    @Override public long getEnergySizeInputMax(TagData type, byte side) {return 2048;}
    @Override public long doInject(TagData type, byte side, long size, long amount, boolean commit) {
        if (!isEnergyAcceptingFrom(type, side, false) || size <= 0 || size > 2048 || amount <= 0) return 0;
        long accepted = Math.min(amount, (capacity() - energy) / size);
        if (commit && accepted > 0) {energy += size * accepted; meter.received(type, size, accepted); markDirty();}
        return accepted;
    }
    @Override public NBTTagCompound getWailaNBT(TileEntity tile, NBTTagCompound tag) {
        super.getWailaNBT(tile, tag);
        DysonProjects projects = projects();
        if (projects != null) tag.setTag("dysonThermal", projects.thermalView(worldObj, xCoord, yCoord, zCoord));
        return tag;
    }
    @Override public List<String> getWailaBody(List<String> tips, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        super.getWailaBody(tips, accessor, config);
        NBTTagCompound thermal = accessor.getNBTData().getCompoundTag("dysonThermal");
        if (thermal.hasKey("temperature")) tips.add(String.format(LH.get("ktfru.dyson.thermal.temperature"), thermal.getDouble("temperature")));
        return tips;
    }
    @Override public void addToolTips(List<String> lines, ItemStack stack, boolean debug) {
        super.addToolTips(lines, stack, debug); lines.add(LH.get("ktfru.dyson.service.tooltip"));
    }
}
