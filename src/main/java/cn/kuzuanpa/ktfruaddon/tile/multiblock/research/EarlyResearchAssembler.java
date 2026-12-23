package cn.kuzuanpa.ktfruaddon.tile.multiblock.research;

import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatusReport;
import gregapi.data.LH;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import java.util.List;

/**Low-voltage research assembly using a bronze workbench structure.*/
public class EarlyResearchAssembler extends ResearchAssembler implements IMachineStatus {
    private static final Design BRONZE = new Design("early_assembler", workbench(18010));

    @Override protected Design design() {return BRONZE;}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.research.assembler.early";}

    @Override
    public MachineStatus getStatusOverride() {
        if (mStopped || !mStructureOkay || mActive || mMaxProgress > 0) return null;
        if (getDatabases().isEmpty() || researchBlocked) return MachineStatus.CUSTOM;
        return null;
    }

    @Override
    public String getStatusDetail() {
        if (getStatusOverride() == null) return null;
        return LH.get(getDatabases().isEmpty() ? "ktfru.early_research_assembler.no_database" : "ktfru.early_research_assembler.research_locked");
    }

    @Override
    public boolean onBlockActivated3(EntityPlayer aPlayer, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, aPlayer)) return true;
        return super.onBlockActivated3(aPlayer, aSide, aHitX, aHitY, aHitZ);
    }


    @Override
    public IWailaInfoProvider[] getWailaInfos() {
        return new IWailaInfoProvider[]{IWailaTile.instanceInfoState, MachineStatusReport.WAILA_PROVIDER, IWailaTile.instanceInfoEnergyIORange};
    }

    @Override
    public NBTTagCompound getWailaNBT(TileEntity aTile, NBTTagCompound aNBT) {
        super.getWailaNBT(aTile, aNBT);
        MachineStatusReport.writeWaila(this, aNBT);
        return aNBT;
    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        aList.add(LH.Chat.WHITE + LH.get("ktfru.early_research_assembler.structure"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.early_research_assembler.io"));
        super.addToolTips(aList, aStack, aF3_H);
    }
}
