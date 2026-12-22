package cn.kuzuanpa.ktfruaddon.tile.computerCluster.controller;

import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputeUserComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.IComputePart;

import java.util.ArrayList;
import java.util.List;

import static cn.kuzuanpa.ktfruaddon.tile.computerCluster.controller.SpacetimeComputeTier.*;

/** Exercise the real phase selection and port allocation without loading the GT tile registry. */
public final class SpacetimeComputeRegression {
    private long available;

    private final class Port implements IComputePart {
        final long capacity;
        long held;
        boolean active;
        ComputePower type = ComputePower.Quantum;

        Port(boolean broadband) {capacity = broadband ? 8_388_608L : 1_048_576L;}
        @Override public ComputePower getType() {return type;}
        @Override public long getComputePower() {return capacity;}
        @Override public boolean isPartiallyAllocatable() {return true;}
        @Override public boolean isActive() {return active;}
        @Override public void stop() {available += held; held = 0; active = false;}
        @Override public boolean tryStart(long needed) {
            if (needed < 0 || needed > capacity) throw new AssertionError("port overloaded");
            long rent = ComputeUserComponent.wirelessDemand(needed, 0.25F);
            if (rent > available + held) return false;
            available += held - rent;
            held = rent;
            active = true;
            return true;
        }
    }

    private static void expect(long actual, long expected) {
        if (actual != expected) throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    private void check(SpacetimeComputeTier tier, int count, int broadband, long gross, long output) {
        List<IComputePart> nodes = new ArrayList<>();
        for (int i = 0; i < count; i++) nodes.add(new Port(i < broadband));
        available = gross - 1;
        expect(tier.reserve(nodes, true), 0); // not allowed to downgrade on a brownout
        expect(available, gross - 1);         // no stranded leases after partial failure
        available++;
        expect(tier.reserve(nodes, true), output);
        expect(tier.reserve(nodes, true), output); // recheck does not rent twice
        expect(available, 0);
        if (!nodes.stream().allMatch(IComputePart::isActive)) throw new AssertionError("standby port inactive");
        expect(tier.reserve(nodes, false), 0);
        expect(available, gross);
        ((Port) nodes.get(count - 1)).type = ComputePower.Normal;
        expect(tier.reserve(nodes, true), 0); // wrong type, even if the last port had a zero share
        nodes.remove(count - 1);
        expect(tier.reserve(nodes, true), 0);
        expect(available, gross);
    }

    public static void main(String[] args) {
        SpacetimeComputeRegression fixture = new SpacetimeComputeRegression();
        fixture.check(T1, 4, 0, 2_621_440L, 2_000L);
        fixture.check(T2, 12, 0, 10_485_760L, 25_000L);
        fixture.check(T2, 12, 1, 20_971_520L, 50_000L);
        fixture.check(T2, 12, 3, 41_943_040L, 100_000L);
        fixture.check(T2, 12, 8, 83_886_080L, 200_000L);
        expect(ComputeUserComponent.wirelessDemand(262_144L, 0.25F), 327_680L);
        expect(ComputeUserComponent.wirelessDemand(1_024L, 0.25F), 1_280L);
        expect(ComputeUserComponent.wirelessDemand(1L, 0.25F), 2L);
    }
}
