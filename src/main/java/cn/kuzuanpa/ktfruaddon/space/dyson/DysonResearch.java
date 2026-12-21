package cn.kuzuanpa.ktfruaddon.space.dyson;

import cn.kuzuanpa.ktfruaddon.api.item.ItemList;
import cn.kuzuanpa.ktfruaddon.api.research.ResearchProject;
import cn.kuzuanpa.ktfruaddon.api.research.ResearchTree;
import cn.kuzuanpa.ktfruaddon.api.research.task.ItemConsumeTaskSimple;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import zmaster587.advancedRocketry.api.AdvancedRocketryAPI;
import zmaster587.advancedRocketry.api.IAtmosphere;
import zmaster587.advancedRocketry.api.armor.IProtectiveArmor;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.readUuid;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.writeUuid;

public final class DysonResearch {
    public static final int PROBE = 74, TELEMETRY = 75, CLOUD = 76, STRUCTURE = 77, OPERATIONS = 78, RESIDENCE = 79, FIELD_RESEARCH = 80;
    public static final int CONSOLE = 32750, PACKAGER = 32751, LAUNCHER = 32752, RECEIVER = 32753, DOCK = 32755, CONVERTER = 32756, LIGHT_PORT = 32757, RADIATOR = 32758;

    private DysonResearch() {}

    public static final String PROBE_NAME = "探针设备", TELEMETRY_NAME = "近恒星航行与遥测", CLOUD_NAME = "戴森云集光",
            STRUCTURE_NAME = "戴森球结构工程", OPERATIONS_NAME = "戴森工程运维",
            RESIDENCE_NAME = "恒星近轨驻留与研究", FIELD_NAME = "近恒星材料与热流验证";

    public static ItemStack cargo(int kind, int count) {
        switch (kind) {
            case DysonFlights.PROBE: return ItemList.DysonProbe.get(count);
            case DysonFlights.SAIL: return ItemList.DysonSails.get(count);
            case DysonFlights.FUEL: return ItemList.DysonPropellant.get(count);
            case DysonFlights.TELEMETRY: return ItemList.DysonTelemetry.get(count);
            case DysonFlights.SURVEY: return ItemList.DysonCloudSurvey.get(count);
            case DysonFlights.STRUCTURE: return ItemList.DysonStructureCrate.get(count);
            case DysonFlights.PREFAB: return ItemList.DysonConstructionKit.get(count);
            case DysonFlights.ACCEPTANCE: return ItemList.DysonNodeAcceptance.get(count);
            case DysonFlights.MAINTENANCE: return ItemList.DysonMaintenance.get(count);
            case DysonFlights.RESIDENCE: return ItemList.DysonResidenceRecord.get(count);
            default: throw new IllegalArgumentException("Unknown Dyson cargo " + kind);
        }
    }

    public static ItemStack output(DysonProjects projects, int star, DysonFlights.Handoff batch) {
        ItemStack stack = cargo(batch.cargo, batch.count);
        NBTTagCompound tag = new NBTTagCompound();
        writeUuid(tag, "dysonBatch", batch.id);
        tag.setInteger("dysonStar", star);
        tag.setLong("dysonFlight", batch.flightId);
        if (batch.cargo == DysonFlights.ACCEPTANCE || batch.cargo == DysonFlights.RESIDENCE) {
            tag.setInteger("dysonNode", batch.acceptanceNode());
            tag.setInteger("dysonNodeWidth", projects.construction(star).width);
        }
        if (batch.cargo == DysonFlights.RESIDENCE) tag.setTag("dysonResidence", projects.residenceRecord(star, batch.acceptanceNode()));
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

        @Override public String getIdentifier() {return gregapi.util.ST.id(item) + ".1023";}

        @Override public long tryPromoteProgress(Object consume, boolean dryRun) {
            if (!(consume instanceof ItemStack)) return 0;
            NBTTagCompound tag = ((ItemStack) consume).getTagCompound();
            if (tag == null || !tag.hasKey("dysonStar", 3)) return 0;
            UUID batch = readUuid(tag, "dysonBatch");
            if (batch == null) return 0;
            int star = tag.getInteger("dysonStar");
            DysonProjects projects = DysonProjects.get();
            if (projects == null || !projects.matchesTelemetryStar(tree.uuid, star)) return 0;
            DysonFlights.Flight receipt = projects.receipt(star, tag.getLong("dysonFlight"));
            if (receipt == null || receipt.cargo != DysonFlights.PROBE || !receipt.matchesTelemetry(batch)) return 0;
            long promoted = promoteReceipt(this, (ItemStack) consume, 1023, dryRun);
            if (promoted > 0 && !dryRun) projects.setTelemetryTarget(tree.uuid, star);
            return promoted;
        }
    }

    public static final class SurveyTask extends ItemConsumeTaskSimple {
        private final ResearchTree tree;

        public SurveyTask(ResearchTree tree) {
            super(ItemList.DysonCloudSurvey.get(1));
            this.tree = tree;
        }

        @Override public long tryPromoteProgress(Object consume, boolean dryRun) {
            if (!(consume instanceof ItemStack)) return 0;
            ItemStack stack = (ItemStack) consume;
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null || !tag.hasKey("dysonStar", 3) || !tag.hasKey("dysonSurvey", 10)) return 0;
            int star = tag.getInteger("dysonStar");
            DysonProjects projects = DysonProjects.get();
            return projects != null && projects.matchesTelemetryStar(tree.uuid, star)
                    && projects.hasSurvey(star, readUuid(tag, "dysonBatch"))
                    ? promoteReceipt(this, stack, 1024, dryRun) : 0;
        }
    }

    public static int nodeRequirement(int type) {return type == 0 ? STRUCTURE : type >= 1 && type <= 3 ? OPERATIONS : type == 4 || type == 5 ? RESIDENCE : -1;}

    /** Non-consuming suit check: AR's isImmune would drain the player's oxygen a second time. */
    static boolean hasSuit(EntityPlayer player, IAtmosphere atmosphere) {
        for (int slot = 1; slot <= 4; slot++) {
            ItemStack stack = player.getEquipmentInSlot(slot);
            if (stack == null) return false;
            boolean protectedArmor = stack.getItem() instanceof IProtectiveArmor
                    && ((IProtectiveArmor) stack.getItem()).protectsFromSubstance(atmosphere, stack, false);
            NBTTagList enchants = stack.getEnchantmentTagList();
            if (enchants != null) for (int i = 0; i < enchants.tagCount(); i++) {
                protectedArmor |= enchants.getCompoundTagAt(i).getShort("id") == AdvancedRocketryAPI.enchantmentSpaceProtection.effectId;
            }
            if (!protectedArmor) return false;
        }
        return true;
    }

    public static boolean permitsResearch(ResearchProject project, World world, int x, int y, int z) {
        if (project == null || project.printItemMeta != FIELD_RESEARCH) return true;
        DysonProjects projects = DysonMonitorNetwork.isAvailable() && world != null && !world.isRemote ? DysonProjects.get() : null;
        return projects != null && project.isUnlocked && projects.fieldResearchAllowed(world, x, y, z, project.tree.uuid);
    }

    public static final class ResidenceTask extends ItemConsumeTaskSimple {
        private final ResearchTree tree;
        public ResidenceTask(ResearchTree tree) {super(ItemList.DysonResidenceRecord.get(1)); this.tree = tree;}
        @Override public long tryPromoteProgress(Object consume, boolean dryRun) {
            if (!(consume instanceof ItemStack)) return 0;
            ItemStack stack = (ItemStack) consume;
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null || !tag.hasKey("dysonStar", 3) || !tag.hasKey("dysonNode", 3)) return 0;
            DysonProjects projects = DysonProjects.get();
            return projects != null && projects.matchesResidence(tag.getInteger("dysonStar"), tree.uuid,
                    tag.getInteger("dysonNode"), readUuid(tag, "dysonBatch")) ? promoteReceipt(this, stack, 1028, dryRun) : 0;
        }
    }

    public static final class AcceptanceTask extends ItemConsumeTaskSimple {
        private final ResearchTree tree;
        public AcceptanceTask(ResearchTree tree) {super(ItemList.DysonNodeAcceptance.get(1)); this.tree = tree;}
        @Override public long tryPromoteProgress(Object consume, boolean dryRun) {
            if (!(consume instanceof ItemStack)) return 0;
            ItemStack stack = (ItemStack) consume;
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null || !tag.hasKey("dysonStar", 3) || !tag.hasKey("dysonNode", 3)) return 0;
            DysonProjects projects = DysonProjects.get();
            return projects != null && projects.matchesAcceptance(tag.getInteger("dysonStar"), tree.uuid,
                    tag.getInteger("dysonNode"), readUuid(tag, "dysonBatch")) ? promoteReceipt(this, stack, 1027, dryRun) : 0;
        }
    }

    // Existing stamped receipts shared metadata with late-game research samples. The ledger check above disambiguates them.
    private static long promoteReceipt(ItemConsumeTaskSimple task, ItemStack stack, int legacy, boolean dryRun) {
        if (stack.getItem() != task.item.getItem() || stack.stackSize < 1
                || (stack.getItemDamage() != legacy && !task.item.isItemEqual(stack))
                || task.getProgress() >= task.getRequiredProgress()) return 0;
        if (!dryRun) task.setProgress(task.getProgress() + 1);
        return 1;
    }
}
