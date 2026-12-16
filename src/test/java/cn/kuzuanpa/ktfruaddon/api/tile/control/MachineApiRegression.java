package cn.kuzuanpa.ktfruaddon.api.tile.control;

import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatusReport;
import gregapi.code.TagData;
import gregapi.tileentity.data.ITileEntityProgress;
import gregapi.tileentity.energy.ITileEntityEnergyDataCapacitor;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import java.util.Collection;
import java.util.List;

/** Pure API regressions; no running Minecraft world or OpenGL required. */
public final class MachineApiRegression {
    private static final TagData ENERGY = TagData.createTagData("Regression.Energy");

    public static void main(String[] args) {
        controlPersists();
        statusAndProviders();
        resourceSnapshot();
        meterCountsAcceptedPackets();
        energyRangesUseServerSnapshot();
        familyCapabilities();
        injectionUsesSingleWrapper();
        System.out.println("Machine API regressions passed");
    }

    private static void controlPersists() {
        MachineControlComponent control = new MachineControlComponent(null);
        check(control.getStateOnOff(), "old saves default to enabled");
        control.setStateOnOff(false);
        control.setStateMode((byte)1);
        NBTTagCompound save = new NBTTagCompound();
        control.writeToNBT(save);
        MachineControlComponent loaded = new MachineControlComponent(null);
        loaded.readFromNBT(save);
        check(!loaded.getStateOnOff() && loaded.getStateMode() == 1, "switch/mode survive reload");
    }

    private static void statusAndProviders() {
        Machine machine = new Machine();
        check(MachineStatusReport.of(machine).getStatus() == MachineStatus.RUNNING, "running report");
        machine.setStateOnOff(false);
        check(!machine.getStateRunningActively() && !machine.getStateRunningSuccessfully(), "switch gates GT activity bridges");
        check(MachineStatusReport.of(machine).getStatus() == MachineStatus.SWITCHED_OFF, "stopped report");
        List<IWailaTile.IWailaInfoProvider> providers = machine.getWailaProviders();
        check(providers.stream().filter(p -> p == IWailaTile.instanceInfoState).count() == 1, "one state provider");
        check(providers.stream().filter(p -> p == MachineStatusReport.WAILA_PROVIDER).count() == 1, "one reason provider");
        NBTTagCompound snapshot = new NBTTagCompound();
        machine.getWailaNBT(machine, snapshot);
        check(snapshot.getByte(MachineStatusReport.WAILA_KEY) == MachineStatus.SWITCHED_OFF.ordinal(), "reason sampled on server");
    }

    private static void resourceSnapshot() {
        Machine machine = new Machine();
        NBTTagCompound snapshot = machine.getWailaNBT(machine, new NBTTagCompound());
        machine.energy = 999;
        machine.progress = 99;
        check(snapshot.getLong("ktfru.info.energy.stored.0") == 40, "energy snapshot independent of client TE");
        check(snapshot.getLong("ktfru.info.progress") == 3, "progress snapshot independent of client TE");
        machine.progress = 0;
        machine.active = false;
        snapshot = machine.getWailaNBT(machine, snapshot);
        check(!snapshot.hasKey("ktfru.info.progress.max"), "idle machine has no invented progress row");
    }

    private static void meterCountsAcceptedPackets() {
        long[] tick = {10};
        MachineMeterComponent meter = new MachineMeterComponent(() -> tick[0]);
        meter.received(ENERGY, 32, 2);
        meter.received(ENERGY, 32, 3);
        meter.received(ENERGY, 64, 0);
        meter.emitted(ENERGY, -16, 1);
        check(meter.getMeterReceived().length == 0, "meter exposes completed tick");
        tick[0]++;
        check(meter.getMeterReceived().length == 1 && meter.getMeterReceived()[0].mAmperage == 5, "accepted equal packets aggregate");
        check(meter.getMeterEmitted()[0].mSize == -16, "rotational polarity preserved");
        tick[0]++;
        check(meter.getMeterReceived().length == 0, "idle tick clears old readings");
        meter.received(ENERGY, 64, 1);
        tick[0] += 3;
        check(meter.getMeterReceived().length == 0, "skipped ticks do not resurrect readings");
    }

    private static void energyRangesUseServerSnapshot() {
        EnergyMachine machine = new EnergyMachine();
        NBTTagCompound snapshot = machine.getWailaNBT(machine, new NBTTagCompound());
        machine.packet = 128;
        net.minecraft.nbt.NBTTagList ranges = snapshot.getTagList("ktfru.info.energy.ranges", 10);
        check(ranges.tagCount() == 12, "both directions sampled on all sides");
        for (int i = 0; i < ranges.tagCount(); i++)
            check(ranges.getCompoundTagAt(i).getLong("min") == 32, "range snapshot independent of client packet size");
        machine.packet = 0;
        NBTTagCompound idle = machine.getWailaNBT(machine, new NBTTagCompound());
        check(idle.getTagList("ktfru.info.energy.ranges", 10).tagCount() == 0, "zero output does not create a range row");
    }

    private static void familyCapabilities() {
        String[] families = {
            "tile.multiblock.machine.MaskAlignerUV",
            "tile.multiblock.machine.MaskAlignerUVPlus",
            "tile.multiblock.machine.maskAlignerDUV",
            "tile.multiblock.machine.maskAlignerEUV",
            "tile.multiblock.energy.generator.TidalWaveGenerater",
            "tile.multiblock.machine.FusionReactorTokamakExp",
            "tile.multiblock.machine.laser.LaserFusionIndustrial",
            "tile.multiblock.energy.generator.MantleHeater",
            "tile.multiblock.energy.generator.ExpandedMotor",
            "tile.multiblock.energy.generator.MultiTileEntityLargeTurbineGas",
            "tile.multiblock.energy.transform.FluidBoiler",
            "tile.multiblock.energy.storage.LiquidBattery",
            "tile.multiblock.miner.AsteroidFinder",
            "tile.multiblock.miner.AsteroidMiner",
            "tile.multiblock.miner.OilMiner",
            "tile.multiblock.machine.ElectromagnetCrucible",
            "tile.multiblock.machine.CentrifugalMicrogravityController",
            "tile.computerCluster.controller.QuantumComputeControllerT1",
            "tile.multiblock.research.QuantumStateAnalysisStation",
            "tile.multiblock.research.ai.AiFlowControlCenter",
            "tile.research.ResearchTableCompute",
            "tile.machine.FlawDetector",
            "tile.machine.QuantumCommunicationRelay",
            "tile.machine.NuclearAttachmentNeutronLiquidBreeder",
            "tile.machine.Miner",
            "tile.machine.TileOreScanner",
            "tile.machine.TFCPresser",
            "tile.machine.VoidHopper",
            "tile.energy.generator.FuelBattery",
            "tile.energy.generator.ManualGenerator",
            "tile.energy.generator.WaterMill",
            "tile.energy.storage.FlywheelBox"
        };
        for (String family : families) {
            try {
                Class<?> type = Class.forName("cn.kuzuanpa.ktfruaddon." + family, false, MachineApiRegression.class.getClassLoader());
                check(IMachineStatus.class.isAssignableFrom(type), family + " status");
                check(IWailaTile.class.isAssignableFrom(type), family + " resource display");
                check(ITileEntitySwitchableOnOff.class.isAssignableFrom(type), family + " GT switch");
            } catch (ClassNotFoundException error) {
                throw new AssertionError(error);
            }
        }
    }

    private static void injectionUsesSingleWrapper() {
        String prefix = "cn.kuzuanpa.ktfruaddon.tile.multiblock.energy.";
        try {
            Class<?> base = Class.forName(prefix + "storage.MultiBatteryBase", false, MachineApiRegression.class.getClassLoader());
            for (String family : new String[]{"storage.MultiAdaptiveOutputBattery", "transform.MultiTransformerSeparateExciteBase", "storage.WirelessBatteryQuantum"}) {
                Class<?> type = Class.forName(prefix + family, false, MachineApiRegression.class.getClassLoader());
                check(type.getMethod("doInject", TagData.class, byte.class, long.class, long.class, boolean.class).getDeclaringClass() == base,
                        family + " shares a single metering wrapper");
            }
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static class Machine extends TileEntity implements IMachineStatus, IWailaTile,
            ITileEntitySwitchableOnOff, ITileEntityProgress, ITileEntityEnergyDataCapacitor {
        private boolean on = true, active = true;
        private long energy = 40, progress = 3;
        @Override public boolean isRunningPossible() {return true;}
        @Override public boolean isRunning() {return active;}
        @Override public boolean isSuccess() {return active;}
        @Override public boolean getStateOnOff() {return on;}
        @Override public boolean setStateOnOff(boolean value) {return on = value;}
        @Override public boolean isDead() {return false;}
        @Override public long getProgressValue(byte side) {return progress;}
        @Override public long getProgressMax(byte side) {return 100;}
        @Override public boolean isEnergyCapacitorType(TagData type, byte side) {return type == ENERGY;}
        @Override public Collection<TagData> getEnergyCapacitorTypes(byte side) {return ENERGY.AS_LIST;}
        @Override public long getEnergyStored(TagData type, byte side) {return energy;}
        @Override public long getEnergyCapacity(TagData type, byte side) {return 1000;}
        @Override public IWailaInfoProvider[] getWailaInfos() {
            return new IWailaInfoProvider[]{instanceInfoState, MachineStatusReport.WAILA_PROVIDER};
        }
    }
    private static final class EnergyMachine extends Machine implements ITileEntityEnergy {
        private long packet = 32;
        @Override public boolean isEnergyType(TagData type, byte side, boolean output) {return type == ENERGY;}
        @Override public Collection<TagData> getEnergyTypes(byte side) {return ENERGY.AS_LIST;}
        @Override public boolean isEnergyAcceptingFrom(TagData type, byte side, boolean theoretical) {return true;}
        @Override public boolean isEnergyEmittingTo(TagData type, byte side, boolean theoretical) {return true;}
        @Override public long doEnergyInjection(TagData type, byte side, long size, long amount, boolean inject) {return 0;}
        @Override public long doEnergyExtraction(TagData type, byte side, long size, long amount, boolean extract) {return 0;}
        @Override public long getEnergyDemanded(TagData type, byte side, long size) {return 0;}
        @Override public long getEnergyOffered(TagData type, byte side, long size) {return 0;}
        @Override public long getEnergySizeInputMin(TagData type, byte side) {return packet;}
        @Override public long getEnergySizeInputMax(TagData type, byte side) {return packet;}
        @Override public long getEnergySizeInputRecommended(TagData type, byte side) {return packet;}
        @Override public long getEnergySizeOutputMin(TagData type, byte side) {return packet;}
        @Override public long getEnergySizeOutputMax(TagData type, byte side) {return packet;}
        @Override public long getEnergySizeOutputRecommended(TagData type, byte side) {return packet;}
    }

}
