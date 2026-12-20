package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import gregapi.data.LH;
import gregapi.old.Textures;
import gregapi.render.IIconContainer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import java.util.List;

public final class DysonRadiator extends DysonPoweredService {
    private static final IIconContainer FRONT = new Textures.BlockIcons.CustomIcon("machines/dyson/radiator");
    @Override protected IIconContainer frontTexture() {return FRONT;}

    private double removed;
    @Override public String getTileEntityName() {return "ktfru.multitileentity.space.dyson.radiator";}
    @Override protected boolean service(DysonProjects projects) {removed = projects.cool(worldObj, xCoord, yCoord, zCoord); return removed > 0;}
    @Override public NBTTagCompound getWailaNBT(TileEntity tile, NBTTagCompound tag) {super.getWailaNBT(tile, tag); tag.setDouble("dysonCooling", running ? removed : 0); return tag;}
    @Override public List<String> getWailaBody(List<String> tips, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        super.getWailaBody(tips, accessor, config); tips.add(String.format(LH.get("ktfru.dyson.radiator.cooling"), accessor.getNBTData().getDouble("dysonCooling"))); return tips;
    }
    @Override public void addToolTips(List<String> lines, ItemStack stack, boolean debug) {super.addToolTips(lines, stack, debug); lines.add(LH.get("ktfru.dyson.radiator.tooltip"));}
}
