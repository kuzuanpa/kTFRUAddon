package cn.kuzuanpa.ktfruaddon.space.dyson;

import net.minecraft.nbt.NBTTagCompound;
import java.util.UUID;

/** Node sensors measure actual admitted work; old uncrewed gas-rig counters are never imported. */
final class DysonResidence {
    static final long REQUIRED_TICKS = 200;
    static final double REQUIRED_HEAT = 4096;
    long suitTicks, sealedTicks, lastSuit = -1, lastSealed = -1;
    double waste, peakTemperature, irradiance;
    int pressure;
    UUID receipt;

    void sample(long now, boolean suited, boolean sealed, int pressure, double temperature, double light) {
        // Multiple visitors share one sampling window rather than multiplying time.
        if (suited && lastSuit != now) {suitTicks = Math.min(REQUIRED_TICKS, suitTicks + 20); lastSuit = now;}
        if (sealed && lastSealed != now) {sealedTicks = Math.min(REQUIRED_TICKS, sealedTicks + 20); lastSealed = now; this.pressure = pressure;}
        peakTemperature = Math.max(peakTemperature, temperature);
        irradiance = Math.max(irradiance, light);
    }

    boolean ready() {return suitTicks >= REQUIRED_TICKS && sealedTicks >= REQUIRED_TICKS && waste >= REQUIRED_HEAT && pressure > 0 && irradiance > 0;}
    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("suitTicks", suitTicks); tag.setLong("sealedTicks", sealedTicks);
        tag.setDouble("irradiance", irradiance); tag.setDouble("waste", waste); tag.setDouble("peakTemperature", peakTemperature); tag.setInteger("pressure", pressure);
        if (receipt != null) DysonProjects.writeUuid(tag, "receipt", receipt);
        return tag;
    }
    void load(NBTTagCompound tag) {
        suitTicks = Math.max(0, tag.getLong("suitTicks")); sealedTicks = Math.max(0, tag.getLong("sealedTicks"));
        waste = Math.max(0, tag.getDouble("waste")); peakTemperature = tag.getDouble("peakTemperature"); pressure = tag.getInteger("pressure");
        irradiance = Math.max(0, tag.getDouble("irradiance"));
        receipt = DysonProjects.readUuid(tag, "receipt");
    }
}
