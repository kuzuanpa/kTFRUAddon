/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 */
package cn.kuzuanpa.ktfruaddon.api.recipe;

import cn.kuzuanpa.ktfruaddon.api.material.prefix.prefixList;
import gregapi.data.FL;
import gregapi.data.IL;
import gregapi.data.LH;
import gregapi.data.MT;
import gregapi.data.OP;
import gregapi.gui.Slot_Base;
import gregapi.gui.Slot_Whitelist;
import gregapi.oredict.OreDictMaterial;
import gregapi.random.IHasWorldAndCoords;
import gregapi.recipes.Recipe;
import gregapi.tileentity.ITileEntityInventoryGUI;
import gregapi.util.OM;
import gregapi.util.ST;
import gregapi.util.UT;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

import java.util.HashMap;
import java.util.Map;

import static gregapi.data.CS.*;

/**
 * Reads the same molecular scan data as GT6's Replicator and turns it into a
 * quantum-organic recipe. The scan stick is a reusable special-slot program,
 * not an ingredient.
 */
public class RecipeMapQuantumOrganic extends Recipe.RecipeMap {
    public static final class Target {
        public final OreDictMaterial material;
        public final int tier;
        public final OreDictMaterial extra;
        public final ItemStack usb;
        public final Recipe recipe;

        private Target(OreDictMaterial aMaterial, int aTier, OreDictMaterial aExtra, ItemStack aUsb, Recipe aRecipe) {
            material = aMaterial;
            tier = aTier;
            extra = aExtra;
            usb = aUsb;
            recipe = aRecipe;
        }
    }

    private static final Map<Integer, Target> TARGETS = new HashMap<>();

    static {
        LH.add("ktfru.organic.slot.scan", "T3 molecular scan data stick");
    }

    public RecipeMapQuantumOrganic() {
        super(null, "ktfru.recipe.quantum.molecule", "Molecule Operator", null, 0, 1,
                RES_PATH_GUI + "machines/Default", 8, 2, 1, 2, 2, 1, 1, 1, "", 1, "",
                F, F, T, F, F, F, T, T);
    }

    public static void addTarget(OreDictMaterial aMaterial, int aTier, OreDictMaterial aExtra) {
        if (aMaterial == null || aMaterial.mID <= 0) return;
        ItemStack tOutput = canonicalOutput(aMaterial);
        FluidStack tFluidOutput = tOutput == null ? canonicalFluidOutput(aMaterial) : null;
        if (tOutput == null && tFluidOutput == null) return;

        ItemStack tUsb = scanData(aMaterial);
        ItemStack[] tInputs = aExtra == null
                ? ST.array(prefixList.AbsolutelyPureDust.mat(MT.C, aTier), prefixList.AbsolutelyPureDust.mat(MT.N, aTier), prefixList.AbsolutelyPureDust.mat(MT.S, aTier))
                : ST.array(prefixList.AbsolutelyPureDust.mat(MT.C, aTier), prefixList.AbsolutelyPureDust.mat(MT.N, aTier), prefixList.AbsolutelyPureDust.mat(MT.S, aTier), prefixList.AbsolutelyPureDust.mat(aExtra, aTier));
        FluidStack[] tFluidInputs = FL.array(FL.Water.make(1000L * aTier));
        ItemStack[] tOutputs = tOutput == null ? ZL_IS : ST.array(tOutput);
        FluidStack[] tFluidOutputs = tFluidOutput == null ? ZL_FS : FL.array(tFluidOutput);
        long tDuration = 512L << (2 * (aTier - 1));

        Recipe tRecipe = new Recipe(F, F, F, tInputs, tOutputs, tUsb, ZL_LONG, tFluidInputs, tFluidOutputs, tDuration, 128, 0);
        TARGETS.put((int)aMaterial.mID, new Target(aMaterial, aTier, aExtra, tUsb, tRecipe));

        Recipe tDisplay = tRecipe.copy();
        tDisplay.mFakeRecipe = T;
        tDisplay.mSpecialItems = tUsb;
        // The target material lives in the scan stick's NBT, not in the feed
        // arrays. These are NEI samples, so GT's input-only collision detector
        // must not reject them as duplicates; findRecipe resolves one target.
        recipeMaps.QuantumMoleculeOperator.addFakeRecipe(F, tDisplay);
    }

    public static Target getTarget(ItemStack aScan) {
        OreDictMaterial tMaterial = scannedMaterial(aScan);
        return tMaterial == null ? null : TARGETS.get((int)tMaterial.mID);
    }

    public static OreDictMaterial scannedMaterial(ItemStack aScan) {
        if (!isScanData(aScan)) return null;
        short tID = aScan.getTagCompound().getCompoundTag(NBT_USB_DATA).getShort(NBT_REPLICATOR_DATA);
        return tID > 0 && tID < OreDictMaterial.MATERIAL_ARRAY.length ? OreDictMaterial.MATERIAL_ARRAY[tID] : null;
    }

    public static boolean isScanData(ItemStack aStack) {
        if (!OM.is_(OD_USB_STICKS[3], aStack) || !aStack.hasTagCompound()) return F;
        NBTTagCompound tTag = aStack.getTagCompound();
        return tTag.getByte(NBT_USB_TIER) == 3 && tTag.getCompoundTag(NBT_USB_DATA).hasKey(NBT_REPLICATOR_DATA);
    }

    private static ItemStack scanData(OreDictMaterial aMaterial) {
        ItemStack tUsb = IL.USB_Stick_3.get(1);
        NBTTagCompound tTag = UT.NBT.make();
        tTag.setTag(NBT_USB_DATA, UT.NBT.makeShort(NBT_REPLICATOR_DATA, aMaterial.mID));
        tTag.setByte(NBT_USB_TIER, (byte)3);
        tUsb.setTagCompound(tTag);
        return tUsb;
    }

    private static ItemStack canonicalOutput(OreDictMaterial aMaterial) {
        if (aMaterial.mPriorityPrefix != null) {
            ItemStack tOutput = aMaterial.mPriorityPrefix.mat(aMaterial, 1);
            if (ST.valid(tOutput)) return tOutput;
        }
        ItemStack tOutput = OP.gem.mat(aMaterial, 1);
        if (ST.invalid(tOutput)) tOutput = OP.plateGem.mat(aMaterial, 1);
        if (ST.invalid(tOutput)) tOutput = OP.ingot.mat(aMaterial, 1);
        if (ST.invalid(tOutput)) tOutput = OP.plate.mat(aMaterial, 1);
        if (ST.invalid(tOutput)) tOutput = OP.nugget.mat(aMaterial, 9);
        if (ST.invalid(tOutput)) tOutput = OP.chunkGt.mat(aMaterial, 4);
        if (ST.invalid(tOutput)) tOutput = OP.dust.mat(aMaterial, 1);
        if (ST.invalid(tOutput)) tOutput = OP.dustTiny.mat(aMaterial, 9);
        if (ST.invalid(tOutput)) tOutput = OP.dustSmall.mat(aMaterial, 4);
        if (ST.invalid(tOutput)) tOutput = OP.stick.mat(aMaterial, 2);
        return ST.valid(tOutput) ? tOutput : null;
    }

    private static FluidStack canonicalFluidOutput(OreDictMaterial aMaterial) {
        FluidStack tOutput = aMaterial.liquid(U, F);
        if (FL.zero(tOutput)) tOutput = aMaterial.gas(U, F);
        if (FL.zero(tOutput)) tOutput = aMaterial.plasma(U, F);
        return FL.nonzero(tOutput) ? tOutput : null;
    }

    @Override
    public Recipe findRecipe(IHasWorldAndCoords aTileEntity, Recipe aRecipe, boolean aNotUnificated, long aSize,
                             ItemStack aSpecialSlot, FluidStack[] aFluids, ItemStack... aInputs) {
        ItemStack tScan = isScanData(aSpecialSlot) ? aSpecialSlot : null;
        if (tScan == null && aInputs != null) {
            for (ItemStack tInput : aInputs) if (isScanData(tInput)) {tScan = tInput; break;}
        }
        Target tTarget = tScan == null ? null : getTarget(tScan);
        return tTarget == null ? null : tTarget.recipe;
    }

    @Override
    public boolean containsInput(ItemStack aStack, IHasWorldAndCoords aTileEntity, ItemStack aSpecialSlot) {
        return isScanData(aStack) || super.containsInput(aStack, aTileEntity, aSpecialSlot);
    }

    @Override
    public Slot_Base getSpecialSlot(ITileEntityInventoryGUI aInventory, int aIndex, int aX, int aY) {
        return new Slot_Whitelist(aInventory, aIndex, aX, aY, IL.USB_Stick_3.get(1))
                .setTooltip("ktfru.organic.slot.scan", LH.Chat.WHITE);
    }
}
