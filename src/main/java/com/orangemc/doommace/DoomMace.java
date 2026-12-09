
package com.orangemc.doommace;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public final class DoomMace extends JavaPlugin {

    private NamespacedKey maceKey;

    @Override
    public void onEnable() {
        maceKey = new NamespacedKey(this, "doom_mace");

        saveDefaultConfig();

        getServer().getPluginManager().registerEvents(
                new DoomMaceListener(this),
                this
        );

        getLogger().info("DoomMaceV2 has been enabled!");
    }

    public NamespacedKey getMaceKey() {
        return maceKey;
    }
}
