package cn.kuzuanpa.ktfruaddon.api.network;

import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ContainerManagedStructure;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.network.NetHandlerPlayServer;

import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;

/** Carries the exact server-issued GUI selection the player saw when clicking Replace. */
public final class PacketManagedStructureReplace implements IMessage {
    private static final Queue<Runnable> requests = new ArrayBlockingQueue<>(1024);
    private static SimpleNetworkWrapper channel;

    private int windowId;
    private int token;

    public PacketManagedStructureReplace() {}

    private PacketManagedStructureReplace(int windowId, int token) {
        this.windowId = windowId;
        this.token = token;
    }

    public static void init() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel("kAdManaged");
        channel.registerMessage(PacketManagedStructureReplace::receive, PacketManagedStructureReplace.class, 0, Side.SERVER);
    }

    public static void send(int windowId, int token) {
        channel.sendToServer(new PacketManagedStructureReplace(windowId, token));
    }

    @Override public void fromBytes(ByteBuf buffer) {
        windowId = buffer.readInt();
        token = buffer.readInt();
    }

    @Override public void toBytes(ByteBuf buffer) {
        buffer.writeInt(windowId);
        buffer.writeInt(token);
    }

    private static IMessage receive(PacketManagedStructureReplace message, MessageContext context) {
        NetHandlerPlayServer connection = context.getServerHandler();
        EntityPlayerMP player = connection.playerEntity;
        requests.offer(() -> {
            if (!connection.netManager.isChannelOpen() || connection.playerEntity != player) return;
            Container menu = player.openContainer;
            if (menu instanceof ContainerManagedStructure && menu.windowId == message.windowId) {
                ((ContainerManagedStructure) menu).replaceSelectedPort(player, message.token);
            }
        });
        return null;
    }

    public static void processPendingRequests() {
        for (int processed = 0; processed < 64; processed++) {
            Runnable request = requests.poll();
            if (request == null) return;
            request.run();
        }
    }

    public static void clearPendingRequests() {requests.clear();}
}
