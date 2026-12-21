package cn.kuzuanpa.ktfruaddon.space.dyson;

import cn.kuzuanpa.ktfruaddon.client.gui.ContainerCommonDysonSphereConsole;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerCommonDysonLaunch;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerCommonDysonNodeStation;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.function.Consumer;

public final class DysonMonitorNetwork {
    private static final Queue<Runnable> requests = new ArrayBlockingQueue<>(1024);
    private static final DysonProjects.Operation[] OPERATIONS = DysonProjects.Operation.values();
    private static SimpleNetworkWrapper channel;

    private DysonMonitorNetwork() {}

    public static void init(Consumer<Snapshot> clientReceiver) {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel("kAdDyson");
        channel.registerMessage((request, context) -> {
            NetHandlerPlayServer connection = context.getServerHandler();
            EntityPlayerMP player = connection.playerEntity;
            requests.offer(() -> {
                if (!connection.netManager.isChannelOpen() || connection.playerEntity != player) return;
                Container menu = player.openContainer;
                if (menu.windowId != request.window) return;
                if (menu instanceof ContainerCommonDysonSphereConsole) {
                    ((ContainerCommonDysonSphereConsole) menu).handle(player, request);
                } else if (menu instanceof ContainerCommonDysonLaunch) {
                    ((ContainerCommonDysonLaunch) menu).handle(player, request);
                } else if (menu instanceof ContainerCommonDysonNodeStation) {
                    ((ContainerCommonDysonNodeStation) menu).handle(player, request);
                }
            });
            return null;
        }, Request.class, 0, Side.SERVER);
        channel.registerMessage((snapshot, context) -> {
            clientReceiver.accept(snapshot);
            return null;
        }, Snapshot.class, 1, Side.CLIENT);
    }

    public static boolean isAvailable() {return channel != null;}

    public static void processRequests() {
        for (int i = 0; i < 64; i++) {
            Runnable request = requests.poll();
            if (request == null) break;
            request.run();
        }
    }

    public static void clear() {requests.clear();}
    public static void request(Request request) {channel.sendToServer(request);}
    public static void snapshot(EntityPlayerMP player, Snapshot snapshot) {channel.sendTo(snapshot, player);}

    public static final class Request implements IMessage {
        public int window, starId, x, y, level, type;
        public long session, revision, confirmation;
        public DysonProjects.Operation operation;

        public Request() {}

        public Request(int window, long session, int starId, long revision, DysonProjects.Operation operation,
                       int x, int y, int level, int type, long confirmation) {
            this.window = window;
            this.session = session;
            this.starId = starId;
            this.revision = revision;
            this.operation = operation;
            this.x = x;
            this.y = y;
            this.level = level;
            this.type = type;
            this.confirmation = confirmation;
        }

        @Override public void fromBytes(ByteBuf data) {
            window = data.readInt();
            session = data.readLong();
            starId = data.readInt();
            revision = data.readLong();
            int action = data.readUnsignedByte();
            operation = action < OPERATIONS.length ? OPERATIONS[action] : null;
            x = data.readInt();
            y = data.readInt();
            level = data.readInt();
            type = data.readInt();
            confirmation = data.readLong();
        }

        @Override public void toBytes(ByteBuf data) {
            data.writeInt(window).writeLong(session).writeInt(starId).writeLong(revision).writeByte(operation.ordinal());
            data.writeInt(x).writeInt(y).writeInt(level).writeInt(type).writeLong(confirmation);
        }
    }

    public static final class Snapshot implements IMessage {
        private static final int MAX_NBT_BYTES = 2 * 1024 * 1024;
        public int window, starId;
        public long session, revision, confirmation;
        public boolean canPlan, canRetire, reply;
        public DysonProjects.Result result;
        public NBTTagCompound project;

        public Snapshot() {}

        public Snapshot(int window, long session, int starId, long revision, boolean canPlan, boolean canRetire,
                        DysonProjects.Result result, long confirmation, boolean reply, NBTTagCompound project) {
            this.window = window;
            this.session = session;
            this.starId = starId;
            this.revision = revision;
            this.canPlan = canPlan;
            this.canRetire = canRetire;
            this.result = result;
            this.confirmation = confirmation;
            this.reply = reply;
            this.project = project;
        }

        @Override public void fromBytes(ByteBuf data) {
            window = data.readInt();
            session = data.readLong();
            starId = data.readInt();
            revision = data.readLong();
            canPlan = data.readBoolean();
            canRetire = data.readBoolean();
            reply = data.readBoolean();
            result = DysonProjects.Result.values()[data.readUnsignedByte()];
            confirmation = data.readLong();
            int length = ByteBufUtils.readVarShort(data);
            if (length > MAX_NBT_BYTES || length > data.readableBytes()) throw new IllegalArgumentException("Invalid Dyson snapshot length");
            byte[] compressed = new byte[length];
            data.readBytes(compressed);
            try {
                project = CompressedStreamTools.func_152457_a(compressed, new NBTSizeTracker(MAX_NBT_BYTES));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override public void toBytes(ByteBuf data) {
            data.writeInt(window).writeLong(session).writeInt(starId).writeLong(revision);
            data.writeBoolean(canPlan).writeBoolean(canRetire).writeBoolean(reply).writeByte(result.ordinal());
            data.writeLong(confirmation);
            // A full sphere can exceed writeTag's signed short; Forge varshorts keep small snapshots identical.
            try {
                byte[] compressed = CompressedStreamTools.compress(project);
                ByteBufUtils.writeVarShort(data, compressed.length);
                data.writeBytes(compressed);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
