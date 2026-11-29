package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.api.tile.IResearchDatabase;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import gregapi.old.Textures;
import gregapi.render.IIconContainer;

import java.util.UUID;

public final class DysonDockingStation extends DysonNodeStation {
    private static final IIconContainer FRONT = new Textures.BlockIcons.CustomIcon("machines/dyson/receiver");

    @Override public boolean isAssembly() {return false;}
    @Override protected long capacity() {return 0;}
    @Override protected IIconContainer frontTexture() {return FRONT;}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.space.dyson.dock";}

    public boolean matchesDock(UUID id, int target) {
        return id != null && id.equals(station) && star == target && target == localStar() && getStateOnOff()
                && IResearchDatabase.isResearchUnlockedAdjacent(this, DysonResearch.STRUCTURE);
    }
}
