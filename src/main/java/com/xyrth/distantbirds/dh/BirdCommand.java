package com.xyrth.distantbirds.dh;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;

import com.seibel.distanthorizons.api.DhApi;
import com.xyrth.distantbirds.Config;

/**
 * Client command that finds new flocks around the player. For testing, it can instead start one flock on a simple loop:
 * at a given distance, or where it keeps crossing between the close and distant versions.
 */
public class BirdCommand extends CommandBase {

    private final FlockManager manager;

    BirdCommand(FlockManager manager) {
        this.manager = manager;
    }

    @Override
    public String getCommandName() {
        return "distantbirds";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/distantbirds [blocks | swap]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        Config.reload();
        String result;
        if (args.length == 0) {
            result = manager.findNewFlocks();
        } else if ("swap".equals(args[0])) {
            result = manager.startTestLoop(FlockManager.AT_SWAP);
        } else {
            result = manager.startTestLoop(parseIntBounded(sender, args[0], 0, 8192));
        }
        sender.addChatMessage(new ChatComponentText(result));
        if (!DhApi.Delayed.configs.graphics()
            .genericRendering()
            .renderingEnabled()
            .getValue()) {
            sender.addChatMessage(
                new ChatComponentText(
                    "Generic rendering is turned off in the Distant Horizons settings, so distant birds are hidden."));
        }
    }
}
