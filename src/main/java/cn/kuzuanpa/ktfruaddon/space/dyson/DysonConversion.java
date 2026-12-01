package cn.kuzuanpa.ktfruaddon.space.dyson;

import net.minecraft.nbt.NBTTagCompound;

/** Fixed-point EU remainder, shared by remote receivers and local converters. LU and EU are 1:1 before efficiency. */
public final class DysonConversion {
    private static final long SCALE = 1000000;
    private long remainder;
    public double remainder() {return remainder / (double) SCALE;}
    public long convert(double light) {
        long micros = Math.round(light * DysonProjects.conversionEfficiency() * SCALE) + remainder;
        remainder = micros % SCALE;
        return micros / SCALE;
    }
    public void save(NBTTagCompound tag) {tag.setLong("dysonConversionRemainder", remainder);}
    public void load(NBTTagCompound tag) {
        remainder = tag.hasKey("dysonConversionRemainder") ? Math.floorMod(tag.getLong("dysonConversionRemainder"), SCALE)
                : Math.max(0, Math.min(SCALE - 1, Math.round(tag.getDouble("dysonRemainder") * SCALE)));
    }
}
