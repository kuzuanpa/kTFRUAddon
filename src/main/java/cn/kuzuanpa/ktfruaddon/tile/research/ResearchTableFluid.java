/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.research;

import cn.kuzuanpa.ktfruaddon.api.research.ResearchProject;
import cn.kuzuanpa.ktfruaddon.api.research.task.FluidConsumeTaskSimple;
import gregapi.data.LH;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import gregapi.tileentity.ITileEntityFunnelAccessible;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fluids.IFluidHandler;
import net.minecraftforge.fluids.IFluidTank;

import java.util.List;

public class ResearchTableFluid extends ResearchTableBase implements IFluidHandler, ITileEntityFunnelAccessible {
    public static final int ID = 9818;
    private static final IIconContainer BASE = new Textures.BlockIcons.CustomIcon("machines/research/monitor/base");
    private static final IIconContainer FRONT = new Textures.BlockIcons.CustomIcon("machines/research/table/fluid/front");

    static {
        LH.add("ktfru.research.fluid.input", "Place next to a research monitor or a linked research table. Feed requested fluids with a pipe or funnel.");
        LH.add("ktfru.research.task.fluid", "Submit %2$d mB of %1$s");
    }

    /** Presents an input to fluid providers while consuming only what the current project needs. */
    private final IFluidTank input = new FluidTank(64000) {
        @Override
        public int fill(FluidStack fluid, boolean commit) {
            return submit(fluid, commit);
        }
    };
    private final IFluidTank[] tanks = {input};

    private int submit(FluidStack fluid, boolean commit) {
        if (fluid == null || fluid.amount <= 0 || !isServerSide()) return 0;
        ResearchProject project = getCurrentProject();
        if (project == null || !project.isUnlocked || project.isCompleted) return 0;
        synchronized (project) {
            return (int) tryPromoteCurrentProjectProgress(FluidConsumeTaskSimple.class, fluid, !commit);
        }
    }

    @Override protected IFluidTank getFluidTankFillable2(byte side, FluidStack fluid) {
        return fluid != null && submit(new FluidStack(fluid.getFluid(), 1), false) == 1 ? input : null;
    }

    @Override protected IFluidTank[] getFluidTanks2(byte side) {return tanks;}
    @Override public int funnelFill(byte side, FluidStack fluid, boolean commit) {return submit(fluid, commit);}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.research.table.fluid";}

    @Override
    public void addToolTips(List<String> tips, ItemStack stack, boolean debug) {
        super.addToolTips(tips, stack, debug);
        tips.add(LH.get("ktfru.research.fluid.input"));
    }

    @Override
    public ITexture getTexture2(Block block, int pass, byte side, boolean[] visible) {
        if (!visible[side]) return null;
        ITexture base = BlockTextureDefault.get(BASE, mRGBa);
        return side == mFacing ? BlockTextureMulti.get(base, BlockTextureDefault.get(FRONT)) : base;
    }
}
