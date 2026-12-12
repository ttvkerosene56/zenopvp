package club.pvp.command;

import club.pvp.util.Msg;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public final class DiscordCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Msg.send(sender, "§bJoin our Discord! §fhttps://discord.gg/77KUDvAx4a");
        return true;
    }
}
