
package com.orangemc.doommace;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class DoomMace extends JavaPlugin implements CommandExecutor {

    private NamespacedKey maceKey;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    private DoomMaceListener maceListener;

    @Override
    public void onEnable() {
        maceKey = new NamespacedKey(this, "doom_mace");

        saveDefaultConfig();

        maceListener = new DoomMaceListener(this);

        getServer().getPluginManager().registerEvents(
                maceListener, this
        );

        getCommand("doommace").setExecutor(this);

        getLogger().info("DoomMaceV2 enabled successfully!");
    }

    public NamespacedKey getMaceKey() {
        return maceKey;
    }

    public Map<UUID, Long> getCooldowns() {
        return cooldowns;
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
        if (!sender.hasPermission("doommace.admin")) {
            sender.sendMessage("§cYou don't have permission!");
            return true;
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {

            Player target = Bukkit.getPlayerExact(args[1]);

            if (target == null) {
                sender.sendMessage("§cPlayer is not online!");
                return true;
            }

            target.getInventory().addItem(
                    maceListener.createDoomMace()
            );

            sender.sendMessage(
                    "§aYou gave the Doom Mace to " + target.getName()
            );

            target.sendMessage(
                    "§4§lYou received the DOOM MACE!"
            );

            return true;
        }

        sender.sendMessage("§cUsage: /doommace give <player>");
        return true;
    }
}
