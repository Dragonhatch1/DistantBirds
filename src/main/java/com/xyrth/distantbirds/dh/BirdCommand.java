package com.xyrth.distantbirds.dh;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.util.ChatComponentText;

import com.seibel.distanthorizons.api.DhApi;
import com.xyrth.distantbirds.Config;
import com.xyrth.distantbirds.client.BirdModel;

/**
 * Client command that finds new flocks around the player. "biome" tells which birds live here. For testing, it can
 * instead start one flock on a simple loop:
 * at a given distance, or where it keeps crossing between the close and distant versions.
 * Any bird can fly the loop, for example "/distantbirds 60 bald_eagle".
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
        return "/distantbirds [biome | blocks [bird] | swap [bird]]";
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
        } else if ("biome".equals(args[0])) {
            result = manager.describeBiome();
        } else {
            BirdModel model = args.length > 1 ? findModel(args[1]) : BirdModel.GOOSE;
            int distance = "swap".equals(args[0]) ? FlockManager.AT_SWAP : parseIntBounded(sender, args[0], 0, 8192);
            result = manager.startTestLoop(distance, model);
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

    private static BirdModel findModel(String name) {
        StringBuilder names = new StringBuilder();
        for (BirdModel model : BirdModel.ALL) {
            if (model.name.equals(name)) {
                return model;
            }
            names.append(' ')
                .append(model.name);
        }
        throw new WrongUsageException("Unknown bird. Choose from:" + names);
    }
}
