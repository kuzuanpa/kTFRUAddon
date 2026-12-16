package cn.kuzuanpa.ktfruaddon.tile.multiblock.parts;

import gregapi.code.TagData;
import gregapi.render.ITexture;
import net.minecraft.block.Block;

/** The scanner's TESR includes the rear power socket. */
public class ScannerEnergyModule extends ConditionPartEnergy {
    @Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.part.scanner.energy";}

    @Override
    public long doInject(TagData type, byte side, long size, long amount, boolean inject) {
        long used = super.doInject(type, side, size, amount, inject);
        if (inject) mEnergy = Math.min(mEnergy, mInputMax);
        return used;
    }

    @Override
    public void setDesign(int design) {
        if (design == mDesign) return;
        super.setDesign(design);
        updateClientData();
    }

    @Override public byte getVisualData() {return (byte)mDesign;}
    @Override public void setVisualData(byte data) {mDesign = data;}
    @Override public boolean isSurfaceOpaque2(byte side) {return mDesign == 0;}
    @Override public ITexture getTexture2(Block block, int pass, byte side, boolean[] visible) {
        return mDesign == 0 ? super.getTexture2(block, pass, side, visible) : null;
    }
}
