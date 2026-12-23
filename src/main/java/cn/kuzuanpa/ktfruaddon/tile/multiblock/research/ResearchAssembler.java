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

package cn.kuzuanpa.ktfruaddon.tile.multiblock.research;

import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.IResearchDatabase;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.BlockPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cn.kuzuanpa.ktfruaddon.api.tile.util.utils;
import gregapi.data.CS;
import gregapi.data.LH;
import gregapi.data.MT;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.multiblocks.IMultiBlockInventory;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.util.WD;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.IFluidHandler;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.Collections;
import java.util.List;

import static gregapi.data.CS.*;

public class ResearchAssembler extends MultiResearchRequiredBasicMachine implements IMultiBlockInventory {
    private static final Design ALUMINIUM = new Design("assembler", workbench(18009));
    private static final Design TUNGSTENSTEEL = new Design("tungstensteel_assembler", workbench(18003));

    protected Design design() {return mMaterial == MT.TungstenSteel ? TUNGSTENSTEEL : ALUMINIUM;}

    // Structure
    @CheckStringLayout
    protected static IStringBaseStructure workbench(int wallId) {
        return new LayerStructure(StructureContext.Axis.Y).layerRule("AB")
                .fixedLayer('A',
                        " W",
                        "TW",
                        "WW"
                ).fixedLayer('B',
                        " W",
                        " W",
                        " W"
                )
                .where('T', new BlockPredicate(Blocks.crafting_table))
                .where('W', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, wallId, MultiTileEntityMultiBlockPart.EVERYTHING)))
                .setOffset(0, 0, 0);
    }

    @Override
    public boolean checkStructure2(ChunkCoordinates aClickedAt, Entity aPlayer, IInventory aInventory) {
        if (isClientSide() || !worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        StructureContext.StringBaseMode mode = aPlayer != null || aInventory != null
                ? StructureContext.StringBaseMode.SET : StructureContext.StringBaseMode.CHECK;
        return design().structure.checkStructure(new StructureContext(this, mode,
                worldObj, xCoord, yCoord, zCoord, mFacing, aPlayer, aInventory)) == null;
    }

    @Override
    public boolean onBlockActivated3(EntityPlayer aPlayer, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, aPlayer)) return true;
        if (!isServerSide()) return true;

        if (!mStructureOkay)
            aPlayer.addChatMessage(new ChatComponentText(LH.Chat.RED + LH.get(I18nHandler.STRUCTURE_ERR)));

        ItemStack equippedItem = aPlayer.getCurrentEquippedItem();
        if (equippedItem != null && equippedItem.getItem() instanceof ItemProjector) {
            design().structure.checkStructure(new StructureContext(this, StructureContext.StringBaseMode.PROJECT,
                    worldObj, xCoord, yCoord, zCoord, mFacing, aPlayer, null));
            return true;
        }
        return super.onBlockActivated3(aPlayer, aSide, aHitX, aHitY, aHitZ);
    }

    @Override public boolean isInsideStructure(int x, int y, int z) {return design().structure.isInsideStructure(this, mFacing, x, y, z);}

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        aList.add(LH.Chat.CYAN + LH.get(I18nHandler.HAS_PROJECTOR_STRUCTURE));
        aList.add(LH.Chat.WHITE + LH.get(design().hint));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.research_machine.database"));
        super.addToolTips(aList, aStack, aF3_H);
    }

    // I/O
    @Override
    public DelegatorTileEntity<IFluidHandler> getFluidOutputTarget(byte aSide, Fluid aOutput) {
        return null;
    }

    @Override
    public DelegatorTileEntity<TileEntity> getItemOutputTarget(byte aSide) {
        DelegatorTileEntity<TileEntity> te = WD.te(this.worldObj, utils.getRealX(mFacing,xCoord,3,0), this.yCoord , utils.getRealZ(mFacing,zCoord,3,0), mFacing, false);
        if (te == null || te.mTileEntity == null) return this.delegator(SIDE_INVALID);
        return new DelegatorTileEntity<>(te.mTileEntity, OPOS[aSide]);
    }

    @Override
    public DelegatorTileEntity<IInventory> getItemInputTarget(byte aSide) {
        return getAdjacentInventory(aSide);
    }

    @Override
    public DelegatorTileEntity<IFluidHandler> getFluidInputTarget(byte aSide) {
        return getAdjacentTank(SIDE_TOP);
    }

    // Icons
    private static final IIconContainer CASING = new Textures.BlockIcons.CustomIcon("machines/research/monitor/base");
    private static final IIconContainer RUNNING = new Textures.BlockIcons.CustomIcon("machines/research/running");

    protected static final class Design {
        final IStringBaseStructure structure;
        final String hint;
        final IIconContainer single, front, active, glow;
        Design(String name, IStringBaseStructure structure) {
            this.structure = structure;
            hint = "ktfru.research_machine." + name;
            String path = "machines/research/" + name + "/";
            single = new Textures.BlockIcons.CustomIcon(path + "single");
            front = new Textures.BlockIcons.CustomIcon(path + "front");
            active = new Textures.BlockIcons.CustomIcon(path + "active");
            glow = new Textures.BlockIcons.CustomIcon(path + "glow");
        }
    }

    @Override
    public boolean breakBlock() {
        setStateOnOff(T);
        CS.GarbageGT.trash(mTanksInput);
        CS.GarbageGT.trash(mTanksOutput);
        CS.GarbageGT.trash(mOutputItems);
        CS.GarbageGT.trash(mOutputFluids);
        return super.breakBlock();
    }

    @Override
    public ITexture getTexture2(Block aBlock, int aRenderPass, byte aSide, boolean[] aShouldSideBeRendered) {
        if (!mStructureOkay && !aShouldSideBeRendered[aSide]) return null;
        ITexture base = BlockTextureDefault.get(CASING, mRGBa);
        if (aSide != mFacing) return base;
        Design panel = design();
        if (!mStructureOkay) return BlockTextureMulti.get(base, BlockTextureDefault.get(panel.single));
        return BlockTextureMulti.get(base, BlockTextureDefault.get(mActive ? panel.active : panel.front),
                BlockTextureDefault.get(mActive ? panel.glow : mRunning ? RUNNING : null, true));
    }

    @Override
    public String getTileEntityName() {
        return "ktfru.multitileentity.multiblock.research.assembler";
    }

    @Override
    public List<IResearchDatabase> getDatabases() {
        TileEntity tile = WD.te(worldObj, new ChunkCoordinates(utils.getRealX(mFacing, xCoord, 0, 2), yCoord, utils.getRealZ(mFacing, zCoord, 0, 2)),false);
        if(tile instanceof IResearchDatabase)return Collections.singletonList(((IResearchDatabase) tile));
        return Collections.emptyList();
    }
}
