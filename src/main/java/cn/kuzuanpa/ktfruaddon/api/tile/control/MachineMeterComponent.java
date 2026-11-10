package cn.kuzuanpa.ktfruaddon.api.tile.control;

import cn.kuzuanpa.ktfruaddon.api.tile.IMeterDetectable.MeterData;
import gregapi.code.TagData;
import gregapi.random.IHasWorldAndCoords;
import gregapi.tileentity.energy.ITileEntityEnergy;
import net.minecraft.tileentity.TileEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/** Records accepted packets, including their polarity, for the common electrometer API. */
public final class MachineMeterComponent implements IMachineMeter {
    private final LongSupplier clock;
    private long tick = Long.MIN_VALUE;
    private final List<MeterData> received = new ArrayList<>(), emitted = new ArrayList<>();
    private MeterData[] receivedLast = NO_READINGS, emittedLast = NO_READINGS;

    public MachineMeterComponent(IHasWorldAndCoords host) {
        this(() -> host.getWorld() == null ? 0L : host.getWorld().getTotalWorldTime());
    }

    MachineMeterComponent(LongSupplier clock) {this.clock = clock;}

    private void advance() {
        long now = clock.getAsLong();
        if (now == tick) return;
        receivedLast = now == tick + 1 ? received.toArray(NO_READINGS) : NO_READINGS;
        emittedLast = now == tick + 1 ? emitted.toArray(NO_READINGS) : NO_READINGS;
        received.clear();
        emitted.clear();
        tick = now;
    }

    private void record(List<MeterData> readings, TagData type, long size, long amount) {
        advance();
        if (type == null || size == 0 || amount <= 0) return;
        for (int i = 0; i < readings.size(); i++) {
            MeterData reading = readings.get(i);
            if (reading.mEnergyType == type && reading.mSize == size) {
                readings.set(i, new MeterData(type, size, reading.mAmperage + amount));
                return;
            }
        }
        readings.add(new MeterData(type, size, amount));
    }

    public void received(TagData type, long size, long amount) {record(received, type, size, amount);}
    public void emitted(TagData type, long size, long amount) {record(emitted, type, size, amount);}
    @Override public MeterData[] getMeterReceived() {advance(); return receivedLast.clone();}
    @Override public MeterData[] getMeterEmitted() {advance(); return emittedLast.clone();}

    public long emitEnergyToNetwork(TagData type, long size, long amount, ITileEntityEnergy emitter) {
        long accepted = ITileEntityEnergy.Util.emitEnergyToNetwork(type, size, amount, emitter);
        emitted(type, size, accepted);
        return accepted;
    }

    public long insertEnergyInto(TagData type, byte side, long size, long amount, Object emitter, TileEntity target) {
        long accepted = ITileEntityEnergy.Util.insertEnergyInto(type, side, size, amount, emitter, target);
        emitted(type, size, accepted);
        return accepted;
    }
    public long emitEnergyToSide(TagData type, byte side, long size, long amount, TileEntity emitter) {
        long accepted = ITileEntityEnergy.Util.emitEnergyToSide(type, side, size, amount, emitter);
        emitted(type, size, accepted);
        return accepted;
    }

}
