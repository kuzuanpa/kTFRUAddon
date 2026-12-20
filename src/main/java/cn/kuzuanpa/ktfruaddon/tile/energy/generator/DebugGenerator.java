/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.

 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 *
 */


package cn.kuzuanpa.ktfruaddon.tile.energy.generator;

import cn.kuzuanpa.ktfruaddon.api.tile.IMeterDetectable;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.IMachineMeter;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControlComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineMeterComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import gregapi.code.TagData;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import gregapi.tileentity.base.TileEntityBase09FacingSingle;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.util.UT;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static gregapi.data.CS.*;

public class DebugGenerator extends TileEntityBase09FacingSingle implements ITileEntityEnergy, IMeterDetectable, IMachineStatus, IWailaTile, ITileEntitySwitchableOnOff, IMachineMeter {
    public long mRate = 0, mAmount = 1;
    public TagData mEnergyTypeEmitted = TD.Energy.EU;
    public static final TagData[] availEmitEnergy = {TD.Energy.EU,TD.Energy.RU,TD.Energy.KU,TD.Energy.HU,TD.Energy.LU,TD.Energy.RF,TD.Energy.QU,TD.Energy.CU,TD.Energy.MU,TD.Energy.TU,TD.Energy.NU,TD.Energy.AU, };
    public int emitPointer;
    ArrayList<MeterData> receivedEnergyList = new ArrayList<>(), receivedEnergyListLast = new ArrayList<>();
    @Override
    public void writeToNBT2(NBTTagCompound aNBT) {
        control.writeToNBT(aNBT);
        super.writeToNBT2(aNBT);
        UT.NBT.setNumber(aNBT,NBT_OUTPUT, mRate);
        UT.NBT.setNumber(aNBT,NBT_OUTPUT+".amount",mAmount);
        UT.NBT.setNumber(aNBT,NBT_ENERGY_EMITTED,emitPointer);
    }

    @Override
    public void readFromNBT2(NBTTagCompound aNBT) {
        control.readFromNBT(aNBT);
        super.readFromNBT2(aNBT);
        mRate = aNBT.getLong(NBT_OUTPUT);
        mAmount = aNBT.getLong(NBT_OUTPUT+".amount");
        emitPointer = aNBT.getInteger(NBT_ENERGY_EMITTED);

        if(emitPointer < availEmitEnergy.length)mEnergyTypeEmitted=availEmitEnergy[emitPointer];
        else emitPointer=0;

    }

    @Override
    public void onTick2(long aTimer, boolean aIsServerSide) {
        if (aIsServerSide && !getStateOnOff()) return;
        if (aIsServerSide) {
            meter.emitEnergyToNetwork(mEnergyTypeEmitted, mRate, mAmount, this);
            receivedEnergyListLast = receivedEnergyList;
            receivedEnergyList = new ArrayList<>();
        }
    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        super.addToolTips(aList, aStack, aF3_H);
        aList.add("Debug use Only");
        aList.add("Emits selected energy (Front)");
        aList.add("Absorbs any energy (any but Front)");
        aList.add("Tools:");
        aList.add("screw driver: change energy type");
        aList.add("soft hammer: rate = 0");
        aList.add("monkey wrench: rate += 1");
        aList.add("axe: rate += 100");
        aList.add("crowbar: rate += 1000");
        aList.add("cutter: rate -= 1");
        aList.add("chisel: rate -= 100");
        aList.add("knife: rate -= 1000");
        aList.add("saw: ampere += 1");
        aList.add("plunger: ampere -= 1");
    }

    public final static IIconContainer sTextureSides = new Textures.BlockIcons.CustomIcon("machines/generators/debug/base");
    private static final IIconContainer OUTPUT = new Textures.BlockIcons.CustomIcon("machines/generators/debug/front");
    @Override
    public ITexture getTexture2(Block aBlock, int aRenderPass, byte aSide, boolean[] aShouldSideBeRendered) {
        if (!aShouldSideBeRendered[aSide]) return null;
        ITexture base = BlockTextureDefault.get(sTextureSides, mRGBa);
        return aSide == mFacing ? BlockTextureMulti.get(base, BlockTextureDefault.get(OUTPUT)) : base;
    }

    @Override
    public long onToolClick2(String aTool, long aRemainingDurability, long aQuality, Entity aPlayer, List<String> aChatReturn, IInventory aPlayerInventory, boolean aSneaking, ItemStack aStack, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.of(this).handleMeterTool(aTool, aChatReturn)) return 1;
        if (isServerSide() && gregapi.data.CS.TOOL_magnifyingglass.equals(aTool) && aChatReturn != null) {
            MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
            return 1;
        }
        long rReturn = super.onToolClick2(aTool, aRemainingDurability, aQuality, aPlayer, aChatReturn, aPlayerInventory, aSneaking, aStack, aSide, aHitX, aHitY, aHitZ);
        if (rReturn > 0) return rReturn;

        if (isClientSide()) return 0;

        if(aTool.equals(TOOL_screwdriver)){
            if(emitPointer + 1 < availEmitEnergy.length)emitPointer++;
            else emitPointer=0;
            mEnergyTypeEmitted=availEmitEnergy[emitPointer];
        }
        if(aTool.equals(TOOL_softhammer)){
            mRate=0;
        }
        if(aTool.equals(TOOL_monkeywrench)){
            mRate+=1;
        }
        if(aTool.equals(TOOL_axe)){
            mRate+=100;
        }
        if(aTool.equals(TOOL_crowbar)){
            mRate+=1000;
        }
        if(aTool.equals(TOOL_cutter)){
            mRate-=1;
        }
        if(aTool.equals(TOOL_chisel)){
            mRate-=100;
        }
        if(aTool.equals(TOOL_knife)){
            mRate-=1000;
        }
        if(aTool.equals(TOOL_saw)){
            mAmount+=1;
        }
        if(aTool.equals(TOOL_plunger)){
            mAmount-=1;
        }
        if (aChatReturn != null) {
            IMeterDetectable.sendReceiveEmitMessage(receivedEnergyListLast,mEnergyTypeEmitted, mRate, mAmount, aChatReturn);
        }
        if (getFacingTool() != null && aTool.equals(getFacingTool())) {byte aTargetSide = UT.Code.getSideWrenching(aSide, aHitX, aHitY, aHitZ); if (getValidSides()[aTargetSide]) {byte oFacing = mFacing; mFacing = aTargetSide; updateClientData(); causeBlockUpdate(); onFacingChange(oFacing); return 10000;}}
        return 0;
    }

    protected long doInjectUnmetered(TagData aEnergyType, byte aSide, long aSize, long aAmount, boolean aDoInject) {
        receivedEnergyList.add(new MeterData(aEnergyType,aSize,aAmount));
        return aAmount;
    }

    @Override public boolean isEnergyType(TagData aEnergyType, byte aSide, boolean aEmitting) {return aEmitting && aEnergyType == mEnergyTypeEmitted;}

    @Override public boolean isEnergyAcceptingFrom(TagData aEnergyType, byte aSide, boolean aTheoretical) {return true; }
    @Override public boolean isEnergyEmittingTo(TagData aEnergyType, byte aSide, boolean aTheoretical) {return aSide == mFacing && super.isEnergyEmittingTo(aEnergyType, aSide, aTheoretical);}
    @Override public long getEnergyOffered(TagData aEnergyType, byte aSide, long aSize) {return mRate;}
    @Override public long getEnergySizeOutputRecommended(TagData aEnergyType, byte aSide) {return mRate;}
    @Override public long getEnergySizeOutputMin(TagData aEnergyType, byte aSide) {return mRate;}
    @Override public long getEnergySizeOutputMax(TagData aEnergyType, byte aSide) {return mRate;}
    @Override public Collection<TagData> getEnergyTypes(byte aSide) {return mEnergyTypeEmitted.AS_LIST;}

    @Override public String getTileEntityName() {return "ktfru.multitileentity.generator.debug";}
    @Override
    public boolean canDrop(int aSlot) {
        return false;
    }

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }


    public final MachineControlComponent control = new MachineControlComponent(this, this::updateClientData);
    @Override public boolean getStateOnOff() {return control.getStateOnOff();}
    @Override public boolean setStateOnOff(boolean on) {control.setStateOnOff(on); markDirty(); return getStateOnOff();}


    @Override public boolean isRunningPossible() {return mRate > 0 && mAmount > 0;}
    @Override public boolean isRunning() {return getStateOnOff() && (mRate > 0 && mAmount > 0);}


    protected final MachineMeterComponent meter = new MachineMeterComponent(this);
    @Override public IMeterDetectable.MeterData[] getMeterReceived() {return meter.getMeterReceived();}
    @Override public IMeterDetectable.MeterData[] getMeterEmitted() {return meter.getMeterEmitted();}


    @Override public long doInject(TagData type, byte side, long size, long amount, boolean inject) {
        long accepted = doInjectUnmetered(type, side, size, amount, inject);
        if (inject) meter.received(type, size, accepted);
        return accepted;
    }

}
