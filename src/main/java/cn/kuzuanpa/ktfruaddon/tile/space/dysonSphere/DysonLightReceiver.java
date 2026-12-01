package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonConversion;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.IIconContainer;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;

import java.util.List;
import java.util.Locale;

import static gregapi.data.CS.SIDE_ANY;

public final class DysonLightReceiver extends DysonMachine {
    private static final long PACKET = 2048, OUTPUT_PACKETS = 4;
    private double light, waste;
    private final DysonConversion conversion = new DysonConversion();
    private long generated, emitted;
    private MachineStatus status;

    private static final IIconContainer FRONT = new Textures.BlockIcons.CustomIcon("machines/dyson/receiver");
    @Override protected IIconContainer frontTexture() {return FRONT;}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.space.dyson.receiver";}
    @Override public boolean canDrop(int slot) {return false;}

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float x, float y, float z) {
        if (!isServerSide() || MachineControl.onFishRightClick(this, player)) return true;
        DysonProjects projects = projects();
        if (projects == null || !projects.isReady()) {
            player.addChatMessage(new ChatComponentTranslation("ktfru.dyson.missing_ar"));
            return true;
        }
        if (operator == null || player.isSneaking()) {
            int target = localStar();
            DysonProjects.Result result = bind(player, projects, target, projects.revision(target), DysonResearch.CLOUD);
            player.addChatMessage(new ChatComponentTranslation(result == DysonProjects.Result.OK ? "ktfru.dyson.receiver.bound"
                    : "ktfru.dyson.result." + result.name().toLowerCase(Locale.ROOT), star));
        } else {
            player.addChatMessage(new ChatComponentTranslation("ktfru.dyson.receiver.energy", star, display(light), generated, emitted, display(waste)));
        }
        return true;
    }

    @Override public void onTick2(long timer, boolean server) {
        super.onTick2(timer, server);
        if (!server) return;
        light = waste = 0;
        generated = emitted = 0;
        running = ready = false;
        status = null;
        if (!getStateOnOff()) return;

        DysonProjects projects = projects();
        if (!authorized(projects, DysonResearch.CLOUD)) {
            status = MachineStatus.CUSTOM;
            return;
        }
        ready = true;
        if (energy >= PACKET) {
            emitted = PACKET * meter.emitEnergyToSide(TD.Energy.EU, mFacing, PACKET, Math.min(OUTPUT_PACKETS, energy / PACKET), this);
            energy -= emitted;
        }
        double efficiency = DysonProjects.conversionEfficiency();
        double room = capacity() - energy - conversion.remainder();
        int distance = orbitalDistance();
        if (room > 0) {
            double limit = projects.conversionLimit(worldObj, xCoord, yCoord, zCoord, Math.min(DysonProjects.receiverLightLimit(distance), room / efficiency), false);
            light = projects.takeLight(star, distance, limit);
        }
        if (light > 0) {
            generated = conversion.convert(light);
            projects.recordConversion(star, worldObj, xCoord, yCoord, zCoord, light, generated);
            waste = light * (1 - efficiency);
            energy += generated;
        }
        if (emitted > 0 && light > 0) projects.recordSurvey(star, light, emitted);
        running = light > 0 || emitted > 0;
        if (running) markDirty();
        else status = room <= 0 ? MachineStatus.OUTPUT_BLOCKED_ENERGY : MachineStatus.NO_RECIPE;
    }

    @Override public void readFromNBT2(NBTTagCompound tag) {
        super.readFromNBT2(tag);
        conversion.load(tag);
    }

    @Override public void writeToNBT2(NBTTagCompound tag) {
        super.writeToNBT2(tag);
        conversion.save(tag);
    }

    @Override public NBTTagCompound getWailaNBT(TileEntity te, NBTTagCompound tag) {
        super.getWailaNBT(te, tag);
        tag.setDouble("dysonLight", light);
        tag.setDouble("dysonWaste", waste);
        tag.setLong("dysonGenerated", generated);
        tag.setLong("dysonEmitted", emitted);
        return tag;
    }

    @Override public List<String> getWailaBody(List<String> tips, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        super.getWailaBody(tips, accessor, config);
        NBTTagCompound tag = accessor.getNBTData();
        if (tag.getInteger("dysonStar") >= 0 && (tag.getDouble("dysonLight") > 0 || tag.getLong("dysonEmitted") > 0)) {
            tips.add(String.format(LH.get("ktfru.dyson.receiver.energy"), tag.getInteger("dysonStar"), display(tag.getDouble("dysonLight")),
                    tag.getLong("dysonGenerated"), tag.getLong("dysonEmitted"), display(tag.getDouble("dysonWaste"))));
        }
        return tips;
    }

    private static String display(double number) {return String.format(Locale.ROOT, "%.2f", number);}

    @Override public MachineStatus getStatusOverride() {return getStateOnOff() ? status : null;}
    @Override public String getStatusDetail() {return status == MachineStatus.CUSTOM ? LH.get("ktfru.dyson.receiver.unbound") : null;}
    @Override protected long capacity() {return 32768;}
    @Override public boolean isEnergyType(TagData type, byte side, boolean emitting) {return emitting && type == TD.Energy.EU;}
    @Override public boolean isEnergyEmittingTo(TagData type, byte side, boolean theoretical) {
        return (side == mFacing || side == SIDE_ANY) && isEnergyType(type, side, true) && (theoretical || getStateOnOff() && energy >= PACKET);
    }
    @Override public long getEnergyOffered(TagData type, byte side, long size) {
        return isEnergyEmittingTo(type, side, false) ? Math.min(energy, PACKET * OUTPUT_PACKETS) : 0;
    }
    @Override public long getEnergySizeOutputMin(TagData type, byte side) {return PACKET;}
    @Override public long getEnergySizeOutputRecommended(TagData type, byte side) {return PACKET;}
    @Override public long getEnergySizeOutputMax(TagData type, byte side) {return PACKET;}
    @Override public void addToolTips(List<String> lines, ItemStack stack, boolean debug) {
        super.addToolTips(lines, stack, debug);
        lines.add(String.format(LH.get("ktfru.dyson.receiver.tooltip"), DysonProjects.receiverLightLimit(100), PACKET));
    }
}
