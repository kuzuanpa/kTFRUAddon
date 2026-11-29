package cn.kuzuanpa.ktfruaddon.api.tile;

import cn.kuzuanpa.ktfruaddon.api.code.ItemType;

import java.util.UUID;

public interface IResearchDatabase {
    public boolean isItemUnlocked(ItemType stack);

    default UUID getDysonResearch(int printId) {return null;}
}
