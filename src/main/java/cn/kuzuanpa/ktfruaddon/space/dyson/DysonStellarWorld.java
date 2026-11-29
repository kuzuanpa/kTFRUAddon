package cn.kuzuanpa.ktfruaddon.space.dyson;

import zmaster587.advancedRocketry.world.provider.WorldProviderSun;

/** AR renders the stellar world while the Addon owns its construction chunks. */
public final class DysonStellarWorld extends WorldProviderSun {
    @Override public String getSaveFolder() {return "ktfruDyson/DIM" + dimensionId;}
}
