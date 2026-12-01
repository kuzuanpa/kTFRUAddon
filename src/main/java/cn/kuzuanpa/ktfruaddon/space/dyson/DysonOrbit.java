package cn.kuzuanpa.ktfruaddon.space.dyson;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.common.config.Configuration;

import java.util.Arrays;

/** One cloud per star. Production and settlement use the same project clock. */
final class DysonOrbit {
    static final int SECTORS = 16 * 8, DEFAULT_SECTOR = 4 * 16 + 7;
    static final double LIFETIME = 1600;
    static final double LIGHT_PER_SAIL = 16, DIRECT_CAPACITY = 8192;
    static final double DIRECT_EFFICIENCY = 0.98, LINK_RETENTION = 0.90, CONVERSION = 0.80;
    private static double maintainedLifetime = LIFETIME * 4;
    private static double lifetime = LIFETIME, lightPerSail = LIGHT_PER_SAIL, directCapacity = DIRECT_CAPACITY;
    private static double directEfficiency = DIRECT_EFFICIENCY, linkRetention = LINK_RETENTION, conversion = CONVERSION;

    static void configure(Configuration config) {
        String category = "dysonCloud";
        maintainedLifetime = config.get(category, "maintainedLifetimeTicks", LIFETIME * 4, "Finite mean lifetime while supplied and within maintenance capacity.", 20, 48384000).getDouble();
        lifetime = config.get(category, "lifetimeTicks", LIFETIME, "Natural mean lifetime in server ticks.", 20, 12096000).getDouble();
        lightPerSail = config.get(category, "lightPerSail", LIGHT_PER_SAIL, "LU per active sail per tick.", 0.01, 65536).getDouble();
        directCapacity = config.get(category, "directCapacity", DIRECT_CAPACITY, "LU/t capacity of the cloud's direct link or a node's link.", 1, 262144).getDouble();
        directEfficiency = config.get(category, "directEfficiency", DIRECT_EFFICIENCY, "Fraction retained by direct transmission.", 0.01, 1).getDouble();
        linkRetention = config.get(category, "linkRetentionAt100", LINK_RETENTION, "Link retention for every 100 AR orbital distance units.", 0.01, 1).getDouble();
        conversion = config.get(category, "conversionEfficiency", CONVERSION, "Fraction of received LU converted into EU.", 0.01, 1).getDouble();
    }

    static double lightPerSail() {return lightPerSail;}
    static double distanceRetention(int distance) {return Math.pow(linkRetention, Math.max(0, distance) / 100.0);}
    static double directCapacity() {return directCapacity;}
    static double conversion() {return conversion;}
    static double linkEfficiency(int distance) {return directEfficiency * distanceRetention(distance);}

    private long campaignStart = -1, launched, resolved, deployed, settled;
    private long publishedCount, publishedDeployed;
    private double active;
    private final double[] sectors = new double[SECTORS], maintained = new double[SECTORS];
    private final long[] sectorTicks = new long[SECTORS], suppliedUntil = new long[SECTORS];

    void startCampaign(long now) {
        if (campaignStart < 0) campaignStart = now;
    }

    void launch(int sails, long now) {
        launched += sails;
        startCampaign(Math.max(0, now - DysonFlights.PREPARATION));
    }

    void resolve(int sent, int delivered, long due, long now) {
        resolve(sent, delivered, due, now, -1);
    }

    void resolve(int sent, int delivered, long due, long now, int sector) {
        // Old callers spread their aggregate evenly. New flights explicitly select a fixed orbital sector.
        for (int i = 0; i < SECTORS; i++) {
            if (sector >= 0 && i != sector) continue;
            settleSector(i, now);
            sectors[i] += remaining(sector < 0 ? delivered / (double) SECTORS : delivered, due, now);
        }
        resolved += sent;
        deployed += delivered;
    }

    long deployed() {return deployed;}
    double active(long now) {
        double total = 0;
        for (int i = 0; i < SECTORS; i++) total += sectorActive(i, now);
        return total;
    }

    double sectorActive(int sector, long now) {
        double count = sectors[sector], managed = Math.min(count, maintained[sector]);
        long from = sectorTicks[sector], until = Math.max(from, Math.min(now, suppliedUntil[sector]));
        double duration = Math.max(0, until - from), after;
        double extended = Math.max(lifetime, maintainedLifetime);
        if (managed <= 0) after = count * Math.exp(-duration / lifetime);
        else if (count <= managed) after = count * Math.exp(-duration / extended);
        else {
            double equilibrium = managed * (1 - lifetime / extended);
            double crossing = -lifetime * Math.log((managed - equilibrium) / (count - equilibrium));
            after = duration <= crossing ? equilibrium + (count - equilibrium) * Math.exp(-duration / lifetime)
                    : managed * Math.exp(-(duration - crossing) / extended);
        }
        return remaining(after, until, now);
    }

    private void settleSector(int sector, long now) {
        sectors[sector] = sectorActive(sector, now);
        sectorTicks[sector] = now;
    }

    void maintenance(int sector, long now, double capacity, long until) {
        settleSector(sector, now);
        maintained[sector] = Math.max(0, capacity);
        suppliedUntil[sector] = Math.max(now, until);
    }

    private static double remaining(double sails, long settled, long now) {
        return sails * Math.exp(-Math.max(0, now - settled) / lifetime);
    }

    void summarize(NBTTagCompound tag, long now) {
        tag.setDouble("active", active(now));
        tag.setDouble("lost", Math.max(0, deployed - tag.getDouble("active")));
        tag.setDouble("rate", campaignStart < 0 ? 0 : launched * 20.0 / Math.max(1, now - campaignStart));
        tag.setDouble("success", resolved == 0 ? 0 : deployed / (double) resolved);
        double losses = 0, serviced = 0;
        for (int i = 0; i < SECTORS; i++) {
            double count = sectorActive(i, now);
            double managed = suppliedUntil[i] > now ? Math.min(count, maintained[i]) : 0;
            serviced += managed;
            losses += (count - managed) / lifetime + managed / Math.max(lifetime, maintainedLifetime);
        }
        tag.setDouble("maintained", serviced);
        tag.setDouble("required", losses * 20);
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
        tag.setLong("settled", settled);
        NBTTagList sectorsTag = new NBTTagList();
        for (int i = 0; i < SECTORS; i++) {
            if (sectors[i] <= 0) continue;
            NBTTagCompound sector = new NBTTagCompound();
            sector.setInteger("index", i);
            sector.setDouble("active", sectors[i]);
            sector.setLong("settled", sectorTicks[i]);
            sector.setDouble("maintained", maintained[i]);
            sector.setLong("suppliedUntil", suppliedUntil[i]);
            sectorsTag.appendTag(sector);
        }
        tag.setTag("sectors", sectorsTag);
        tag.setBoolean("partitioned", true);
        return tag;
    }

    void load(NBTTagCompound tag) {
        campaignStart = tag.hasKey("campaignStart") ? tag.getLong("campaignStart") : -1;
        launched = tag.getLong("launched");
        resolved = tag.getLong("resolved");
        deployed = tag.getLong("deployed");
        settled = tag.getLong("settled");
        Arrays.fill(sectors, 0); Arrays.fill(maintained, 0);
        Arrays.fill(sectorTicks, 0); Arrays.fill(suppliedUntil, 0);
        if (tag.getBoolean("partitioned")) {
            NBTTagList list = tag.getTagList("sectors", NBT.TAG_COMPOUND);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound entry = list.getCompoundTagAt(i);
                int sector = entry.getInteger("index");
                if (sector < 0 || sector >= SECTORS) continue;
                sectors[sector] = Math.max(0, entry.getDouble("active"));
                sectorTicks[sector] = Math.max(0, entry.getLong("settled"));
                maintained[sector] = Math.max(0, entry.getDouble("maintained"));
                suppliedUntil[sector] = entry.getLong("suppliedUntil");
            }
        } else {
            active = tag.getDouble("active");
            if (!tag.hasKey("active")) {
                NBTTagList list = tag.getTagList("sectors", NBT.TAG_COMPOUND);
                for (int i = 0; i < list.tagCount(); i++) settled = Math.max(settled, list.getCompoundTagAt(i).getLong("settled"));
                for (int i = 0; i < list.tagCount(); i++) {
                    NBTTagCompound entry = list.getCompoundTagAt(i);
                    active += remaining(entry.getDouble("active"), entry.getLong("settled"), settled);
                }
            }
            Arrays.fill(sectors, Math.max(0, active) / SECTORS);
            Arrays.fill(sectorTicks, settled);
        }
    }
}
