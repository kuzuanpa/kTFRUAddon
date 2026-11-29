package cn.kuzuanpa.ktfruaddon.space.dyson;

import cn.kuzuanpa.ktfruaddon.api.code.ItemType;
import cn.kuzuanpa.ktfruaddon.api.item.ItemList;
import cn.kuzuanpa.ktfruaddon.api.research.ResearchProject;
import cn.kuzuanpa.ktfruaddon.api.research.ResearchTree;
import cn.kuzuanpa.ktfruaddon.api.research.task.ItemConsumeTaskSimple;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.IResearchDatabase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import java.util.UUID;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.readUuid;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.writeUuid;
import static gregapi.data.CS.*;

public final class DysonResearch {
    public static final int PROBE = 74, TELEMETRY = 75, CLOUD = 76;
    public static final int MONITOR = 32750, PACKAGER = 32751, LAUNCHER = 32752, RECEIVER = 32753;

    private DysonResearch() {}

    public static boolean canPlan(EntityPlayer player) {return playerAccess(player, PROBE) != null;}

    public static boolean isDysonPrint(int id) {return id >= PROBE && id <= CLOUD;}

    public static final String PROBE_NAME = "探针设备", TELEMETRY_NAME = "近恒星航行与遥测", CLOUD_NAME = "戴森云集光";

    public static int requirement(ItemType output) {
        if (output.item == net.minecraft.item.Item.getItemFromBlock(GTTileEntityRegistry.ktfruaddon.mBlock)) {
            switch (output.meta) {
                case MONITOR:
                case PACKAGER:
                case LAUNCHER: return PROBE;
                case RECEIVER: return CLOUD;
                default: return 0;
            }
        }
        if (output.item != ItemList.DysonProbe.getItem()) return 0;
        if (output.meta == ItemList.DysonProbe.get(1).getItemDamage() || output.meta == ItemList.DysonPropellant.get(1).getItemDamage()) return PROBE;
        if (output.meta == ItemList.DysonGuidance.get(1).getItemDamage()) return TELEMETRY;
        return output.meta == ItemList.DysonSails.get(1).getItemDamage() ? CLOUD : 0;
    }

    public static boolean completed(ResearchTree tree, int printId) {
        if (tree == null || tree.id != 0) return false;
        String name;
        switch (printId) {
            case PROBE: name = PROBE_NAME; break;
            case TELEMETRY: name = TELEMETRY_NAME; break;
            case CLOUD: name = CLOUD_NAME; break;
            default: return false;
        }
        ResearchProject project = tree.allResearch.get(name);
        return project != null && project.isCompleted && project.prerequisites.stream().allMatch(prerequisite -> prerequisite.isCompleted);
    }

    public static boolean authorized(UUID tree, int printId) {
        if (tree == null) return false;
        ResearchTree live = ResearchTree.allTreeUUIDsServer.get(tree);
        if (live != null) return certify(live, printId) != null;
        DysonProjects projects = DysonProjects.get();
        return projects != null && projects.hasCertifiedResearch(tree, printId);
    }

    public static UUID certify(ResearchTree tree, int printId) {
        if (!completed(tree, printId)) return null;
        DysonProjects projects = DysonProjects.get();
        if (projects == null) return null;
        int highest = completed(tree, CLOUD) ? CLOUD : completed(tree, TELEMETRY) ? TELEMETRY : PROBE;
        projects.certifyResearch(tree.uuid, highest);
        return tree.uuid;
    }

    public static void stampPrint(ItemStack stack, ResearchTree tree) {
        UUID issuer = certify(tree, stack.getItemDamage());
        if (issuer == null) return;
        NBTTagCompound tag = new NBTTagCompound();
        writeUuid(tag, "dysonIssuer", issuer);
        stack.setTagCompound(tag);
    }

    public static UUID printAccess(ItemStack stack, int printId) {
        if (stack == null || stack.getItem() != ItemList.TechResearchData.getItem()
                || !isDysonPrint(stack.getItemDamage()) || stack.getItemDamage() < printId || !stack.hasTagCompound()) return null;
        UUID tree = readUuid(stack.getTagCompound(), "dysonIssuer");
        return authorized(tree, stack.getItemDamage()) && authorized(tree, printId) ? tree : null;
    }

    public static UUID playerAccess(EntityPlayer player, int printId) {
        for (ItemStack stack : player.inventory.mainInventory) {
            UUID printed = printAccess(stack, printId);
            if (printed != null) return printed;
            if (stack == null || !ItemList.ResearchViewer.equal(stack, false, true)) continue;
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null || !tag.hasKey("UUIDup", 4) || !tag.hasKey("UUIDdown", 4)) continue;
            ResearchTree tree = ResearchTree.allTreeUUIDsServer.get(new UUID(tag.getLong("UUIDup"), tag.getLong("UUIDdown")));
            UUID viewer = certify(tree, printId);
            if (viewer != null) return viewer;
        }
        return null;
    }

    public static UUID nearbyAccess(TileEntity machine, int printId) {
        World world = machine.getWorldObj();
        for (byte side : ALL_SIDES_VALID) {
            int x = machine.xCoord + OFFX[side], y = machine.yCoord + OFFY[side], z = machine.zCoord + OFFZ[side];
            if (!world.blockExists(x, y, z)) continue;
            TileEntity neighbor = world.getTileEntity(x, y, z);
            if (!(neighbor instanceof IResearchDatabase)) continue;
            UUID tree = ((IResearchDatabase) neighbor).getDysonResearch(printId);
            if (tree != null) return tree;
        }
        return null;
    }

    public static ItemStack cargo(int kind, int count) {
        switch (kind) {
            case DysonFlights.PROBE: return ItemList.DysonProbe.get(count);
            case DysonFlights.SAIL: return ItemList.DysonSails.get(count);
            case DysonFlights.FUEL: return ItemList.DysonPropellant.get(count);
            case DysonFlights.TELEMETRY: return ItemList.DysonTelemetry.get(count);
            case DysonFlights.SURVEY: return ItemList.DysonCloudSurvey.get(count);
            default: throw new IllegalArgumentException("Unknown Dyson cargo " + kind);
        }
    }

    public static ItemStack output(DysonProjects projects, int star, DysonFlights.Handoff batch) {
        ItemStack stack = cargo(batch.cargo, batch.count);
        NBTTagCompound tag = new NBTTagCompound();
        writeUuid(tag, "dysonBatch", batch.id);
        tag.setInteger("dysonStar", star);
        tag.setLong("dysonFlight", batch.flightId);
        if (batch.cargo == DysonFlights.SURVEY) tag.setTag("dysonSurvey", projects.flights(star).survey(batch.research));
        stack.setTagCompound(tag);
        return stack;
    }

    /** Both completed predecessors are the probe-equipment research. */
    public static final class ProbeEquipment extends ResearchProject {
        public ProbeEquipment(ResearchTree tree) {
            super(tree, PROBE_NAME, "整合火箭与辐射观测技术，封装第一枚近恒星探针。", PROBE);
        }

        @Override public boolean tryUnlock() {
            if (!super.tryUnlock()) return false;
            if (!isCompleted) onCompleted();
            return true;
        }

        @Override public byte getProgress() {return (byte) (isCompleted ? 100 : 0);}
        @Override public float getProgressF() {return getProgress();}
    }

    public static final class TelemetryTask extends ItemConsumeTaskSimple {
        private final ResearchTree tree;

        public TelemetryTask(ResearchTree tree) {
            super(ItemList.DysonTelemetry.get(1));
            this.tree = tree;
        }

        @Override public long tryPromoteProgress(Object consume, boolean dryRun) {
            if (!(consume instanceof ItemStack)) return 0;
            NBTTagCompound tag = ((ItemStack) consume).getTagCompound();
            if (tag == null || !tag.hasKey("dysonStar", 3) || readUuid(tag, "dysonBatch") == null) return 0;
            int star = tag.getInteger("dysonStar");
            DysonProjects projects = DysonProjects.get();
            if (projects == null || !projects.isTelemetryTarget(tree.uuid, star)) return 0;
            DysonFlights.Flight receipt = projects.receipt(star, tag.getLong("dysonFlight"));
            return receipt != null && receipt.cargo == DysonFlights.PROBE && tree.uuid.equals(receipt.research)
                    && receipt.matchesTelemetry(readUuid(tag, "dysonBatch"))
                    ? super.tryPromoteProgress(consume, dryRun) : 0;
        }
    }
}
