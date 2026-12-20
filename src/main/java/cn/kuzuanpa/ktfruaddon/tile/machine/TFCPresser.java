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

import cn.kuzuanpa.ktfruaddon.api.tile.IMeterDetectable;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.IMachineMeter;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControlComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineMeterComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.client.render.TESRTFCPresser;
import com.bioxx.tfc.Core.GTRecipes;
import com.bioxx.tfc.TileEntities.TEAnvil;
import com.bioxx.tfc.api.Crafting.AnvilReq;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregapi.code.TagData;
import gregapi.cover.ICover;
import gregapi.data.MT;
import gregapi.data.OP;
import gregapi.data.TD;
import gregapi.network.INetworkHandler;
import gregapi.render.ITexture;
import gregapi.tileentity.base.TileEntityBase09FacingSingle;
import gregapi.tileentity.data.ITileEntityProgress;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.energy.ITileEntityEnergyDataCapacitor;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.util.OM;
import gregapi.util.ST;
import gregapi.util.UT;
import gregapi.util.WD;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;

import java.util.Collection;
import java.util.List;

import static gregapi.data.CS.*;

public class TFCPresser extends TileEntityBase09FacingSingle implements ITileEntityEnergy, IMachineStatus, IWailaTile, ITileEntitySwitchableOnOff, ITileEntityEnergyDataCapacitor, ITileEntityProgress, IMachineMeter {

    public boolean isAnvilLevelEnough = false, displayedParticles = false;
    public long mEnergy = 0;
    public byte raisingTimer = -41;
    private byte lastSentTimer = raisingTimer;
    public float TESRRasingTimer = -41;
    public float prevTESRRasingTimer = -41;
    public int mCost = 16;
    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return AxisAlignedBB.getBoundingBox(xCoord, yCoord - 1, zCoord, xCoord + 1, yCoord + 2, zCoord + 1);
    }

    public String getTileEntityName() {
        return "ktfru.multitileentity.machine.tfc.presser";
    }

    public boolean[] getValidSides() {
        return SIDES_HORIZONTAL;
    }

    @Override
    public void onTick2(long aTimer, boolean isServerside) {
        if (!isServerside) {
            prevTESRRasingTimer = TESRRasingTimer;
            if (raisingTimer > -40) TESRRasingTimer += (raisingTimer + 1 - TESRRasingTimer) * 0.330078125F;
            else TESRRasingTimer = raisingTimer;
            if (raisingTimer == 1 && !displayedParticles) {
                ItemStack particle = OP.ingotDouble.mat(MT.Fe, 0);
                worldObj.spawnParticle("iconcrack_" + ST.id(particle) + "_" + ST.meta(particle),
                        xCoord + 0.5, yCoord - 0.5, zCoord + 0.5, rng(10) / 50F - 0.1F, 0.1, rng(10) / 50F - 0.1F);
            }
            displayedParticles = raisingTimer == 1;
            return;
        }
        if (!getStateOnOff()) return;
        //auto output
        if(OP.plate.contains(slot(0)) && WD.te(worldObj,xCoord,yCoord-2,zCoord,false)!=null && ST.move(delegator(SIDE_BOTTOM), new DelegatorTileEntity<>(WD.te(worldObj,xCoord,yCoord-2,zCoord,false),SIDE_TOP)) != 0) slotKill(0);
        if(mEnergy>mCost)mEnergy -= mCost;
        if(raisingTimer > 0){
            if(mEnergy < mCost)return;
            displayedParticles = false;
            raisingTimer ++;
            if(raisingTimer >= 40)raisingTimer = -41;
            return;
        }

        TileEntity te = worldObj.getTileEntity(xCoord, yCoord -1, zCoord);
        if(!(te instanceof TEAnvil)){
            isAnvilLevelEnough=false;
            return;
        }
        int anvilLevel = ((TEAnvil) te).anvilTier;
        if(raisingTimer >= -1){
            processItem(anvilLevel);
            raisingTimer = 1;
            return;
        }
        if(raisingTimer >= -40) {
            raisingTimer++;
            return;
        }
        if(slotHas(0) && isItemProcessable(anvilLevel))raisingTimer = -40;
    }

    public boolean isItemProcessable(int anvilLevel){
        AnvilReq req = GTRecipes.getAnvilReqFromMaterial(OM.data(slot(0)).mMaterial.mMaterial);
        isAnvilLevelEnough = anvilLevel >= req.Tier;

        return OP.ingotDouble.contains(slot(0)) && isAnvilLevelEnough;
    }
    public void processItem(int anvilLevel){
        if(OP.ingotDouble.contains(slot(0)) && anvilLevel >= GTRecipes.getAnvilReqFromMaterial(OM.data(slot(0)).mMaterial.mMaterial).Tier){
            setInventorySlotContents(0, OP.plate.mat(OM.data(slot(0)).mMaterial.mMaterial, 1));
            UT.Sounds.send(SFX.MC_BREAK, (TileEntity) this);
        }
    }

    @Override
    public boolean isEnergyAcceptingFrom(TagData aEnergyType, byte aSide, boolean aTheoretical) {
        return aEnergyType.equals(TD.Energy.RU);
    }

    protected long doInjectUnmetered(TagData aEnergyType, byte aSide, long aSize, long aAmount, boolean aDoInject) {
        if (!getStateOnOff()) return 0;
        if(!aEnergyType.equals(TD.Energy.RU))return 0;
        if(Math.abs(aSize) > 64)overcharge(8, aEnergyType);
        long tInput = Math.min(mCost*4L - mEnergy, aSize * aAmount), tConsumed = Math.min(aAmount, (tInput/aSize) + (tInput%aSize!=0?1:0));
        if (aDoInject) mEnergy += tConsumed * Math.abs(aSize);
        return tConsumed;
    }

    @Override
    public long onToolClick2(String aTool, long aRemainingDurability, long aQuality, Entity aPlayer, List<String> aChatReturn, IInventory aPlayerInventory, boolean aSneaking, ItemStack aStack, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.of(this).handleMeterTool(aTool, aChatReturn)) return 1;
        if (isServerSide() && gregapi.data.CS.TOOL_magnifyingglass.equals(aTool) && aChatReturn != null) {
            MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
        }
        if(isServerSide() && aChatReturn!=null && aTool.equals(TOOL_magnifyingglass)){
            if(mEnergy < mCost)aChatReturn.add(String.format("energy seems not enough, You need at least %s RU/t to use it", mCost));
            if(OP.plate.contains(slot(0)))aChatReturn.add("no space to output, place a container under the anvil to auto output");
            if(!isAnvilLevelEnough)aChatReturn.add("anvil not exist or cannot handle this item.");
            if(aChatReturn.isEmpty())aChatReturn.add("working normally");
            if(slotHas(0))aChatReturn.add("Contents: "+slot(0).getDisplayName());
            return 1;
        }
        return super.onToolClick2(aTool, aRemainingDurability, aQuality, aPlayer, aChatReturn, aPlayerInventory, aSneaking, aStack, aSide, aHitX, aHitY, aHitZ);
    }

    @Override
    public boolean onBlockActivated3(EntityPlayer aPlayer, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, aPlayer)) return true;
            ItemStack aStack=aPlayer.getCurrentEquippedItem();
            if(aStack == null ){
                if(!slotHas(0)) return false;
                aPlayer.inventory.setInventorySlotContents(aPlayer.inventory.currentItem, slot(0));
                slotKill(0);
                return true;
            }else if (OP.ingotDouble.contains(aStack)){
                if (slotHas(0)) return false;
                ItemStack stack = aStack.copy();
                stack.stackSize = 1;
                setInventorySlotContents(0, stack);
                aStack.stackSize-=1;
                if(aStack.stackSize==0)aPlayer.inventory.setInventorySlotContents(aPlayer.inventory.currentItem, null);
                return T;
            }

        return false;
    }

    @Override
    public boolean allowCover(byte aSide, ICover aCover) {
        return false;
    }

    @Override
    public boolean isSurfaceOpaque2(byte aSide) {
        return false;
    }

    @Override
    public boolean addDefaultCollisionBoxToList() {
        return true;
    }

    @Override
    public int getLightOpacity(){
        return 1;
    }

    @Override @SideOnly(Side.CLIENT)
    public boolean renderBlock(Block aBlock, RenderBlocks aRenderer, IBlockAccess aWorld, int x, int y, int z) {
        return TESRTFCPresser.bake(aRenderer, aWorld, x, y, z, mFacing);
    }

    @Override @SideOnly(Side.CLIENT)
    public boolean renderItem(Block aBlock, RenderBlocks aRenderer) {
        return TESRTFCPresser.renderItem(mFacing);
    }
    @Override
    public ITexture getTexture2(Block aBlock, int aRenderPass, byte aSide, boolean[] aShouldSideBeRendered) {
        return null;
    }

    @Override
    public boolean onTickCheck(long aTimer) {
        return super.onTickCheck(aTimer) || raisingTimer != lastSentTimer;
    }

    @Override
    public void onTickChecked(long aTimer) {
        super.onTickChecked(aTimer);
        lastSentTimer = raisingTimer;
    }

    @Override
    public boolean receiveDataByte(byte aData, INetworkHandler aNetworkHandler) {
        super.receiveDataByte(aData, aNetworkHandler);
        // Only the moving rod changed. Full packets still update facing and invalidate terrain.
        return false;
    }

    @Override
    public byte getVisualData() {
        return raisingTimer;
    }

    @Override
    public void setVisualData(byte aData) {
        raisingTimer = aData;
    }

    //Inventory
    @Override public ItemStack[] getDefaultInventory(NBTTagCompound aNBT) {return new ItemStack[1];}
    @Override public boolean canDrop(int aInventorySlot) {return T;}

    @Override
    public int getInventoryStackLimit() {
        return 1;
    }

    private static final int[] ACCESSIBLE_SLOTS = new int[] {0};

    @Override public int[] getAccessibleSlotsFromSide2(byte aSide) {return ACCESSIBLE_SLOTS;}

    @Override public boolean canExtractItem2(int aSlot, ItemStack aStack, byte aSide) {
        return OP.plate.contains(slot(aSlot));
    }

    public final MachineControlComponent control = new MachineControlComponent(this, this::updateClientData);
    @Override public boolean getStateOnOff() {return control.getStateOnOff();}
    @Override public boolean setStateOnOff(boolean on) {control.setStateOnOff(on); markDirty(); return getStateOnOff();}


    @Override public void readFromNBT2(NBTTagCompound aNBT) {
        super.readFromNBT2(aNBT);
        control.readFromNBT(aNBT);
    }


    @Override public void writeToNBT2(NBTTagCompound aNBT) {
        super.writeToNBT2(aNBT);
        control.writeToNBT(aNBT);
    }


    @Override public boolean isRunningPossible() {return slotHas(0);}
    @Override public boolean isRunning() {return getStateOnOff() && (raisingTimer >= -40 && mEnergy >= mCost);}


    @Override public boolean isEnergyCapacitorType(TagData type, byte side) {return type == gregapi.data.TD.Energy.RU;}
    @Override public Collection<TagData> getEnergyCapacitorTypes(byte side) {return gregapi.data.TD.Energy.RU.AS_LIST;}
    @Override public long getEnergyStored(TagData type, byte side) {return isEnergyCapacitorType(type, side) ? mEnergy : 0;}
    @Override public long getEnergyCapacity(TagData type, byte side) {return isEnergyCapacitorType(type, side) ? mCost * 2L : 0;}


    @Override public long getProgressValue(byte side) {return raisingTimer >= -40 ? raisingTimer + 40 : 0;}
    @Override public long getProgressMax(byte side) {return 80;}


    protected final MachineMeterComponent meter = new MachineMeterComponent(this);
    @Override public IMeterDetectable.MeterData[] getMeterReceived() {return meter.getMeterReceived();}
    @Override public IMeterDetectable.MeterData[] getMeterEmitted() {return meter.getMeterEmitted();}


    @Override public long doInject(TagData type, byte side, long size, long amount, boolean inject) {
        long accepted = doInjectUnmetered(type, side, size, amount, inject);
        if (inject) meter.received(type, size, accepted);
        return accepted;
    }

}
