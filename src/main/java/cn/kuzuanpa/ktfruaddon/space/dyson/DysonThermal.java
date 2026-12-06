package cn.kuzuanpa.ktfruaddon.space.dyson;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.config.Configuration;

/** Heat is in EU-equivalent units; GT6 TD.Energy.LU uses the same energy base as EU. */
final class DysonThermal {
    private static double base = 300, capacity = 1000, passive = 64, warning = 700, stop = 900, resume = 600;
    private static double radiator = 4096, enhancedRadiator = 16384;
    private double nodeCooling;
    private double heat, heatCapacity = capacity, baseline = base, passiveRate = passive;
    private long settled;
    private boolean tripped;

    static void configure(Configuration config) {
        String group = "dysonThermal";
        base = config.get(group, "baseTemperature", 300, "Core baseline temperature in K.", 0, 2000).getDouble();
        capacity = config.get(group, "heatCapacityPerLevel", 1000, "EU-equivalent heat per kelvin per node level.", 1, 1e9).getDouble();
        passive = config.get(group, "passiveCoolingPerLevel", 64, "Passive heat removal per tick per node level.", 0, 1e9).getDouble();
        resume = base + config.get(group, "resumeAboveBase", 300, "Restart temperature above baseline.", 1, 10000).getDouble();
        warning = Math.max(resume + 1, base + config.get(group, "warningAboveBase", 400, "Begin reducing industrial conversion.", 1, 10000).getDouble());
        stop = Math.max(warning + 1, base + config.get(group, "stopAboveBase", 600, "Stop conversion; hysteresis persists in the ledger.", 1, 10000).getDouble());
        radiator = config.get(group, "radiatorCooling", 4096, "Built-in cooling per operational node level per tick.", 1, 1e9).getDouble();
        enhancedRadiator = config.get(group, "radiatorNodeCoolingPerLevel", 16384, "Built-in cooling per radiator node level per tick.", 1, 1e9).getDouble();
    }

    void settle(long now, int level) {
        heat = Math.max(0, heat - Math.max(0, now - settled) * (passiveRate * level + nodeCooling));
        settled = now;
        if (tripped && temperature(level) <= resume) tripped = false;
    }

    static double ratedCooling(int type) {return passive + activeCooling(type);}
    private static double activeCooling(int type) {return type == 3 ? enhancedRadiator : radiator;}

    void settleNode(long now, int level, int type, boolean active) {
        settle(now, level);
        nodeCooling = active ? level * activeCooling(type) : 0;
    }

    double temperature(int level) {return baseline + heat / (heatCapacity * level);}
    double stored() {return heat;}
    boolean stopped() {return tripped;}
    boolean hazardous(int level) {return temperature(level) >= stop;}
    double cooling(int level, long now) {return passiveRate * level + nodeCooling;}

    double allowance(long now, int level, double light, boolean emergency) {
        settle(now, level);
        double temperature = temperature(level);
        if (temperature >= stop - 1 - 1e-8) tripped = true;
        if ((!emergency && tripped) || temperature >= stop || !Double.isFinite(light) || light <= 0) return 0;
        double waste = 1 - DysonOrbit.conversion();
        return waste <= 0 ? light : heatAllowance(level, light * waste, emergency) / waste;
    }

    double heatAllowance(int level, double requested, boolean emergency) {
        double temperature = temperature(level);
        if ((!emergency && tripped) || !Double.isFinite(requested) || requested <= 0) return 0;
        double ceiling = (stop - baseline - (emergency ? 0 : 1)) * heatCapacity * level;
        double factor = temperature <= warning || emergency ? 1 : Math.max(0.05, (stop - temperature) / (stop - warning));
        return Math.min(requested * factor, Math.max(0, ceiling - heat));
    }

    void add(double light, int level) {addHeat(light * (1 - DysonOrbit.conversion()), level);}

    void addHeat(double amount, int level) {
        if (!Double.isFinite(amount) || amount <= 0) return;
        heat += amount;
        if (temperature(level) >= stop - 1 - 1e-8) tripped = true;
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setDouble("heat", heat);
        tag.setDouble("capacity", heatCapacity); tag.setDouble("baseline", baseline); tag.setDouble("passive", passiveRate);
        tag.setLong("settled", settled);
        tag.setDouble("nodeCooling", nodeCooling);
        tag.setBoolean("tripped", tripped);
        return tag;
    }

    void load(NBTTagCompound tag) {
        heat = Math.max(0, tag.getDouble("heat"));
        if (tag.hasKey("capacity")) heatCapacity = Math.max(1, tag.getDouble("capacity"));
        if (tag.hasKey("baseline")) baseline = tag.getDouble("baseline");
        if (tag.hasKey("passive")) passiveRate = Math.max(0, tag.getDouble("passive"));
        settled = Math.max(0, tag.getLong("settled"));
        tripped = tag.getBoolean("tripped");
        nodeCooling = Math.max(0, tag.getDouble("nodeCooling"));
    }
}
