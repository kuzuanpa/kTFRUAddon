package cn.kuzuanpa.ktfruaddon.space.dyson;

import cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.DysonDockingStation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.Teleporter;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants.NBT;

import java.util.*;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.readUuid;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.writeUuid;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Result.*;

public final class DysonDocking {
    private static final int TRAVEL_TICKS = 100;
    private static final DamageSource STELLAR_HEAT = new DamageSource("ktfruStellarHeat").setFireDamage().setDamageBypassesArmor();
    private final Map<UUID, Passage> passages = new HashMap<>();

    DysonProjects.Result depart(DysonProjects projects, EntityPlayerMP player, int star, int index, UUID research,
                                DysonDockingStation station) {
        UUID id = player.getUniqueID();
        if (passages.containsKey(id)) return BUSY;
        if (player.ridingEntity != null || player.riddenByEntity != null
                || player.getDistanceSq(station.xCoord + 0.5, station.yCoord + 0.5, station.zCoord + 0.5) > 36) return INVALID;
        Anchor base = new Anchor(player.dimension, MathHelper.floor_double(player.posX), MathHelper.floor_double(player.posY),
                MathHelper.floor_double(player.posZ));
        if (!safe(player.worldObj, base.x, base.y, base.z) || !station.matchesDock(station.stationId(), star)) return INVALID;
        if (destination(projects, star, index, true) == null) return NO_LANDING;
        passages.put(id, new Passage(star, index, research, station.stationId(),
                new Anchor(player.dimension, station.xCoord, station.yCoord, station.zCoord), base, projects.clock() + TRAVEL_TICKS));
        if (!projects.confirmHandoffSave()) {
            passages.remove(id);
            return HANDOFF;
        }
        notify(player, "departing");
        return OK;
    }

    public static void requestReturn(EntityPlayerMP player, int x, int y, int z) {
        DysonProjects projects = DysonProjects.get();
        if (projects == null) return;
        Passage passage = projects.docking().passages.get(player.getUniqueID());
        if (passage == null || passage.state != State.VISITING || DysonLayout.stellarId(player.worldObj) != passage.star) return;
        DysonConstruction construction = projects.construction(passage.star);
        DysonConstruction.Node node = construction.nodes.get(passage.index);
        if (node == null || !node.open()) return;
        ChunkCoordinates terminal = construction.position(node, 2, 1, 0);
        if (x != terminal.posX || y != terminal.posY || z != terminal.posZ
                || player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) > 36) return;
        passage.state = State.RETURNING;
        passage.due = projects.clock() + TRAVEL_TICKS;
        projects.markDirty();
        notify(player, "returning");
    }

    void tick(DysonProjects projects, EntityPlayerMP player) {
        if (!player.isEntityAlive()) return;
        int star = DysonLayout.stellarId(player.worldObj);
        UUID id = player.getUniqueID();
        Passage passage = passages.get(id);
        if (DysonLayout.isStellar(player.worldObj)) {
            DysonConstruction construction = projects.construction(star);
            boolean admitted = passage != null && passage.star == star && construction != null;
            if (admitted && passage.state == State.ARRIVING) {
                passage.state = State.VISITING;
                projects.markDirty();
            }
            boolean valid = admitted && passage.state != State.OUTBOUND && projects.canLaunch(star, id)
                    && DysonResearch.authorized(passage.research, DysonResearch.STRUCTURE)
                    && destination(projects, star, passage.index, false) != null
                    && construction.walkable(MathHelper.floor_double(player.posX), MathHelper.floor_double(player.posY),
                    MathHelper.floor_double(player.posZ));
            if (!valid) {
                notify(player, "evacuated");
                if (!player.capabilities.isCreativeMode && player.getHealth() > 4) player.attackEntityFrom(STELLAR_HEAT, 2);
                returnPlayer(projects, player, passage);
            } else if (passage.state == State.RETURNING && projects.clock() >= passage.due) {
                returnPlayer(projects, player, passage);
            }
            return;
        }
        if (passage == null) return;
        if (passage.state == State.VISITING || passage.state == State.RETURNING) {
            passages.remove(id);
            projects.markDirty();
            return;
        }
        if (projects.clock() < passage.due) return;
        Anchor destination = destination(projects, passage.star, passage.index, true);
        if (!projects.canLaunch(passage.star, id) || !DysonResearch.authorized(passage.research, DysonResearch.STRUCTURE)
                || !atDeparture(player, passage) || destination == null) {
            passages.remove(id);
            projects.markDirty();
            notify(player, "cancelled");
            return;
        }
        if (passage.state == State.OUTBOUND) {
            passage.state = State.ARRIVING;
            if (!projects.confirmHandoffSave()) {
                passage.state = State.OUTBOUND;
                return;
            }
        }
        transfer(player, destination, net.minecraftforge.common.DimensionManager.getWorld(destination.dimension));
        passage.state = State.VISITING;
        projects.markDirty();
        notify(player, "arrived");
    }

    private static boolean atDeparture(EntityPlayerMP player, Passage passage) {
        Anchor dock = passage.dock;
        if (player.dimension != dock.dimension || player.getDistanceSq(dock.x + 0.5, dock.y + 0.5, dock.z + 0.5) > 36
                || player.ridingEntity != null || player.riddenByEntity != null
                || !safe(player.worldObj, passage.base.x, passage.base.y, passage.base.z)) return false;
        TileEntity tile = player.worldObj.getTileEntity(dock.x, dock.y, dock.z);
        return tile instanceof DysonDockingStation && ((DysonDockingStation) tile).matchesDock(passage.station, passage.star);
    }

    private static Anchor destination(DysonProjects projects, int star, int index, boolean load) {
        DysonConstruction construction = projects.construction(star);
        DysonConstruction.Node node = construction == null ? null : construction.nodes.get(index);
        if (node == null || !node.open()) return null;
        WorldServer world = DysonLayout.world(star, construction.layout.dimension, load);
        if (world == null || world.provider.dimensionId != construction.layout.dimension) return null;
        boolean damaged = load ? !construction.complete(world, node)
                : construction.platformLoaded(world, node) && !construction.platform(world, node);
        if (damaged) {
            projects.damageNode(star, node);
            return null;
        }
        ChunkCoordinates pos = construction.position(node, 0, 1, 0);
        return new Anchor(world.provider.dimensionId, pos.posX, pos.posY, pos.posZ);
    }

    private void returnPlayer(DysonProjects projects, EntityPlayerMP player, Passage passage) {
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer world = passage == null || !net.minecraftforge.common.DimensionManager.isDimensionRegistered(passage.base.dimension)
                ? null : server.worldServerForDimension(passage.base.dimension);
        Anchor anchor = passage == null ? null : passage.base;
        if (world == null || anchor == null || DysonLayout.isStellar(world) || !safe(world, anchor.x, anchor.y, anchor.z)) {
            world = server.worldServerForDimension(0);
            ChunkCoordinates spawn = world.getSpawnPoint();
            anchor = safeSpawn(world, spawn);
        }
        transfer(player, anchor, world);
        passages.remove(player.getUniqueID());
        projects.markDirty();
        notify(player, "returned");
    }

    private static Anchor safeSpawn(WorldServer world, ChunkCoordinates spawn) {
        for (int radius = 0; radius <= 8; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                    int px = spawn.posX + x, pz = spawn.posZ + z;
                    int y = world.getTopSolidOrLiquidBlock(px, pz);
                    if (safe(world, px, y, pz)) return new Anchor(0, px, y, pz);
                }
            }
        }
        return new Anchor(0, spawn.posX, spawn.posY, spawn.posZ);
    }

    static boolean safe(World world, int x, int y, int z) {
        return y > 0 && y < 254 && World.doesBlockHaveSolidTopSurface(world, x, y - 1, z)
                && world.isAirBlock(x, y, z) && world.isAirBlock(x, y + 1, z);
    }

    private static void transfer(EntityPlayerMP player, Anchor anchor, WorldServer world) {
        if (player.ridingEntity != null) player.mountEntity(null);
        if (player.riddenByEntity != null) player.riddenByEntity.mountEntity(null);
        if (player.dimension != anchor.dimension) {
            MinecraftServer.getServer().getConfigurationManager().transferPlayerToDimension(player, anchor.dimension, new Teleporter(world) {
                @Override public void placeInPortal(Entity entity, double x, double y, double z, float yaw) {
                    entity.setLocationAndAngles(anchor.x + 0.5, anchor.y, anchor.z + 0.5, yaw, entity.rotationPitch);
                }
            });
        }
        player.playerNetServerHandler.setPlayerLocation(anchor.x + 0.5, anchor.y, anchor.z + 0.5, player.rotationYaw, player.rotationPitch);
        player.motionX = player.motionY = player.motionZ = 0;
        player.fallDistance = 0;
        MinecraftServer.getServer().worldServerForDimension(0).getSaveHandler().getSaveHandler().writePlayerData(player);
    }

    private static void notify(EntityPlayerMP player, String key) {player.addChatMessage(new ChatComponentTranslation("ktfru.dyson.dock." + key));}

    void save(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        passages.forEach((id, passage) -> {
            NBTTagCompound entry = new NBTTagCompound();
            writeUuid(entry, "player", id);
            writeUuid(entry, "station", passage.station);
            writeUuid(entry, "research", passage.research);
            entry.setInteger("star", passage.star);
            entry.setInteger("node", passage.index);
            entry.setInteger("state", passage.state.ordinal());
            entry.setLong("due", passage.due);
            entry.setTag("dock", passage.dock.save());
            entry.setTag("base", passage.base.save());
            list.appendTag(entry);
        });
        tag.setTag("passages", list);
    }

    void load(NBTTagCompound tag) {
        passages.clear();
        NBTTagList list = tag.getTagList("passages", NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            Passage passage = new Passage(entry.getInteger("star"), entry.getInteger("node"), readUuid(entry, "research"),
                    readUuid(entry, "station"), new Anchor(entry.getCompoundTag("dock")),
                    new Anchor(entry.getCompoundTag("base")), entry.getLong("due"));
            passage.state = State.values()[entry.getInteger("state")];
            passages.put(readUuid(entry, "player"), passage);
        }
    }

    private enum State {OUTBOUND, VISITING, RETURNING, ARRIVING}

    private static final class Passage {
        final int star, index;
        final UUID research, station;
        final Anchor dock, base;
        long due;
        State state = State.OUTBOUND;

        Passage(int star, int index, UUID research, UUID station, Anchor dock, Anchor base, long due) {
            this.star = star;
            this.index = index;
            this.research = research;
            this.station = station;
            this.dock = dock;
            this.base = base;
            this.due = due;
        }
    }

    private static final class Anchor {
        final int dimension, x, y, z;

        Anchor(int dimension, int x, int y, int z) {this.dimension = dimension; this.x = x; this.y = y; this.z = z;}
        Anchor(NBTTagCompound tag) {this(tag.getInteger("dimension"), tag.getInteger("x"), tag.getInteger("y"), tag.getInteger("z"));}
        NBTTagCompound save() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("dimension", dimension);
            tag.setInteger("x", x);
            tag.setInteger("y", y);
            tag.setInteger("z", z);
            return tag;
        }
    }
}
