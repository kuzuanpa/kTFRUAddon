/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.compat.draconic;

import com.bioxx.tfc.Handlers.EntityDamageHandler;
import com.brandon3055.draconicevolution.common.handler.ConfigHandler;
import com.brandon3055.draconicevolution.common.items.tools.baseclasses.MiningTool;
import com.brandon3055.draconicevolution.common.items.tools.baseclasses.TillingTask;
import com.brandon3055.draconicevolution.common.items.tools.baseclasses.ToolHandler;
import com.brandon3055.draconicevolution.common.items.tools.baseclasses.ToolSettings;
import com.brandon3055.draconicevolution.common.items.tools.baseclasses.ToolWork;
import com.brandon3055.draconicevolution.common.lib.References;
import com.brandon3055.draconicevolution.common.utills.FusionEnergy;
import com.brandon3055.draconicevolution.common.utills.FusionStats;
import com.brandon3055.draconicevolution.common.utills.IConfigurableItem;
import com.brandon3055.draconicevolution.common.utills.IConfigurableItem.ProfileHelper;
import com.brandon3055.draconicevolution.common.utills.ItemConfigField;
import com.brandon3055.draconicevolution.common.utills.ShapedOreEnergyRecipe;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventBus;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.IEventListener;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.event.entity.player.AttackEntityEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Runs in EquipmentInfusionRegression's bootstrapped server class loader. */
final class ToolInfusionRegression {
    private static final String STAFF = "draconicDistructionStaff";

    static void run() {
        ratings();
        combat();
        mining();
        trees();
        tilling();
    }

    private static ItemStack gear(String name, int rank) {
        ItemStack stack = new ItemStack((Item) Item.itemRegistry.getObject("DraconicEvolution:" + name));
        for (int level = 1; level <= rank; level++)
            for (String key : FusionStats.attributes(stack)) stack = FusionStats.upgradeCopy(stack, key, level);
        check(FusionStats.completedRank(stack) == rank, "incomplete " + name);
        return stack;
    }

    private static ItemConfigField field(ItemStack stack, String key) {
        for (ItemConfigField f : ((IConfigurableItem) stack.getItem()).getFields(stack, 0))
            if (key.equals(f.name)) return f;
        throw new AssertionError("missing field " + key);
    }

    private static void limit(ItemStack stack, String key, int max) {
        ProfileHelper.setInteger(stack, key, Integer.MAX_VALUE);
        ItemConfigField f = field(stack, key);
        check((int) f.value == max && (int) f.max == max, key + " not clamped");
    }

    private static void ratings() {
        ItemStack staff = gear(STAFF, 0);
        check(FusionStats.attributes(staff).size() == 4, "staff tracks");
        for (String key : new String[]{"strike", "sweep", "dig"}) staff = FusionStats.upgradeCopy(staff, key, 1);
        check(FusionEnergy.capacity(staff) == 300_000_000 && FusionStats.completedRank(staff) == 0, "early staff tier");
        for (int rank = 0; rank <= 3; rank++) {
            long scale = new long[]{0, 1, 10, 100}[rank];
            for (String name : new String[]{"draconicPickaxe", "draconicShovel", "draconicAxe", "draconicHoe", "draconicSword", STAFF}) {
                ItemStack s = gear(name, rank);
                boolean rod = name.equals(STAFF);
                boolean sword = name.equals("draconicSword");
                long capacity = rank == 0 ? rod ? 300_000_000 : 100_000_000
                        : scale * (rod ? 660_000_000 : sword ? 300_000_000 : 260_000_000);
                check(FusionEnergy.capacity(s) == capacity, "RF " + name);
                long rate = (rod ? 6_000_000 : 2_000_000) * Math.max(1, scale);
                check(FusionEnergy.receive(s, Long.MAX_VALUE, false) == rate, "input " + name);
                FusionEnergy.setStored(s, capacity);
                NBTTagCompound tag = new NBTTagCompound();
                s.writeToNBT(tag);
                s = ItemStack.loadItemStackFromNBT(tag);
                check(FusionEnergy.stored(s) == capacity && FusionEnergy.extract(s, Long.MAX_VALUE, false) == rate
                        && FusionEnergy.stored(s) == capacity - rate, "output or persistence " + name);
                check(ShapedOreEnergyRecipe.unsafeStaffInput(s) == (rank != 0), "infused staff input");
                if (rod || sword) {
                    check(ToolHandler.getBaseAttackDamage(s) == (rod ? new int[]{60, 70, 700, 7000} : new int[]{40, 50, 500, 5000})[rank], "damage");
                    limit(s, References.ATTACK_AOE, (rod ? new int[]{3, 5, 9, 16} : new int[]{2, 3, 5, 9})[rank]);
                }
                if (s.getItem() instanceof MiningTool) {
                    limit(s, References.DIG_AOE, (rod ? new int[]{3, 4, 5, 7} : new int[]{2, 3, 4, 5})[rank]);
                    limit(s, References.DIG_DEPTH, (rod ? new int[]{7, 8, 11, 15} : new int[]{1, 2, 3, 8})[rank]);
                    check(((MiningTool) s.getItem()).getEfficiency(s) == (rod ? 400 : new int[]{15, 30, 120, 300}[rank]), "efficiency");
                } else if (!sword) limit(s, References.DIG_AOE, new int[]{3, 4, 7, 15}[rank]);
            }
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void combat() {
        // No FML event transformer in JavaExec. Route the real attack event through TFC
        // between the DE guards, then let EntityPlayer call the held item normally.
        ToolHandler de = new ToolHandler();
        EntityDamageHandler tfc = new EntityDamageHandler();
        int bus = ReflectionHelper.getPrivateValue(EventBus.class, MinecraftForge.EVENT_BUS, "busID");
        IEventListener listener = event -> {
            if (!(event instanceof AttackEntityEvent)) return;
            AttackEntityEvent attack = (AttackEntityEvent) event;
            de.beforeAttack(attack);
            tfc.onAttackEntity(attack);
            de.afterAttack(attack);
        };
        new Event().getListenerList().register(bus, EventPriority.NORMAL, listener);
        try {
            Field world = new Field();
            Player p = world.player, main = new Player(world);
            int[] calls = {0};
            p.inventory.mainInventory[0] = new ItemStack(new Item() {
                @Override public boolean onLeftClickEntity(ItemStack stack, EntityPlayer player, Entity target) {
                    calls[0]++;
                    return true;
                }
            });
            p.attackTargetEntityWithCurrentItem(main);
            check(calls[0] == 2, "expected separate TFC and Forge callbacks");
            ItemStack sword = world.hold("draconicSword", 3, 7_502_000);
            ProfileHelper.setInteger(sword, References.ATTACK_AOE, Integer.MAX_VALUE);
            ProfileHelper.setBoolean(sword, ToolSettings.HOSTILES, true);
            ProfileHelper.setBoolean(sword, ToolSettings.SIGHT, true);
            Player friendly = new Player(world);
            Hostile a = new Hostile(world, 1), b = new Hostile(world, 9), far = new Hostile(world, 10);
            Hostile hidden = new Hostile(world, 2);
            p.hidden = hidden;
            Collections.addAll(world.targets, main, friendly, hidden, far, a, b);
            p.attackTargetEntityWithCurrentItem(main);
            check(main.hits == 1 && main.damage == 5004 && a.damage == 5000 && b.damage == 5000, "TFC/Forge double hit or damage");
            check(friendly.hits == 0 && hidden.hits == 0 && far.hits == 0 && FusionEnergy.stored(sword) == 0, "sweep filters or payment");
            FusionEnergy.setStored(sword, 2_501_999);
            p.attackTargetEntityWithCurrentItem(main);
            check(main.hits == 1 && FusionEnergy.stored(sword) == 2_501_999, "underpaid attack");

            ItemStack staff = world.hold(STAFF, 3, 66_000_000_000L);
            ProfileHelper.setInteger(staff, References.ATTACK_AOE, 16);
            world.targets.clear();
            for (int i = 0; i < 40; i++) world.targets.add(new Hostile(world, 1));
            p.attackTargetEntityWithCurrentItem(main);
            check(main.hits == 2 && main.damage == 7006 && FusionEnergy.stored(staff) == 66_000_000_000L - 3_503_000 - 32 * 3_500_000L,
                    "staff target limit or long RF");
            main.immune = true;
            long before = FusionEnergy.stored(staff);
            p.attackTargetEntityWithCurrentItem(main);
            check(FusionEnergy.stored(staff) == before, "immune hit charged");
        } finally {
            new Event().getListenerList().unregister(bus, listener);
        }
    }

    private static void mining() {
        Field w = new Field();
        ItemStack staff = w.hold(STAFF, 3, 66_000_000_000L);
        ProfileHelper.setInteger(staff, References.DIG_AOE, 10000);
        ProfileHelper.setInteger(staff, References.DIG_DEPTH, 10000);
        w.fill(Blocks.stone, 7, 15);
        w.mine();
        w.mine();
        check(w.edits == 0, "synchronous work");
        ToolWork.tick(w.player);
        check(w.edits == 64, "per-player budget");
        w.finish();
        check(w.edits == 3375 && FusionEnergy.stored(staff) == 66_000_000_000L - 3375 * 1320, "staff bounds / debit");

        w = new Field();
        ItemStack pick = w.hold("draconicPickaxe", 3, 1_000_000);
        ProfileHelper.setInteger(pick, References.DIG_AOE, 5);
        ProfileHelper.setInteger(pick, References.DIG_DEPTH, 8);
        ProfileHelper.setBoolean(pick, References.BASE_SAFE_AOE, true);
        w.fill(Blocks.stone, 5, 8);
        w.put(5, 57, 5, Blocks.furnace);
        w.mine();
        w.reads = 0;
        ToolWork.tick(w.player);
        check(w.reads == 64 && w.edits == 0, "safety scan escaped the tick budget");
        w.finish();
        check(w.edits == 0 && FusionEnergy.stored(pick) == 1_000_000, "partial safe excavation");
        // Test the config reader, not just a hardcoded allow-list.
        ConfigHandler.config = new Configuration() { @Override public void save() {} };
        ConfigHandler.config.get("general", "Safe AOE Tile Entity Bypass", new String[]{" minecraft:furnace "});
        ConfigHandler.syncConfig();
        check(ConfigHandler.safeAOEBypass.contains("minecraft:furnace"), "config reload");
        w.put(4, 64, 0, Blocks.bedrock);
        w.denied = 3;
        w.unloaded = -5;
        w.mine();
        w.finish();
        check(w.edits == 968 - 2 * 11 * 8 - 1 && w.getBlock(5, 57, 5) == Blocks.air, "whitelist / permission / chunk / hardness: " + w.edits);
        check(FusionEnergy.stored(pick) == 1_000_000 - w.edits * 600, "skipped block charged");
        ConfigHandler.safeAOEBypass.clear();

        w = new Field();
        pick = w.hold("draconicPickaxe", 3, 2 * 300 + 299);
        ProfileHelper.setInteger(pick, References.DIG_AOE, 5);
        w.fill(Blocks.stone, 5, 1);
        w.mine();
        w.finish();
        check(w.edits == 2 && FusionEnergy.stored(pick) == 299, "overdrawn excavation");
        FusionEnergy.setStored(pick, 100_000);
        w.put(0, 64, 0, Blocks.stone);
        w.mine();
        ToolWork.tick(w.player);
        int done = w.edits;
        w.player.inventory.currentItem = 1;
        w.finish();
        check(w.edits == done && done > 2 && done < 121, "swap did not cancel");

        w = new Field();
        pick = w.hold("draconicPickaxe", 2, 100_000);
        ProfileHelper.setInteger(pick, ToolSettings.ORES, 2);
        w.put(0, 64, 0, Blocks.iron_ore);
        w.put(0, 63, 0, Blocks.iron_ore);
        w.put(1, 63, 0, Blocks.gold_ore);
        w.put(2, 63, 0, Blocks.iron_ore);
        w.mine();
        w.finish();
        check(w.edits == 2, "vein leaked across ore types");

        w = new Field();
        pick = w.hold("draconicPickaxe", 3, 100_000);
        ProfileHelper.setInteger(pick, References.DIG_AOE, 1);
        ProfileHelper.setInteger(pick, References.DIG_DEPTH, 2);
        ProfileHelper.setInteger(pick, ToolSettings.ORES, 1);
        ProfileHelper.setBoolean(pick, ToolSettings.LAYERS, true);
        w.side = 2;
        w.fill(Blocks.stone, 1, 2);
        w.put(0, 63, -1, Blocks.gold_ore);
        w.put(1, 64, 1, Blocks.iron_ore);
        w.mine();
        w.finish();
        check(w.edits == 2 && w.getBlock(0, 64, 0) == Blocks.stone, "ore filter or horizontal layers");

        w = new Field();
        ItemStack shovel = w.hold("draconicShovel", 3, 100_000);
        ProfileHelper.setInteger(shovel, References.DIG_AOE, 1);
        ProfileHelper.setInteger(shovel, References.DIG_DEPTH, 8);
        ProfileHelper.setBoolean(shovel, ToolSettings.LEVEL, true);
        ProfileHelper.setInteger(shovel, ToolSettings.FLOOR, 62);
        w.fill(Blocks.dirt, 1, 8);
        w.mine();
        w.finish();
        check(w.edits == 18 && w.getBlock(0, 62, 0) == Blocks.dirt, "shovel floor");
    }

    private static void trees() {
        Field w = new Field();
        ItemStack axe = w.hold("draconicAxe", 3, 100_000);
        ProfileHelper.setBoolean(axe, References.TREE_MODE, true);
        ProfileHelper.setBoolean(axe, ToolSettings.FOREST, true);
        for (int x : new int[]{0, 3}) {
            w.put(x, 63, 0, Blocks.dirt);
            for (int y = 64; y <= 68; y++) w.put(x, y, 0, Blocks.log);
            w.put(x, 69, 0, Blocks.leaves);
            w.put(x, 68, 1, Blocks.leaves);
            w.put(x, 68, -1, Blocks.leaves);
            w.put(x + (x == 0 ? 1 : -1), 68, 0, Blocks.leaves);
        }
        w.put(1, 64, 0, Blocks.log);
        w.put(-1, 64, 0, Blocks.planks);
        w.mine();
        w.finish();
        check(w.edits == 10 && w.getBlock(1, 64, 0) == Blocks.log && w.getBlock(-1, 64, 0) == Blocks.planks, "forest / building protection");
    }

    private static void tilling() {
        Field w = new Field();
        ItemStack hoe = w.hold("draconicHoe", 3, 26_000_000_000L);
        ProfileHelper.setInteger(hoe, References.DIG_AOE, 99);
        w.fill(Blocks.dirt, 15, 1);
        w.put(0, 65, 0, Blocks.wheat);
        w.put(1, 64, 1, Blocks.farmland);
        w.put(0, 64, 2, Blocks.grass);
        ProfileHelper.setBoolean(hoe, ToolSettings.SOIL, true);
        w.denied = 3;
        check(hoe.getItem().onItemUse(hoe, w.player, w, 0, 64, 0, 1, 0, 0, 0), "hoe start");
        // NetHandlerPlayServer.processPlayerBlockPlacement copies the stack after onItemUse.
        ItemStack original = hoe;
        w.player.inventory.mainInventory[0] = hoe = hoe.copy();
        ToolWork.tick(w.player);
        check(w.edits > 0 && FusionEnergy.stored(original) == 26_000_000_000L, "stale hoe reference");
        w.finish();
        check(w.edits == 961 - 3 - 31 && w.getBlock(0, 65, 0) == Blocks.wheat && w.getBlock(0, 64, 2) == Blocks.grass, "crop protection");
        check(FusionEnergy.stored(hoe) == 26_000_000_000L - 200 * w.edits && hoe.getItemDamage() == 0, "hoe debit");
        w = new Field();
        hoe = w.hold("draconicHoe", 3, 100_000);
        w.fill(Blocks.grass, 15, 1);
        ProfileHelper.setInteger(hoe, References.DIG_AOE, 15);
        ProfileHelper.setInteger(hoe, ToolSettings.COLUMNS, 5);
        ProfileHelper.setInteger(hoe, ToolSettings.ROWS, 8);
        ProfileHelper.setInteger(hoe, ToolSettings.SPACING, 3);
        ProfileHelper.setBoolean(hoe, ToolSettings.CORNER, true);
        TillingTask area = TillingTask.selection(w.player, hoe, 0, 64, 0);
        check(area.minX == 0 && area.maxX == 4 && area.maxZ == 7 && area.spacing == 3, "preview");
        area.begin(w.player);
        w.finish();
        check(w.edits == 15 && w.getBlock(4, 64, 6) == Blocks.farmland && w.getBlock(4, 64, 5) == Blocks.grass, "custom rows");
    }

    private static class Player extends EntityPlayer {
        int hits;
        float damage;
        boolean immune;
        Entity hidden;
        Player(World world) {
            super(world, new GameProfile(UUID.randomUUID(), "Tester"));
            setPosition(0, 64, 0);
            onGround = true;
        }
        @Override public boolean attackEntityFrom(DamageSource source, float amount) {
            if (immune) return false;
            hits++;
            damage = amount;
            return true;
        }
        @Override public boolean canEntityBeSeen(Entity other) { return other != hidden; }
        @Override public void addChatMessage(IChatComponent message) {}
        @Override public boolean canCommandSenderUseCommand(int level, String command) { return false; }
        @Override public ChunkCoordinates getPlayerCoordinates() { return new ChunkCoordinates(0, 64, 0); }
    }

    private static final class Hostile extends Player implements IMob {
        Hostile(World world, int z) { super(world); setPosition(0, 64, z); }
    }

    private static final class Field extends World {
        final Map<ChunkCoordinates, Block> blocks = new HashMap<>();
        final List<Entity> targets = new ArrayList<>();
        final Player player = new Player(this);
        int edits, reads, side = 1, denied = Integer.MAX_VALUE, unloaded = Integer.MAX_VALUE;

        Field() {
            super(null, "tool-test", new WorldProviderSurface(), new WorldSettings(1, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT), null);
        }
        ItemStack hold(String name, int rank, long rf) {
            ItemStack stack = gear(name, rank);
            FusionEnergy.setStored(stack, rf);
            player.inventory.mainInventory[0] = stack;
            return stack;
        }
        void put(int x, int y, int z, Block block) {
            blocks.put(new ChunkCoordinates(x, y, z), block);
        }
        void fill(Block block, int radius, int depth) {
            for (int x = -radius; x <= radius; x++)
                for (int z = -radius; z <= radius; z++)
                    for (int y = 0; y < depth; y++) put(x, 64 - y, z, block);
        }
        void mine() {
            ItemStack tool = player.getHeldItem();
            check(tool.getItem().onBlockStartBreak(tool, 0, 64, 0, player), "not handled");
        }
        void finish() {
            for (int tick = 0; ToolWork.busy(player); tick++) {
                int before = edits;
                ToolWork.tick(player);
                check(edits - before <= 64 && tick < 150, "unbounded tool work");
            }
        }
        @Override public Block getBlock(int x, int y, int z) {
            reads++;
            check(x != unloaded, "forced chunk access");
            return blocks.getOrDefault(new ChunkCoordinates(x, y, z), Blocks.air);
        }
        @Override public boolean setBlock(int x, int y, int z, Block block, int meta, int flags) {
            check(x != denied && x != unloaded, "forbidden edit");
            edits++;
            put(x, y, z, block);
            return true;
        }
        @Override public int getBlockMetadata(int x, int y, int z) { return 0; }
        @Override public TileEntity getTileEntity(int x, int y, int z) { return null; }
        @Override public boolean blockExists(int x, int y, int z) { return x != unloaded && y >= 0 && y < 256; }
        @Override public boolean checkChunksExist(int x, int y, int z, int a, int b, int c) { return true; }
        @Override public boolean canMineBlock(EntityPlayer player, int x, int y, int z) { return x != denied; }
        @Override public void markBlockForUpdate(int x, int y, int z) {}
        @Override public ChunkCoordinates getSpawnPoint() { return new ChunkCoordinates(0, 64, 0); }
        @Override public MovingObjectPosition rayTraceBlocks(Vec3 from, Vec3 to) { return new MovingObjectPosition(0, 64, 0, side, to); }
        @Override public List getEntitiesWithinAABBExcludingEntity(Entity entity, AxisAlignedBB box) { return targets; }
        @Override public List getEntitiesWithinAABB(Class type, AxisAlignedBB box) { return Collections.emptyList(); }
        @Override public boolean spawnEntityInWorld(Entity entity) { return true; }
        @Override protected IChunkProvider createChunkProvider() { return null; }
        @Override protected int func_152379_p() { return 0; }
        @Override public Entity getEntityByID(int id) { return null; }
    }
}
