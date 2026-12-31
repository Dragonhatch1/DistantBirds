package com.xyrth.distantbirds.dh;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;

import com.seibel.distanthorizons.api.DhApi;
import com.xyrth.distantbirds.Config;

/**
 * Temporary client command that reloads the config and puts the test goose ahead of the player: at the configured
 * distance, at a given distance, or where it keeps crossing between the close and distant versions.
 */
public class TestGooseCommand extends CommandBase {

    private final TestGoose goose;

    TestGooseCommand(TestGoose goose) {
        this.goose = goose;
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
            result = goose.placeAgain(Config.testDistance);
        } else if ("swap".equals(args[0])) {
            result = goose.placeAgain(TestGoose.AT_SWAP);
        } else {
            result = goose.placeAgain(parseIntBounded(sender, args[0], 0, 8192));
        }
        sender.addChatMessage(new ChatComponentText(result));
        if (!DhApi.Delayed.configs.graphics()
            .genericRendering()
            .renderingEnabled()
            .getValue()) {
            sender.addChatMessage(
                new ChatComponentText(
                    "Generic rendering is turned off in the Distant Horizons settings, so the goose is hidden."));
        }
    }
}
