package cn.kuzuanpa.ktfruaddon.space.dyson;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.common.config.Configuration;

import java.util.HashMap;
import java.util.Map;

/** Independent cloud sectors. Production and settlement use the same project clock. */
final class DysonOrbit {
    static final int WIDTH = 16, HEIGHT = 8, DEFAULT_ROW = HEIGHT / 2;
    static final double LIFETIME = 1600;
    static final double LIGHT_PER_SAIL = 16, DIRECT_CAPACITY = 8192;
    static final double DIRECT_EFFICIENCY = 0.98, LINK_RETENTION = 0.90, CONVERSION = 0.80;
    private static double lifetime = LIFETIME, lightPerSail = LIGHT_PER_SAIL, directCapacity = DIRECT_CAPACITY;
    private static double directEfficiency = DIRECT_EFFICIENCY, linkRetention = LINK_RETENTION, conversion = CONVERSION;

    static void configure(Configuration config) {
        String category = "dysonCloud";
        lifetime = config.get(category, "lifetimeTicks", LIFETIME, "Natural mean lifetime in server ticks.", 20, 12096000).getDouble();
        lightPerSail = config.get(category, "lightPerSail", LIGHT_PER_SAIL, "LU per active sail per tick.", 0.01, 65536).getDouble();
        directCapacity = config.get(category, "directCapacity", DIRECT_CAPACITY, "LU/t emitted by a sector on its direct link.", 1, 262144).getDouble();
        directEfficiency = config.get(category, "directEfficiency", DIRECT_EFFICIENCY, "Fraction retained by direct transmission.", 0.01, 1).getDouble();
        linkRetention = config.get(category, "linkRetentionAt100", LINK_RETENTION, "Link retention for every 100 AR orbital distance units.", 0.01, 1).getDouble();
        conversion = config.get(category, "conversionEfficiency", CONVERSION, "Fraction of received LU converted into EU.", 0.01, 1).getDouble();
    }

    static double directCapacity() {return directCapacity;}
    static double conversion() {return conversion;}
    static double linkEfficiency(int distance) {return directEfficiency * Math.pow(linkRetention, Math.max(0, distance) / 100.0);}

    private final Map<Integer, Sector> sectors = new HashMap<>();
    private long campaignStart = -1, launched, resolved, deployed, lightTick = -1;
    private int publishedCount;
    private double[] nodeLight = new double[0];

    static boolean valid(int x, int y) {return x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;}
    static int index(int x, int y) {return y * WIDTH + x;}

    static boolean validIndex(int index) {return index >= 0 && index < WIDTH * HEIGHT;}

    void startCampaign(long now) {
        if (campaignStart < 0) campaignStart = now;
    }

    void launch(int index, int sails, long now) {
        Sector sector = sectors.computeIfAbsent(index, key -> new Sector());
        sector.settle(now);
        sector.launched += sails;
        launched += sails;
        startCampaign(Math.max(0, now - DysonFlights.PREPARATION));
    }

    void resolve(int index, int sent, int delivered, long due, long now) {
        Sector sector = sectors.computeIfAbsent(index, key -> new Sector());
        sector.settle(now);
        // Scheduler delays age the batch from its scheduled arrival, even if settlement is throttled.
        double remaining = delivered * Math.exp(-(now - due) / lifetime);
        sector.active += remaining;
        sector.lost += delivered - remaining;
        sector.deployed += delivered;
        resolved += sent;
        deployed += delivered;
    }

    double active(long now) {
        double total = 0;
        for (Sector sector : sectors.values()) total += sector.activeAt(now);
        return total;
    }

    /** Freeze source ownership for the current tick so topology changes cannot create a second budget. */
    double takeDirectLight(long now, double receiverCapacity) {return takeDirectLight(now, receiverCapacity, null);}

    double takeDirectLight(long now, double receiverCapacity, DysonConstruction construction) {
        if (lightTick != now) {
            lightTick = now;
            int[] owners = construction == null ? null : construction.coverage;
            if (owners != null && nodeLight.length == 0) nodeLight = new double[DysonConstruction.width() * DysonConstruction.height()];
            java.util.Arrays.fill(nodeLight, 0);
            if (owners != null) {
                for (DysonConstruction.Node node : construction.nodes.values()) {
                    if (node.collecting()) nodeLight[node.index] = DysonConstruction.CORE_LIGHT * node.level / 2.0;
                }
            }
            sectors.forEach((index, sector) -> {
                double output = sector.activeAt(now) * lightPerSail;
                int owner = owners == null ? -1 : owners[index];
                sector.light = owner < 0 ? Math.min(directCapacity, output) : 0;
                if (owner >= 0) nodeLight[owner] += output;
            });
            for (int i = 0; i < nodeLight.length; i++) nodeLight[i] = Math.min(directCapacity, nodeLight[i]);
        }
        double left = receiverCapacity;
        for (Sector sector : sectors.values()) {
            double taken = Math.min(left, sector.light);
            sector.light -= taken;
            left -= taken;
            if (left <= 0) return receiverCapacity;
        }
        for (int i = 0; i < nodeLight.length && left > 0; i++) {
            double taken = Math.min(left, nodeLight[i]);
            nodeLight[i] -= taken;
            left -= taken;
        }
        return receiverCapacity - left;
    }

    double collected(long now, int[] owners, int node) {
        double active = 0;
        if (owners == null) return active;
        for (Map.Entry<Integer, Sector> sector : sectors.entrySet()) {
            if (owners[sector.getKey()] == node) active += sector.getValue().activeAt(now);
        }
        return active;
    }

    void summarize(NBTTagCompound tag, long now) {
        tag.setDouble("active", active(now));
        tag.setDouble("lost", Math.max(0, deployed - tag.getDouble("active")));
        tag.setDouble("rate", campaignStart < 0 ? 0 : launched * 20.0 / Math.max(1, now - campaignStart));
        tag.setDouble("success", resolved == 0 ? 0 : deployed / (double) resolved);
        tag.setDouble("required", tag.getDouble("active") * 20 / lifetime);
        tag.setLong("launched", launched);
        tag.setLong("deployed", deployed);
        tag.setLong("resolved", resolved);
        tag.setInteger("sectors", sectors.size());
    }

    boolean publish(long now) {
        int count = (int) Math.round(active(now));
        int bucket = count < 32 ? count : count / 16 * 16;
        if (bucket == publishedCount) return false;
        publishedCount = bucket;
        return true;
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("campaignStart", campaignStart);
        tag.setLong("launched", launched);
        tag.setLong("resolved", resolved);
        tag.setLong("deployed", deployed);
        NBTTagList list = new NBTTagList();
        sectors.forEach((index, sector) -> {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setInteger("index", index);
            entry.setLong("settled", sector.settled);
            entry.setLong("launched", sector.launched);
            entry.setLong("deployed", sector.deployed);
            entry.setDouble("active", sector.active);
            entry.setDouble("lost", sector.lost);
            list.appendTag(entry);
        });
        tag.setTag("sectors", list);
        return tag;
    }

    void load(NBTTagCompound tag) {
        campaignStart = tag.hasKey("campaignStart") ? tag.getLong("campaignStart") : -1;
        launched = tag.getLong("launched");
        resolved = tag.getLong("resolved");
        deployed = tag.getLong("deployed");
        NBTTagList list = tag.getTagList("sectors", NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            int index = entry.getInteger("index");
            if (!validIndex(index)) continue;
            Sector sector = new Sector();
            sector.settled = entry.getLong("settled");
            sector.launched = entry.getLong("launched");
            sector.deployed = entry.getLong("deployed");
            sector.active = entry.getDouble("active");
            sector.lost = entry.getDouble("lost");
            sectors.put(index, sector);
        }
    }

    private static final class Sector {
        long settled, launched, deployed;
        double active, lost, light;

        double activeAt(long now) {return active * Math.exp(-Math.max(0, now - settled) / lifetime);}

        void settle(long now) {
            double remaining = activeAt(now);
            lost += active - remaining;
            active = remaining;
            settled = now;
        }
    }
}
