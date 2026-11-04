package cn.kuzuanpa.ktfruaddon.api.tile.storage;

import gregapi.data.MT;
import gregapi.data.OP;
import gregapi.oredict.OreDictItemData;
import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictPrefix;
import gregapi.util.OM;
import net.minecraft.item.ItemStack;

/** Exact prefix whitelist: other dust-like prefixes, ingot blocks and tagged items are excluded. */
public final class DustForms {
    public static final OreDictPrefix[] PREFIXES = {OP.blockDust, OP.dust, OP.dustSmall, OP.dustTiny, OP.dustDiv72};
    public static final int COUNT = 5, NORMAL = 1;
    private DustForms() {}

    public static OreDictItemData data(ItemStack stack) {
        if (stack == null || stack.hasTagCompound()) return null;
        OreDictItemData data = OM.data_(stack);
        if (data == null || data.mMaterial == null || data.mMaterial.mMaterial == null
                || data.mMaterial.mMaterial == MT.NULL || data.mMaterial.mMaterial.mID < 0 || data.mByProducts.length != 0) return null;
        for (OreDictPrefix prefix : PREFIXES) {
            if (data.mPrefix == prefix && data.mMaterial.mAmount == prefix.mAmount) return data;
        }
        return null;
    }

    public static ItemStack stack(short material, int form) {
        if (material < 0 || material >= OreDictMaterial.MATERIAL_ARRAY.length || form < 0 || form >= COUNT) return null;
        OreDictMaterial mat = OreDictMaterial.MATERIAL_ARRAY[material];
        ItemStack stack = mat == null ? null : PREFIXES[form].mat(mat, 1);
        OreDictItemData data = data(stack);
        return data != null && data.mMaterial.mMaterial.mID == material && data.mPrefix == PREFIXES[form] ? stack : null;
    }
}
