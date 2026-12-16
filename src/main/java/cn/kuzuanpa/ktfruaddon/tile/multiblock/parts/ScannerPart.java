package cn.kuzuanpa.ktfruaddon.tile.multiblock.parts;

import gregapi.data.LH;
import net.minecraft.item.ItemStack;

import java.util.List;

public class ScannerPart extends CommonPart {
    // Shared with the formed model. Keep registration independent of client-only renderer classes.
    public static final String RETICLE = "machines/multiblockparts/scanner/reticle/overlay/top";
    public static final String SOURCE = "machines/multiblockparts/scanner/source/overlay/side";
    public static final String WATER = "machines/multiblockparts/scanner/immersion/overlay/side";
    public static final String PUMP = "machines/pump/rotation/overlay/front";
    public static final String LASER = "machines/laserabsorbers/electric_laser/overlay/front";

    @Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.part.scanner";}

    @Override
    public void addToolTips(List<String> lines, ItemStack stack, boolean debug) {
        if (getMultiTileEntityID() == 31217) lines.add(LH.Chat.CYAN + LH.get("ktfru.tooltip.multiblock.maskaligner.2.3"));
        if (getMultiTileEntityID() == 31214) lines.add(LH.Chat.CYAN + LH.get("ktfru.tooltip.multiblock.maskaligner.3.3"));
        super.addToolTips(lines, stack, debug);
    }
}
