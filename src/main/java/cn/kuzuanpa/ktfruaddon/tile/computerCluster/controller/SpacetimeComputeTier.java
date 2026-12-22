/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.computerCluster.controller;

import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.IComputePart;

import java.util.List;

/** Operating points are determined by installed Quantum bandwidth, not by spare cluster power. */
enum SpacetimeComputeTier {
    T1(4, 1, 2_097_152L, 2_000L),
    T2(12, 8, 67_108_864L, 200_000L);

    final int slots, phaseBanks;
    final long quantum, spacetime;

    SpacetimeComputeTier(int slots, int phaseBanks, long quantum, long spacetime) {
        this.slots = slots;
        this.phaseBanks = phaseBanks;
        this.quantum = quantum;
        this.spacetime = spacetime;
    }

    int bandwidthDivisor(List<IComputePart> nodes) {
        if (nodes.size() != slots) return 0;
        long total = 0;
        for (IComputePart node : nodes) {
            if (node.getType() != ComputePower.Quantum || node.getComputePower() <= 0) return 0;
            total += node.getComputePower();
        }
        for (int divisor = 1; divisor <= phaseBanks; divisor *= 2) {
            if (total >= quantum / divisor) return divisor;
        }
        return 0;
    }

    long reserve(List<IComputePart> nodes, boolean enabled) {
        int divisor = enabled ? bandwidthDivisor(nodes) : 0;
        if (divisor > 0 && IComputePart.tryStartForDemand(nodes, ComputePower.Quantum, quantum / divisor)) {
            return spacetime / divisor;
        }
        // A failed reservation may have started the first ports. Never leave a partial lease behind.
        nodes.forEach(IComputePart::stop);
        return 0L;
    }
}
