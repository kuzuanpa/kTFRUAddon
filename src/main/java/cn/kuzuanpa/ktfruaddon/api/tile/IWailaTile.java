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
 */

package cn.kuzuanpa.ktfruaddon.api.tile;

import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatusReport;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.fluid.FluidTankGT;
import gregapi.tileentity.data.ITileEntityProgress;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.energy.ITileEntityEnergyDataCapacitor;
import gregapi.tileentity.machines.*;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static gregapi.data.CS.NBT_TANK;

public interface IWailaTile {
    /**
     * Modify the Stack of waila displaying
     **/
    public default ItemStack getWailaStack(IWailaDataAccessor accessor, IWailaConfigHandler config) {
        return null;
    }

    /**
     * Modify the Head info, default is the Stack name, super call is required if you used getWailaInfos().
     **/
    public default List<String> getWailaHead(List<String> currentTip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        getWailaProviders().forEach(info-> info.getWailaHead(currentTip,accessor,config));
        return currentTip;
    }

    /**
     * Modify the body info, default empty, super call is required if you used getWailaInfos().
     **/
    public default List<String> getWailaBody(List<String> currentTip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        getWailaProviders().forEach(info-> info.getWailaBody(currentTip,accessor,config));
        return currentTip;
    }

    /**
     * Modify the tail info, default the mod name, super call is required if you used getWailaInfos().
     **/
    public default List<String> getWailaTail(List<String> currentTip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        getWailaProviders().forEach(info-> info.getWailaTail(currentTip,accessor,config));
        return currentTip;
    }

    /**
     * Modify the NBT you need to sync, default empty, super call is required if you used getWailaInfos().
     **/
    public default NBTTagCompound getWailaNBT(TileEntity te, NBTTagCompound aNBT) {
        getWailaProviders().forEach(info-> info.getWailaNBT(te,aNBT));
        return aNBT;
    }

    /**
     * the simplified infos, return an instance of IWailaInfoProvider below and show that infos.
     **/
    @Deprecated
    public default IWailaTile.IWailaInfoProvider[] getWailaInfos(){
        return new IWailaInfoProvider[0];
    }

    /**
     * the simplified infos, return an instance of IWailaInfoProvider below and show that infos.
     **/
    public default List<IWailaInfoProvider> getWailaInfos(List<IWailaInfoProvider> current){
        return Arrays.asList(getWailaInfos());
    }
    /** Compose common machine information even when an older machine overrides the provider list. */
    default List<IWailaInfoProvider> getWailaProviders() {
        List<IWailaInfoProvider> providers = new ArrayList<>(getWailaInfos(new ArrayList<>()));
        if (this instanceof IMachineStatus) {
            if (!providers.contains(instanceInfoState)) providers.add(0, instanceInfoState);
            if (!providers.contains(MachineStatusReport.WAILA_PROVIDER)) providers.add(1, MachineStatusReport.WAILA_PROVIDER);
            if (this instanceof ITileEntityEnergy && !providers.contains(instanceInfoEnergyIORange) && !providers.contains(instanceInfoEnergyIORec)) providers.add(instanceInfoEnergyIORange);
            if (!providers.contains(instanceInfoMachineResources)) providers.add(instanceInfoMachineResources);
        }
        for (int i = 0; i < providers.size(); i++) if (providers.get(i) instanceof InfoTank)
            ((InfoTank)providers.get(i)).nbtKey = "ktfru.info.tanks." + i;
        return providers;
    }

    /** Server-sampled progress and stored resources. Never read live server counters from the client TE. */
    IWailaInfoProvider instanceInfoMachineResources = new IWailaInfoProvider() {
        @Override public NBTTagCompound getWailaNBT(TileEntity tile, NBTTagCompound nbt) {
            nbt.removeTag("ktfru.info.progress");
            nbt.removeTag("ktfru.info.progress.max");
            nbt.setInteger("ktfru.info.energy.count", 0);
            if (tile instanceof ITileEntityProgress) {
                ITileEntityProgress progress = (ITileEntityProgress)tile;
                long max = progress.getProgressMax((byte)6);
                long value = progress.getProgressValue((byte)6);
                boolean energyGauge = false;
                if (tile instanceof ITileEntityEnergyDataCapacitor) {
                    ITileEntityEnergyDataCapacitor energy = (ITileEntityEnergyDataCapacitor)tile;
                    for (TagData type : energy.getEnergyCapacitorTypes((byte)6))
                        if (value == energy.getEnergyStored(type, (byte)6) && max == energy.getEnergyCapacity(type, (byte)6)) energyGauge = true;
                }
                if (!energyGauge && max > 0 && (value > 0 || max > 1 && tile instanceof ITileEntityRunningActively && ((ITileEntityRunningActively)tile).getStateRunningActively())) {
                    nbt.setLong("ktfru.info.progress", value);
                    nbt.setLong("ktfru.info.progress.max", max);
                }
            }
            if (tile instanceof ITileEntityEnergyDataCapacitor) {
                ITileEntityEnergyDataCapacitor energy = (ITileEntityEnergyDataCapacitor)tile;
                int i = 0;
                for (TagData type : energy.getEnergyCapacitorTypes((byte)6)) {
                    nbt.setString("ktfru.info.energy.type." + i, type.mName);
                    nbt.setLong("ktfru.info.energy.stored." + i, energy.getEnergyStored(type, (byte)6));
                    nbt.setLong("ktfru.info.energy.capacity." + i, energy.getEnergyCapacity(type, (byte)6));
                    i++;
                }
                nbt.setInteger("ktfru.info.energy.count", i);
            }
            return nbt;
        }
        @Override public List<String> getWailaBody(List<String> tip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
            NBTTagCompound nbt = accessor.getNBTData();
            // GT recipe machines already supply their own progress line.
            if (nbt.hasKey("ktfru.info.progress.max") && !nbt.hasKey("gt.waila.progress")) {
                tip.add(LH.get(LH.PROGRESS) + " " + nbt.getLong("ktfru.info.progress") + "/" + nbt.getLong("ktfru.info.progress.max"));
            }
            for (int i = 0; i < nbt.getInteger("ktfru.info.energy.count"); i++) {
                TagData type = TagData.createTagData(nbt.getString("ktfru.info.energy.type." + i));
                addEnergyAmountDesc(tip, LH.get(LH.ENERGY_CONTAINED) + " ", type, nbt.getLong("ktfru.info.energy.stored." + i),
                        " / " + nbt.getLong("ktfru.info.energy.capacity." + i) + type.getLocalisedChatNameShort());
            }
            return tip;
        }
    };

    public static List<String> addTankDesc(List<String> current, String prefix, FluidTankGT mTank, String suffix) {
        if (mTank == null || mTank.isEmpty()) return current;
        current.add(prefix + LH.Chat.WHITE + mTank.getFluid().amount + "/" + mTank.getCapacity() + LH.Chat.CYAN + " L " + LH.Chat.WHITE + mTank.getFluid().getLocalizedName() + suffix);
        return current;
    }


    public static List<String> addFluidStackDesc(List<String> current, String prefix, FluidStack stack, String suffix) {
        if (stack == null || stack.amount <= 0) return current;
        current.add(prefix + LH.Chat.WHITE + stack.amount + LH.Chat.CYAN + " L " + LH.Chat.WHITE + stack.getLocalizedName() + suffix);
        return current;
    }

    public static List<String> addEnergyFlowDesc(List<String> current, String prefix, TagData energyType, long voltage, long ampere, String suffix) {
        return addEnergyFlowDesc(current, prefix, energyType, voltage, voltage, ampere, suffix);
    }

    /** Show the current multiplier only for multiple packets per tick. */
    public static List<String> addEnergyFlowDesc(List<String> current, String prefix, TagData energyType, long voltageMin, long voltageMax, long ampere, String suffix) {
        String content = energyFlowText(prefix, energyType, voltageMin, voltageMax, ampere);
        for (int i = 0; i < current.size(); i++) {
            String line = current.get(i);
            if (line == null || !line.startsWith(content)) continue;
            if (!line.endsWith(suffix)) current.set(i, line + suffix);
            return current;
        }
        current.add(content + suffix);
        return current;
    }

    static String energyFlowText(String prefix, TagData type, long min, long max, long maxAmpere) {
        String voltage = min == max ? Long.toString(min) : min + " - " + max;
        return prefix + LH.Chat.WHITE + voltage + type.getLocalisedChatNameShort() + LH.Chat.WHITE + "/A"
                + (maxAmpere > 1 ? " * max " + LH.Chat.CYAN + maxAmpere + "A/t" : "") + LH.Chat.WHITE;
    }

    static void addEnergyLimit(List<String> tips, boolean output, TagData type, long min, long max, long maxAmpere) {
        String prefix = output ? LH.Chat.RED + LH.get(LH.ENERGY_OUTPUT) : LH.Chat.GREEN + LH.get(LH.ENERGY_INPUT);
        tips.add(energyFlowText(prefix + ": ", type, min, max, maxAmpere));
    }

    public static List<String> addEnergyAmountDesc(List<String> current, String prefix, TagData energyType, long amount, String suffix) {
        current.add(prefix + LH.Chat.WHITE + amount + energyType.getLocalisedChatNameShort() + LH.Chat.WHITE + suffix);
        return current;
    }

    public interface IWailaInfoProvider extends IWailaTile {
        public default IWailaInfoProvider[] asArray(){
            return new IWailaInfoProvider[]{this};
        }
    }

    /**display state infos, using method: ITileEntitySwitchableOnOff.getStateOnOff(), ITileEntityRunningPossible.getStateRunningPossible(), ITileEntityRunningPassively.getStateRunningPassively(), ITileEntityRunningActively.getStateRunningActively()**/
    public static final InfoState instanceInfoState = new InfoState();
    public class InfoState implements IWailaInfoProvider {
        public static final byte STATE_NOT_POSSIBLE=0, STATE_STOPPED_FORCE = 1, STATE_STOPPED = 2, STATE_READY = 3, STATE_PASSIVE = 4, STATE_ACTIVE = 5, STATE_POWER_SAVING = 6;

        public byte getState(TileEntity te){
            if (te instanceof ITileEntitySwitchableOnOff && !((ITileEntitySwitchableOnOff) te).getStateOnOff()) return STATE_STOPPED_FORCE;

            if (te instanceof ITileEntityRunningPossible) {
                byte state = STATE_STOPPED;
                if(((ITileEntityRunningPossible) te).getStateRunningPossible())state = STATE_READY;
                if (te instanceof ITileEntityRunningPassively && ((ITileEntityRunningPassively) te).getStateRunningPassively()) state = STATE_PASSIVE;
                if (te instanceof ITileEntityRunningActively && ((ITileEntityRunningActively) te).getStateRunningActively()) state = STATE_ACTIVE;
                if (te instanceof ITileEntityRunningPowerSaving && ((ITileEntityRunningPowerSaving) te).getStateRunningPowerSaving()) state = STATE_POWER_SAVING;
                return state;
            }
            return STATE_NOT_POSSIBLE;
        }
        public NBTTagCompound getWailaNBT(TileEntity te, NBTTagCompound aNBT) {
            aNBT.setByte("gt.waila.state", getState(te));
            return aNBT;
        }

        public List<String> getWailaBody(List<String> currentTip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
            if(!accessor.getNBTData().hasKey("gt.waila.state"))return currentTip;
            byte state = accessor.getNBTData().getByte("gt.waila.state");
            if (state == STATE_STOPPED_FORCE)     currentTip.add(LH.get(LH.STATE) + " " + LH.Chat.YELLOW + LH.get(LH.STATE_STOPPED_FORCE));
            else if (state == STATE_ACTIVE)       currentTip.add(LH.get(LH.STATE) + " " + LH.Chat.GREEN + LH.get(LH.STATE_ACTIVE));
            else if (state == STATE_PASSIVE)      currentTip.add(LH.get(LH.STATE) + " " + LH.Chat.BLUE + LH.get(LH.STATE_PASSIVE));
            else if (state == STATE_READY)        currentTip.add(LH.get(LH.STATE) + " " + LH.Chat.RED + LH.get(LH.STATE_STOPPED) + LH.Chat.WHITE + " | " + LH.Chat.GREEN + LH.get(LH.STATE_READY));
            else if (state == STATE_STOPPED)      currentTip.add(LH.get(LH.STATE) + " " + LH.Chat.RED + LH.get(LH.STATE_STOPPED));
            else if (state == STATE_POWER_SAVING) currentTip.add(LH.get(LH.STATE) + " " + LH.Chat.CYAN + LH.get(LH.STATE_POWER_SAVING));
            return currentTip;
        }
    }
    /**display energy IO infos in range, using ITileEntityEnergy, uses the packet size when no amperage is available **/
    public static final InfoEnergyIORange instanceInfoEnergyIORange = new InfoEnergyIORange();
    public class InfoEnergyIORange implements IWailaInfoProvider {
        @Override public NBTTagCompound getWailaNBT(TileEntity tile, NBTTagCompound nbt) {
            return writeEnergyRanges(tile, nbt, "ktfru.info.energy.ranges", false);
        }
        @Override public List<String> getWailaBody(List<String> tip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
            return addEnergyRanges(tip, accessor.getNBTData(), "ktfru.info.energy.ranges");
        }
    }
    /** Recommended packet sizes, sampled on the server just like the range provider. */
    InfoEnergyIORec instanceInfoEnergyIORec = new InfoEnergyIORec();
    public class InfoEnergyIORec implements IWailaInfoProvider {
        @Override public NBTTagCompound getWailaNBT(TileEntity tile, NBTTagCompound nbt) {
            return writeEnergyRanges(tile, nbt, "ktfru.info.energy.recommended", true);
        }
        @Override public List<String> getWailaBody(List<String> tip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
            return addEnergyRanges(tip, accessor.getNBTData(), "ktfru.info.energy.recommended");
        }
    }

    static NBTTagCompound writeEnergyRanges(TileEntity tile, NBTTagCompound nbt, String key, boolean recommended) {
        NBTTagList ranges = new NBTTagList();
        if (tile instanceof ITileEntityEnergy) {
            ITileEntityEnergy energy = (ITileEntityEnergy)tile;
            for (byte side = 0; side < 6; side++) for (TagData type : energy.getEnergyTypes(side)) {
                if (type == TD.Energy.TU) continue;
                for (int direction = 0; direction < 2; direction++) {
                    boolean output = direction == 1;
                    if (output ? !energy.isEnergyEmittingTo(type, side, true) : !energy.isEnergyAcceptingFrom(type, side, true)) continue;
                    long min = output ? energy.getEnergySizeOutputMin(type, side) : energy.getEnergySizeInputMin(type, side);
                    long max = output ? energy.getEnergySizeOutputMax(type, side) : energy.getEnergySizeInputMax(type, side);
                    if (recommended) min = max = output ? energy.getEnergySizeOutputRecommended(type, side) : energy.getEnergySizeInputRecommended(type, side);
                    if (min == 0 && max == 0) continue;
                    NBTTagCompound range = new NBTTagCompound();
                    range.setString("type", type.mName);
                    range.setBoolean("output", output);
                    range.setLong("min", min);
                    range.setLong("max", max);
                    if (!output && !recommended && max > 0 && tile instanceof MultiTileEntityBasicMachine) {
                        MultiTileEntityBasicMachine machine = (MultiTileEntityBasicMachine)tile;
                        if (machine.mEnergyTypeAccepted == type && machine.mInputMax > max)
                            range.setLong("amps", 1 + (machine.mInputMax - 1) / max);
                    }
                    ranges.appendTag(range);
                }
            }
        }
        nbt.setTag(key, ranges);
        return nbt;
    }

    static List<String> addEnergyRanges(List<String> tip, NBTTagCompound nbt, String key) {
        NBTTagList ranges = nbt.getTagList(key, 10);
        for (int i = 0; i < ranges.tagCount(); i++) {
            NBTTagCompound range = ranges.getCompoundTagAt(i);
            String prefix = LH.get(range.getBoolean("output") ? LH.ENERGY_OUTPUT : LH.ENERGY_INPUT) + " ";
            TagData type = TagData.createTagData(range.getString("type"));
            long min = range.getLong("min"), max = range.getLong("max");
            addEnergyFlowDesc(tip, prefix, type, min, max, range.getLong("amps"), "");
        }
        return tip;
    }

    public class InfoTank implements IWailaInfoProvider {
        public FluidTankGT[] tanks;
        private String nbtKey;
        public String prefix;
        public String suffix;
        public InfoTank(String prefix, String suffix, FluidTankGT... tanks){
            this.prefix = prefix;
            this.suffix = suffix;
            this.tanks = tanks;
            this.nbtKey = prefix + suffix + NBT_TANK;
        }

        @Override
        public NBTTagCompound getWailaNBT(TileEntity te, NBTTagCompound aNBT) {
            for (int i = 0; i < tanks.length; i++) {
                aNBT.setLong(nbtKey+".c."+i,tanks[i].capacity());
                tanks[i].writeToNBT(aNBT, nbtKey+"."+i);
            }
            return aNBT;
        }

        public List<String> getWailaBody(List<String> currentTip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
            for (int i = 0; i < tanks.length; i++) {
                tanks[i].setCapacity(accessor.getNBTData().getLong(nbtKey+".c."+i));
                tanks[i].readFromNBT(accessor.getNBTData(), nbtKey+"."+i);
            }

            for (FluidTankGT tank : tanks) {
                addTankDesc(currentTip, prefix, tank, suffix);
            }
            return currentTip;
        }
    }
}
