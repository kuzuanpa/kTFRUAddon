package cn.kuzuanpa.ktfruaddon.space.dyson;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.common.config.Configuration;

import java.util.Arrays;

/** One cloud per star. Free sails decay on the wall clock. */
final class DysonOrbit {
    static final int SECTORS = 16 * 8, DEFAULT_SECTOR = 4 * 16 + 7;
    private static final int MILLIS_PER_HOUR = 60 * 60 * 1000;
    static final double LIFETIME = 6 * MILLIS_PER_HOUR;
    static final double LIGHT_PER_SAIL = 16, DIRECT_CAPACITY = 8192;
    static final double DIRECT_EFFICIENCY = 0.98, LINK_RETENTION = 0.90, CONVERSION = 0.80;
    private static double lifetime = LIFETIME, lightPerSail = LIGHT_PER_SAIL, directCapacity = DIRECT_CAPACITY;
    private static double directEfficiency = DIRECT_EFFICIENCY, linkRetention = LINK_RETENTION, conversion = CONVERSION;

    static void configure(Configuration config) {
        String category = "dysonCloud";
        lifetime = config.get(category, "meanSailLifetimeHours", 6.0,
                "Mean lifetime of independent sails in real hours, including server downtime.", 0.01, 168).getDouble() * MILLIS_PER_HOUR;
        lightPerSail = config.get(category, "lightPerSail", LIGHT_PER_SAIL,
                "LU/t per free sail or size 0 shell sail. Larger shells scale this by their node count.", 0.01, 65536).getDouble();
        directCapacity = config.get(category, "directCapacity", DIRECT_CAPACITY, "LU/t capacity of the cloud's direct link or a node's link.", 1, 262144).getDouble();
        directEfficiency = config.get(category, "directEfficiency", DIRECT_EFFICIENCY, "Fraction retained by direct transmission.", 0.01, 1).getDouble();
        linkRetention = config.get(category, "linkRetentionAt100", LINK_RETENTION, "Link retention for every 100 AR orbital distance units.", 0.01, 1).getDouble();
        conversion = config.get(category, "conversionEfficiency", CONVERSION, "Fraction of received LU converted into EU.", 0.01, 1).getDouble();
    }

    static long sailLifetimeMillis() {return Math.round(lifetime);}
    static double lightPerSail() {return lightPerSail;}
    static double distanceRetention(int distance) {return Math.pow(linkRetention, Math.max(0, distance) / 100.0);}
    static double directCapacity() {return directCapacity;}
    static double conversion() {return conversion;}
    static double linkEfficiency(int distance) {return directEfficiency * distanceRetention(distance);}

    private long campaignStart = -1, launched, resolved, deployed;
    private long publishedCount, publishedDeployed;
    private final double[] sectors = new double[SECTORS];
    private final long[] sectorTimes = new long[SECTORS];

    void startCampaign(long now) {
        if (campaignStart < 0) campaignStart = now;
    }

    void launch(int sails, long now) {
        launched += sails;
        startCampaign(Math.max(0, now - DysonFlights.PREPARATION));
    }

    void recordLoss(int sent) {resolved += sent;}

    void resolve(int sent, int delivered, long arrivedAt, long now) {
        resolve(sent, delivered, arrivedAt, now, -1);
    }

    void resolve(int sent, int delivered, long arrivedAt, long now, int sector) {
        resolved += sent;
        if (delivered <= 0) return;
        if (sector >= 0) {
            addSails(sector, delivered, arrivedAt, now);
        } else {
            for (int i = 0; i < SECTORS; i++) addSails(i, delivered / (double) SECTORS, arrivedAt, now);
        }
        deployed += delivered;
    }

    private void addSails(int sector, double sails, long arrived, long now) {
        long settled = Math.max(now, sectorTimes[sector]);
        sectors[sector] = sectorActive(sector, settled) + remaining(sails, arrived, settled);
        sectorTimes[sector] = settled;
    }

    long deployed() {return deployed;}

    /** Integrated sails no longer have a source sector. Releasing them is not another launch. */
    void release(double sails, long now) {
        if (sails > 0) addSails(DEFAULT_SECTOR, sails, now, now);
    }

    double active(long now) {
        double total = 0;
        for (int i = 0; i < SECTORS; i++) total += sectorActive(i, now);
        return total;
    }

    double sectorActive(int sector, long now) {
        return remaining(sectors[sector], sectorTimes[sector], now);
    }

    /** Sectors are independent transmission links, not destinations on the shell. */
    double absorb(long now, double capacity) {
        if (capacity <= 0) return 0;
        double available = active(now);
        if (available <= 0) return 0;
        double absorbed = Math.min(available, capacity);
        // Withdraw the same fraction everywhere without resetting the age of the free sails.
        double retained = (available - absorbed) / available;
        for (int i = 0; i < SECTORS; i++) sectors[i] *= retained;
        return absorbed;
    }

    private static double remaining(double sails, long settled, long now) {
        return sails * Math.exp(-Math.max(0, now - settled) / lifetime);
    }

    void summarize(NBTTagCompound tag, long tick, long now, double absorbed) {
        double independent = active(now);
        tag.setDouble("active", independent + absorbed);
        tag.setDouble("absorbed", absorbed);
        tag.setDouble("lost", Math.max(0, deployed - independent - absorbed));
        tag.setDouble("rate", campaignStart < 0 ? 0 : launched * 20.0 / Math.max(1, tick - campaignStart));
        tag.setDouble("success", resolved == 0 ? 0 : deployed / (double) resolved);
        tag.setDouble("required", independent / lifetime * 1000);
        tag.setLong("launched", launched);
        tag.setLong("deployed", deployed);
        tag.setLong("resolved", resolved);
    }

    boolean publish(long now) {
        long count = Math.round(active(now));
        long bucket = count < 32 ? count : count / 16 * 16;
        if (bucket == publishedCount && deployed == publishedDeployed) return false;
        publishedCount = bucket;
        publishedDeployed = deployed;
        return true;
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("campaignStart", campaignStart);
        tag.setLong("launched", launched);
        tag.setLong("resolved", resolved);
        tag.setLong("deployed", deployed);
        NBTTagList sectorsTag = new NBTTagList();
        for (int i = 0; i < SECTORS; i++) {
            if (sectors[i] <= 0) continue;
            NBTTagCompound sector = new NBTTagCompound();
            sector.setInteger("index", i);
            sector.setDouble("active", sectors[i]);
            sector.setLong("settledAt", sectorTimes[i]);
            sectorsTag.appendTag(sector);
        }
        tag.setTag("sectors", sectorsTag);
        return tag;
    }

    void load(NBTTagCompound tag) {
        campaignStart = tag.hasKey("campaignStart") ? tag.getLong("campaignStart") : -1;
        launched = tag.getLong("launched");
        resolved = tag.getLong("resolved");
        deployed = tag.getLong("deployed");
        Arrays.fill(sectors, 0);
        Arrays.fill(sectorTimes, 0);
        NBTTagList list = tag.getTagList("sectors", NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            int sector = entry.getInteger("index");
            if (sector < 0 || sector >= SECTORS) continue;
            sectors[sector] = Math.max(0, entry.getDouble("active"));
            sectorTimes[sector] = entry.getLong("settledAt");
        }
    }
}
