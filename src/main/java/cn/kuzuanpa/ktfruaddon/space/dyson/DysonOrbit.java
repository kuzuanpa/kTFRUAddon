package cn.kuzuanpa.ktfruaddon.space.dyson;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.common.config.Configuration;

import java.util.Arrays;

/** One cloud per star. Production and settlement use the same project clock. */
final class DysonOrbit {
    static final double LIFETIME = 1600;
    static final double LIGHT_PER_SAIL = 16, DIRECT_CAPACITY = 8192;
    static final double DIRECT_EFFICIENCY = 0.98, LINK_RETENTION = 0.90, CONVERSION = 0.80;
    private static double lifetime = LIFETIME, lightPerSail = LIGHT_PER_SAIL, directCapacity = DIRECT_CAPACITY;
    private static double directEfficiency = DIRECT_EFFICIENCY, linkRetention = LINK_RETENTION, conversion = CONVERSION;

    static void configure(Configuration config) {
        String category = "dysonCloud";
        lifetime = config.get(category, "lifetimeTicks", LIFETIME, "Natural mean lifetime in server ticks.", 20, 12096000).getDouble();
        lightPerSail = config.get(category, "lightPerSail", LIGHT_PER_SAIL, "LU per active sail per tick.", 0.01, 65536).getDouble();
        directCapacity = config.get(category, "directCapacity", DIRECT_CAPACITY, "LU/t capacity of the cloud's direct link or a node's link.", 1, 262144).getDouble();
        directEfficiency = config.get(category, "directEfficiency", DIRECT_EFFICIENCY, "Fraction retained by direct transmission.", 0.01, 1).getDouble();
        linkRetention = config.get(category, "linkRetentionAt100", LINK_RETENTION, "Link retention for every 100 AR orbital distance units.", 0.01, 1).getDouble();
        conversion = config.get(category, "conversionEfficiency", CONVERSION, "Fraction of received LU converted into EU.", 0.01, 1).getDouble();
    }

    static double directCapacity() {return directCapacity;}
    static double conversion() {return conversion;}
    static double linkEfficiency(int distance) {return directEfficiency * Math.pow(linkRetention, Math.max(0, distance) / 100.0);}

    private long campaignStart = -1, launched, resolved, deployed, settled, lightTick = -1;
    private long publishedCount, publishedDeployed;
    private double active, directLight;
    private double[] nodeLight = new double[0];

    void startCampaign(long now) {
        if (campaignStart < 0) campaignStart = now;
    }

    void launch(int sails, long now) {
        launched += sails;
        startCampaign(Math.max(0, now - DysonFlights.PREPARATION));
    }

    void resolve(int sent, int delivered, long due, long now) {
        // Scheduler delays age the batch from its scheduled arrival, even if settlement is throttled.
        active = active(now) + remaining(delivered, due, now);
        settled = now;
        resolved += sent;
        deployed += delivered;
    }

    long deployed() {return deployed;}
    double active(long now) {return remaining(active, settled, now);}

    private static double remaining(double sails, long settled, long now) {
        return sails * Math.exp(-Math.max(0, now - settled) / lifetime);
    }

    /** Freeze source ownership for the current tick so topology changes cannot create a second budget. */
    double takeDirectLight(long now, double receiverCapacity) {return takeDirectLight(now, receiverCapacity, null);}

    double takeDirectLight(long now, double receiverCapacity, DysonConstruction construction) {
        if (lightTick != now) {
            lightTick = now;
            double output = active(now) * lightPerSail;
            directLight = Math.min(directCapacity, output * (construction == null ? 1 : construction.uncoveredShare()));
            Arrays.fill(nodeLight, 0);
            if (construction != null && !construction.nodes.isEmpty()) {
                if (nodeLight.length == 0) nodeLight = new double[DysonConstruction.width() * DysonConstruction.height()];
                for (DysonConstruction.Node node : construction.nodes.values()) {
                    if (node.collecting()) {
                        double core = DysonConstruction.CORE_LIGHT * node.level / 2.0;
                        nodeLight[node.index] = Math.min(directCapacity, core + output * construction.share(node.index));
                    }
                }
            }
        }
        double takenDirect = Math.min(receiverCapacity, directLight);
        directLight -= takenDirect;
        double left = receiverCapacity - takenDirect;
        for (int i = 0; i < nodeLight.length && left > 0; i++) {
            double taken = Math.min(left, nodeLight[i]);
            nodeLight[i] -= taken;
            left -= taken;
        }
        return receiverCapacity - left;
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
        tag.setDouble("active", active);
        return tag;
    }

    void load(NBTTagCompound tag) {
        campaignStart = tag.hasKey("campaignStart") ? tag.getLong("campaignStart") : -1;
        launched = tag.getLong("launched");
        resolved = tag.getLong("resolved");
        deployed = tag.getLong("deployed");
        settled = tag.getLong("settled");
        active = tag.getDouble("active");
        if (tag.hasKey("active")) return;
        // Merge old sectors at a common tick so their remaining lifetimes carry over.
        NBTTagList list = tag.getTagList("sectors", NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) settled = Math.max(settled, list.getCompoundTagAt(i).getLong("settled"));
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            active += remaining(entry.getDouble("active"), entry.getLong("settled"), settled);
        }
    }
}
