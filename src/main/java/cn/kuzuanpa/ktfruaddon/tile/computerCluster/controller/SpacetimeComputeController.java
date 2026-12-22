/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.computerCluster.controller;

import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import gregapi.data.LH;
import net.minecraft.item.ItemStack;

import java.util.List;

import static cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.Constants.STATE_ERROR;
import static cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.Constants.STATE_NORMAL;

/** Converts Quantum into Spacetime. The installed input bandwidth selects complete phase banks. */
public abstract class SpacetimeComputeController extends ControllerBase {
    private final SpacetimeComputeTier tier;

    protected SpacetimeComputeController(SpacetimeComputeTier tier) {
        this.tier = tier;
        mProvidedType = ComputePower.Spacetime;
    }

    @Override
    public void updateComputeParts() {
        mProvidedAmount = tier.reserve(getComputeNodes(), mStructureOkay && getStateOnOff());
        mPartsStarted = mProvidedAmount > 0;
        setControllerState(mPartsStarted ? STATE_NORMAL : STATE_ERROR);
    }

    @Override public void updateProvidedComputePower() { /* Set only after the complete Quantum reservation. */ }

    private String requirements(int divisor) {
        return String.format(LH.get("ktfru.text.compute.spacetime_array"), tier.slots,
                tier.quantum / divisor, tier.spacetime / divisor);
    }

    @Override
    public void addToolTips(List<String> tips, ItemStack stack, boolean advanced) {
        super.addToolTips(tips, stack, advanced);
        tips.add(requirements(1));
        if (tier.phaseBanks > 1) tips.add(LH.get("ktfru.text.compute.spacetime_banks"));
    }

    @Override
    public void onMagnifyingGlass2(List<String> lines) {
        super.onMagnifyingGlass2(lines);
        int divisor = tier.bandwidthDivisor(getComputeNodes());
        lines.add(requirements(divisor == 0 ? tier.phaseBanks : divisor));
    }
}
