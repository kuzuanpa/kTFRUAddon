package cn.kuzuanpa.ktfruaddon.space.dyson;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.config.Configuration;
import zmaster587.advancedRocketry.api.stations.DysonSphere;

import java.util.Map;
import java.util.TreeMap;

/** A tick's production is shared by local exports and every remote receiver, before path losses. */
final class DysonLightBudget {
    private static double relayCapacity = 32768, relayEfficiency = 0.995;
    private long tick = -1;
    private final Map<Integer, Source> sources = new TreeMap<>();
    private final Map<Integer, Double> relays = new TreeMap<>();
    private double local, remote, loss;

    static void configure(Configuration config) {
        relayCapacity = config.get("dysonCloud", "relayCapacity", 32768.0, "LU/t per active relay node; own and forwarded beams share it.", 1, 1e9).getDouble();
        relayEfficiency = config.get("dysonCloud", "relayEfficiency", 0.995, "Applied once, including one-hop forwarding.", 0.01, 1).getDouble();
    }

    static double relayCapacityPerLevel() {return relayCapacity / 2.0;}

    private void begin(long now, long sailTime, DysonOrbit orbit, DysonConstruction construction) {
        if (tick == now) return;
        tick = now;
        sources.clear(); relays.clear();
        local = remote = loss = 0;
        for (int sector = 0; sector < DysonOrbit.SECTORS; sector++) {
            double light = orbit.sectorActive(sector, sailTime) * DysonOrbit.lightPerSail();
            if (light > 0) sources.computeIfAbsent(-1 - sector, key -> new Source()).remaining = light;
        }
        if (construction == null) return;
        for (DysonConstruction.Node node : construction.nodes.values()) {
            if (!node.collecting()) continue;
            sources.computeIfAbsent(node.index, key -> new Source()).remaining = node.lightProduction();
            if (node.type == 1) relays.put(node.index, relayCapacityPerLevel() * node.level);
        }
    }

    double local(long now, long sailTime, DysonOrbit orbit, DysonConstruction construction, int node, double capacity, boolean commit) {
        begin(now, sailTime, orbit, construction);
        DysonConstruction.Node target = construction.nodes.get(node);
        Source source = sources.get(node);
        if (target == null || !target.collecting() || source == null || !Double.isFinite(capacity) || capacity <= 0) return 0;
        double taken = Math.min(capacity, source.remaining);
        if (commit) {source.remaining -= taken; local += taken;}
        return taken;
    }

    long deliverLocal(long now, long sailTime, DysonOrbit orbit, DysonConstruction construction, int node, long size, long packets,
                      java.util.function.LongUnaryOperator sink) {
        long offered = Math.min(packets, (long) local(now, sailTime, orbit, construction, node, size * (double) packets, false) / size);
        if (offered <= 0) return 0;
        Source source = sources.get(node);
        source.remaining -= offered * size;
        long accepted = Math.max(0, Math.min(offered, sink.applyAsLong(offered)));
        source.remaining += (offered - accepted) * size;
        local += accepted * size;
        return accepted;
    }

    double remote(long now, long sailTime, DysonOrbit orbit, DysonConstruction construction, double capacity, int distance) {
        begin(now, sailTime, orbit, construction);
        if (!Double.isFinite(capacity) || capacity <= 0) return 0;
        double received = 0;
        for (Map.Entry<Integer, Source> entry : sources.entrySet()) {
            int owner = entry.getKey();
            Source source = entry.getValue();
            if (owner >= 0) {
                DysonConstruction.Node node = construction.nodes.get(owner);
                if (node == null || !node.collecting()) continue;
                for (Map.Entry<Integer, Double> relay : relays.entrySet()) {
                    DysonConstruction.Node device = construction.nodes.get(relay.getKey());
                    if (device == null || !device.collecting() || device.type != 1
                            || owner != device.index && !adjacent(owner, device.index)) continue;
                    double efficiency = relayEfficiency * DysonOrbit.distanceRetention(distance);
                    double input = Math.min(Math.min(source.remaining, relay.getValue()), (capacity - received) / efficiency);
                    source.remaining -= input;
                    relay.setValue(relay.getValue() - input);
                    received += input * efficiency;
                    loss += input * (1 - efficiency);
                    if (received >= capacity - 1e-8) break;
                }
            }
            double efficiency = DysonOrbit.linkEfficiency(distance);
            double input = Math.min(Math.min(source.remaining, source.direct), Math.max(0, capacity - received) / efficiency);
            source.remaining -= input; source.direct -= input;
            received += input * efficiency; loss += input * (1 - efficiency);
            if (received >= capacity - 1e-8) break;
        }
        remote += received;
        return received;
    }

    /** Exact integer interval intersection: wrapping longitudes must overlap with positive length. */
    static boolean adjacent(int a, int b) {
        if (a == b) return false;
        int width = DysonConstruction.width(), ay = a / width, by = b / width;
        if (Math.abs(ay - by) > 1) return false;
        int an = DysonSphere.getValidNodesInARow(DysonProjects.FIRST_SIZE, ay);
        int bn = DysonSphere.getValidNodesInARow(DysonProjects.FIRST_SIZE, by);
        int ai = compact(a), bi = compact(b);
        if (ai < 0 || bi < 0) return false;
        if (ay == by) return Math.floorMod(ai - bi, an) == 1 || Math.floorMod(bi - ai, an) == 1;
        for (int wrap = -1; wrap <= 1; wrap++) {
            int leftA = (2 * ai - 1) * bn, rightA = (2 * ai + 1) * bn;
            int leftB = (2 * bi - 1 + 2 * wrap * bn) * an, rightB = (2 * bi + 1 + 2 * wrap * bn) * an;
            if (Math.max(leftA, leftB) < Math.min(rightA, rightB)) return true;
        }
        return false;
    }

    private static int compact(int index) {
        int x = index % DysonConstruction.width(), y = index / DysonConstruction.width(), compact = 0;
        if (DysonSphere.getMinimumDysonSphereNodeLevel(DysonProjects.FIRST_SIZE, x, y) <= 0) return -1;
        for (int column = 0; column < x; column++) {
            if (DysonSphere.getMinimumDysonSphereNodeLevel(DysonProjects.FIRST_SIZE, column, y) > 0) ++compact;
        }
        return compact;
    }

    void summarize(long now, NBTTagCompound tag) {
        if (tick < 0 || tick < now - 1) return;
        tag.setDouble("localLU", local);
        tag.setDouble("remoteLU", remote);
        tag.setDouble("linkLoss", loss);
    }

    private static final class Source {double remaining, direct = DysonOrbit.directCapacity();}
}
