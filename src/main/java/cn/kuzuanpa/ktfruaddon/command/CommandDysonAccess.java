package cn.kuzuanpa.ktfruaddon.command;

import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import zmaster587.advancedRocketry.dimension.DimensionManager;

import java.util.List;

public final class CommandDysonAccess extends CommandBase {
    @Override public String getCommandName() {return "dysonaccess";}
    @Override public String getCommandUsage(ICommandSender sender) {return "ktfru.dyson.access.usage";}
    @Override public int getRequiredPermissionLevel() {return 0;}

    @Override public void processCommand(ICommandSender sender, String[] args) {
        if (args.length != 3 || (!"plan".equals(args[2]) && !"read".equals(args[2]) && !"launch".equals(args[2]))) {
            throw new WrongUsageException(getCommandUsage(sender));
        }
        EntityPlayerMP owner = getCommandSenderAsPlayer(sender);
        int starId = parseInt(sender, args[0]);
        EntityPlayerMP target = getPlayer(sender, args[1]);
        DysonProjects projects = DysonProjects.get();
        if (projects == null || !projects.isReady() || DimensionManager.getInstance().getStar(starId) == null) {
            throw new CommandException("ktfru.dyson.access.denied");
        }
        boolean changed;
        switch (args[2]) {
            case "plan":
                changed = projects.grantPlanning(starId, owner.getUniqueID(), target.getUniqueID(), true);
                break;
            case "launch":
                changed = projects.grantLaunch(starId, owner.getUniqueID(), target.getUniqueID(), true);
                break;
            default:
                changed = projects.grantPlanning(starId, owner.getUniqueID(), target.getUniqueID(), false)
                        && projects.grantLaunch(starId, owner.getUniqueID(), target.getUniqueID(), false);
        }
        if (!changed) throw new CommandException("ktfru.dyson.access.denied");
        sender.addChatMessage(new ChatComponentTranslation("ktfru.dyson.access.updated", args[1], starId));
    }

    @Override public List<?> addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 2) return getListOfStringsMatchingLastWord(args, MinecraftServer.getServer().getAllUsernames());
        return args.length == 3 ? getListOfStringsMatchingLastWord(args, "plan", "launch", "read") : null;
    }
}
