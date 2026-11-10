/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 */

package cn.kuzuanpa.ktfruaddon.tile.machine;

import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.recipe.IKortexHandler;
import cn.kuzuanpa.ktfruaddon.api.recipe.KortexWorker;
import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import gregapi.data.FL;
import gregapi.data.LH;
import gregapi.fluid.FluidTankGT;
import gregapi.network.INetworkHandler;
import gregapi.network.IPacket;
import gregapi.old.Textures;
import gregapi.recipes.Recipe;
import gregapi.render.*;
import gregapi.tileentity.data.ITileEntityProgress;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.util.UT;
import gregapi.util.WD;
import gregtech.tileentity.energy.reactors.MultiTileEntityReactorCore;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidTank;

import java.util.List;

import static gregapi.data.CS.*;

public class NuclearAttachmentNeutronLiquidBreeder extends MultiTileEntityReactorCore implements IKortexHandler, IMachineStatus, ITileEntityProgress, IWailaTile, ITileEntitySwitchableOnOff {
    public long mNeutrons = 0;
    public boolean mForcedStopped = false;
    public FluidTankGT mTankOutput = new FluidTankGT(64000);
    /** Recipe core; its input tank is the machine input, its "energy" is the neutrons gathered this tick. */
    public KortexWorker kortex;
    public IWailaInfoProvider tankInfoI, tankInfoO;

    // NBT
    @Override
    public void writeToNBT2(NBTTagCompound aNBT) {
        aNBT.setBoolean(NBT_STOPPED, mForcedStopped);
        super.writeToNBT2(aNBT);
        aNBT.setLong("neutrons", mNeutrons);
        kortex.writeToNBT(aNBT);
    }

    @Override
    public void readFromNBT2(NBTTagCompound aNBT) {
        mForcedStopped = aNBT.getBoolean(NBT_STOPPED);
        super.readFromNBT2(aNBT);
        mNeutrons = aNBT.getLong("neutrons");
        kortex = new KortexWorker(this, 0, recipeMaps.NeutronAbsorption, true);
        kortex.fluidInputs[0].setCapacity(mTanks[0].capacity());
        kortex.fluidOutputs[0].setCapacity(mTanks[1].capacity());
        kortex.fluidOutputs[1].setCapacity(mTankOutput.capacity());
        kortex.readFromNBT(aNBT);
        tankInfoI = new InfoTank(LH.get(I18nHandler.INPUT), "", kortex.fluidInputs);
        tankInfoO = new InfoTank(LH.get(I18nHandler.OUTPUT), "", mTanks[1], mTankOutput);
    }

    @Override
    protected IFluidTank getFluidTankFillable2(byte aSide, FluidStack aFluidToFill) {
        return kortex == null ? null : kortex.fluidInputs[0];
    }

    public int funnelFill(byte aSide, FluidStack aFluid, boolean aDoFill) {
        return kortex == null ? 0 : kortex.fluidInputs[0].fill(aFluid, aDoFill);
    }
    @Override
    public void onServerTickPost(boolean b) {
        if (mTankOutput.has()) FL.move(mTankOutput, WD.te(worldObj,xCoord,yCoord-1,zCoord,mFacing,false));

        long tNeutrons = mNeutrons;
        mNeutrons = 0;
        kortex.mEnergyStored = 0;
        kortex.mEnergyCapacity = 0;
        if (!mForcedStopped) {
            // Positive-EUt instant recipes spend mEnergyStored, not spare capacity.
            kortex.mEnergyStored = tNeutrons;
            kortex.mEnergyCapacity = tNeutrons;
            kortex.run();
        }
        kortex.mEnergyStored = 0;
        kortex.mEnergyCapacity = 0;
    }

    // Recipe bridge
    /** A run costs mEUt neutrons for each tick of mDuration, so the neutron budget limits the parallel runs. */
    @Override
    public int getMaxParallel(int aKortexID, long aEUT, long aDuration) {
        if (aEUT < 0 || aDuration < 0) return 0;
        Recipe tRecipe = kortex.findRecipe();
        if (tRecipe == null) return 0;
        long tMax = Integer.MAX_VALUE;
        for (int i = 0; i < tRecipe.mFluidOutputs.length && i < kortex.fluidOutputs.length; i++) {
            FluidStack tOutput = tRecipe.mFluidOutputs[i];
            if (tOutput == null || tOutput.amount <= 0) continue;
            FluidTankGT tTarget = i == 0 ? mTanks[1] : mTankOutput;
            if (!tTarget.isEmpty() && !tTarget.contains(tOutput)) return 0;
            tMax = Math.min(tMax, (tTarget.capacity() - tTarget.amount()) / tOutput.amount);
        }
        return (int) Math.min(tMax, Integer.MAX_VALUE);
    }

    @Override
    public void receiveOutputs(FluidTankGT[] fluidTanks, ItemStack[] items) {
        for (int i = 0; i < fluidTanks.length && i < 2; i++) transferFluid(fluidTanks[i], i == 0 ? mTanks[1] : mTankOutput);
    }

    private static void transferFluid(FluidTankGT aFrom, FluidTankGT aTo) {
        if (aFrom == null || aTo == null || !aFrom.has()) return;
        int tMoved = aTo.fill(aFrom.get(aFrom.amount()), T);
        if (tMoved > 0) aFrom.remove(tMoved);
    }

    private FluidTankGT getInputTank() {
        return kortex == null ? mTanks[0] : kortex.fluidInputs[0];
    }

    @Override
    public int getReactorRodNeutronReflection(int aSlot, int aNeutrons, boolean aModerated) {
        if(aModerated)return 0;
        mNeutrons += aNeutrons;
        return 0;
    }

    @Override
    public IPacket getClientDataPacket(boolean aSendAll) {
        FluidTankGT tInput = getInputTank();
        if (aSendAll) return getClientDataPacketByteArray(aSendAll, (byte) UT.Code.getR(mRGBa), (byte)UT.Code.getG(mRGBa), (byte)UT.Code.getB(mRGBa), getVisualData(), getDirectionData(), UT.Code.toByteS(FL.id_(tInput), 0), UT.Code.toByteS(FL.id_(tInput), 1)
                 );
        return getClientDataPacketByte(aSendAll, getVisualData());
    }

    @Override
    public boolean receiveDataByteArray(byte[] aData, INetworkHandler aNetworkHandler) {
        super.receiveDataByteArray(aData, aNetworkHandler);
        int i = 5;
        if (aData.length <= i) return T;
        FluidTankGT tInput = getInputTank();
        tInput.setFluid(FL.make(UT.Code.combine(aData[i++], aData[i++]), tInput.getCapacity()));
         return T;
    }

    public ITexture mTextures[] = new ITexture[15];

    @Override
    public int getRenderPasses2(Block aBlock, boolean[] aShouldSideBeRendered) {
        mTextures[ 0] = BlockTextureMulti.get(BlockTextureDefault.get(sColoreds[0], mRGBa), BlockTextureDefault.get(sOverlays[0]));
        mTextures[ 1] = BlockTextureMulti.get(BlockTextureDefault.get(sColoreds[1], mRGBa), BlockTextureDefault.get(sOverlays[1]));
        mTextures[ 2] = BlockTextureMulti.get(BlockTextureDefault.get(sColoreds[2], mRGBa), BlockTextureDefault.get(sOverlays[2]));
        mTextures[ 3] = BlockTextureMulti.get(BlockTextureDefault.get(sColoreds[3], mRGBa), BlockTextureDefault.get(sOverlays[3]));
        mTextures[ 4] = BlockTextureMulti.get(BlockTextureDefault.get(sColoreds[4], mRGBa), BlockTextureDefault.get(sOverlays[4]));
        mTextures[ 5] = BlockTextureMulti.get(BlockTextureDefault.get(sColoreds[5], mRGBa), BlockTextureDefault.get(sOverlays[5]));
        FluidTankGT tInput = getInputTank();
        mTextures[6] = (tInput.has() ? BlockTextureFluid.get(tInput) : null);

        return 7;
    }

    @Override
    public boolean usesRenderPass2(int aRenderPass, boolean[] aShouldSideBeRendered) {
        return aRenderPass < 6 || (aRenderPass == 6 && getInputTank().has());
    }

    @Override
    public boolean setBlockBounds2(Block aBlock, int aRenderPass, boolean[] aShouldSideBeRendered) {
        switch (aRenderPass) {
            case SIDE_X_NEG: return box(aBlock, PX_P[ 0], PX_P[ 0], PX_P[ 0], PX_N[14], PX_N[ 0], PX_N[ 0]);
            case SIDE_Y_NEG: return box(aBlock, PX_P[ 0], PX_P[ 0], PX_P[ 0], PX_N[ 0], PX_N[14], PX_N[ 0]);
            case SIDE_Z_NEG: return box(aBlock, PX_P[ 0], PX_P[ 0], PX_P[ 0], PX_N[ 0], PX_N[ 0], PX_N[14]);
            case SIDE_X_POS: return box(aBlock, PX_P[14], PX_P[ 0], PX_P[ 0], PX_N[ 0], PX_N[ 0], PX_N[ 0]);
            case SIDE_Y_POS: return box(aBlock, PX_P[ 0], PX_P[14], PX_P[ 0], PX_N[ 0], PX_N[ 0], PX_N[ 0]);
            case SIDE_Z_POS: return box(aBlock, PX_P[ 0], PX_P[ 0], PX_P[14], PX_N[ 0], PX_N[ 0], PX_N[ 0]);

            case 6: return box(aBlock, PX_P[ 2]+PX_OFFSET, PX_P[ 2], PX_P[ 2]+PX_OFFSET, PX_N[ 2]-PX_OFFSET, PX_N[ 2], PX_N[ 2]-PX_OFFSET);
        }
        return F;
    }

    @Override
    public ITexture getTexture2(Block aBlock, int aRenderPass, byte aSide, boolean[] aShouldSideBeRendered) {
        return aRenderPass < 6 && !ALONG_AXIS[aRenderPass][aSide] ? null : aRenderPass == mFacing ? mTextures[4] : aRenderPass == mSecondFacing ? mTextures[5] : aRenderPass >= 6 || aRenderPass < 2 ? mTextures[SIDES_VERTICAL[aSide] && aRenderPass != 10 && aRenderPass > 1 ? aRenderPass+5 : aRenderPass] : mTextures[isCovered((byte)aRenderPass) ? 3 : 2];
    }

    public static IIconContainer sColoreds[] = new IIconContainer[] {
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/colored/bottom"),
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/colored/top"),
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/colored/side1"),
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/colored/side2"),
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/colored/face1"),
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/colored/face2")
    }, sOverlays[] = new IIconContainer[] {
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/overlay/bottom"),
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/overlay/top"),
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/overlay/side1"),
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/overlay/side2"),
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/overlay/face1"),
            new Textures.BlockIcons.CustomIcon("machines/generators/reactor_core_2x2/overlay/face2")
    };

    @Override
    public List<IWailaInfoProvider> getWailaInfos(List<IWailaInfoProvider> list) {
        list.add(tankInfoI);
        list.add(tankInfoO);
        return list;
    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        if (kortex != null) kortex.addOverclockingToolTip(aList);
        super.addToolTips(aList, aStack, aF3_H);
    }

    @Override
    public String getTileEntityName() {
        return "ktfru.multitileentity.reactor.attachment.neutron_liquid_breeder";
    }

    @Override public KortexWorker[] getKortexWorkers() {return kortex == null ? NO_WORKERS : new KortexWorker[]{kortex};}


    @Override public long getProgressValue(byte side) {return kortex == null ? 0 : kortex.mProgress;}
    @Override public long getProgressMax(byte side) {return Math.max(1, kortex == null ? 0 : kortex.mMaxProgress);}


    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }


    @Override public boolean getStateOnOff() {return !mForcedStopped;}
    @Override public boolean setStateOnOff(boolean on) {mForcedStopped = !on; markDirty(); return on;}


    @Override public long onToolClick2(String tool, long durability, long quality, Entity player, List<String> lines, IInventory inventory, boolean sneaking, ItemStack stack, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && TOOL_magnifyingglass.equals(tool) && lines != null) MachineControl.of(this).getStatusReport().renderLines(lines);
        return super.onToolClick2(tool, durability, quality, player, lines, inventory, sneaking, stack, side, hitX, hitY, hitZ);
    }

}
