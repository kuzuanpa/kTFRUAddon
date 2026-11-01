package cn.kuzuanpa.ktfruaddon.api.item;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Server-side item ticks for player inventories, cursor stacks and dropped items. */
public final class ItemTickRegistry {
    private static final ItemTickRegistry INSTANCE = new ItemTickRegistry();
    private static final Map<Item, List<Registration>> HANDLERS = new IdentityHashMap<>();
    private static boolean initialized;

    private ItemTickRegistry() {}

    @FunctionalInterface
    public interface Handler {
        /** Mutate the supplied stack and return true when its contents changed and need syncing/saving. */
        boolean tick(ItemStack aStack, World aWorld, int aX, int aY, int aZ);
    }

    private static final class Registration {
        final int meta, interval;
        final Handler handler;

        Registration(int aMeta, int aInterval, Handler aHandler) {
            meta = aMeta;
            interval = aInterval;
            handler = aHandler;
        }
    }

    /** Initialize once during preInit; registrations remain valid when another world is opened. */
    public static void init() {
        if (initialized) return;
        FMLCommonHandler.instance().bus().register(INSTANCE);
        initialized = true;
    }

    /**
     * Register during mod initialization. Match item and metadata, ignoring sample count and NBT.
     * OreDictionary.WILDCARD_VALUE matches all metadata. Intervals are measured in world ticks;
     * multiple handlers on the same item run in registration order.
     */
    public static void register(ItemStack aSample, int aInterval, Handler aHandler) {
        if (aSample == null || aSample.getItem() == null || aInterval <= 0 || aHandler == null) {
            throw new IllegalArgumentException("An item, a positive tick interval and a handler are required");
        }
        HANDLERS.computeIfAbsent(aSample.getItem(), aItem -> new ArrayList<>())
                .add(new Registration(aSample.getItemDamage(), aInterval, aHandler));
    }

    /** Also usable by other inventory owners; the caller must save/sync the stack when true is returned. */
    public static boolean tick(ItemStack aStack, World aWorld, int aX, int aY, int aZ) {
        if (aWorld.isRemote || aStack == null || aStack.stackSize <= 0) return false;
        List<Registration> tHandlers = HANDLERS.get(aStack.getItem());
        if (tHandlers == null) return false;
        int tMeta = aStack.getItemDamage();
        long tTime = aWorld.getTotalWorldTime();
        boolean tChanged = false;
        for (Registration tRegistration : tHandlers) {
            if ((tRegistration.meta == tMeta || tRegistration.meta == OreDictionary.WILDCARD_VALUE)
                    && tTime % tRegistration.interval == 0) {
                tChanged |= tRegistration.handler.tick(aStack, aWorld, aX, aY, aZ);
            }
        }
        return tChanged;
    }

    private static boolean hasDueHandlers(long aTime) {
        for (List<Registration> tHandlers : HANDLERS.values()) {
            for (Registration tRegistration : tHandlers) if (aTime % tRegistration.interval == 0) return true;
        }
        return false;
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent aEvent) {
        World tWorld = aEvent.world;
        if (aEvent.phase != TickEvent.Phase.END || tWorld.isRemote || !hasDueHandlers(tWorld.getTotalWorldTime())) return;
        for (Object tObject : tWorld.loadedEntityList) {
            if (!(tObject instanceof EntityPlayer) && !(tObject instanceof EntityItem)) continue;
            Entity tEntity = (Entity) tObject;
            int tX = MathHelper.floor_double(tEntity.posX), tY = MathHelper.floor_double(tEntity.posY), tZ = MathHelper.floor_double(tEntity.posZ);
            if (tEntity instanceof EntityPlayer) {
                EntityPlayer tPlayer = (EntityPlayer) tEntity;
                boolean tChanged = false;
                for (int i = 0; i < tPlayer.inventory.getSizeInventory(); i++) {
                    tChanged |= tick(tPlayer.inventory.getStackInSlot(i), tWorld, tX, tY, tZ);
                }
                tChanged |= tick(tPlayer.inventory.getItemStack(), tWorld, tX, tY, tZ);
                if (tChanged) tPlayer.inventory.markDirty();
            } else {
                EntityItem tItem = (EntityItem) tEntity;
                ItemStack tStack = tItem.getEntityItem();
                if (tick(tStack, tWorld, tX, tY, tZ)) tItem.setEntityItemStack(tStack);
            }
        }
    }
}
