
package com.orangemc.doommace;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

public class DoomMaceListener implements Listener {

    private final DoomMace plugin;

    public DoomMaceListener(DoomMace plugin) {
        this.plugin = plugin;
    }

    private double getSmashDamage() {
        return plugin.getConfig().getDouble(
                "doom-smash.damage", 30.0
        );
    }

    private double getExplosionRadius() {
        return plugin.getConfig().getDouble(
                "doom-smash.radius", 5.0
        );
    }

    private long getCooldownMs() {
        return plugin.getConfig().getLong(
                "doom-smash.cooldown-seconds", 18
        ) * 1000L;
    }

    public ItemStack createDoomMace() {
        ItemStack mace = new ItemStack(Material.MACE);
        ItemMeta meta = mace.getItemMeta();

        meta.setDisplayName("§4§lDOOM MACE");
        meta.setUnbreakable(true);

        meta.getPersistentDataContainer().set(
                plugin.getMaceKey(),
                PersistentDataType.BYTE,
                (byte) 1
        );

        mace.setItemMeta(meta);
        return mace;
    }

    private boolean isDoomMace(ItemStack item) {
        if (item == null || item.getType() != Material.MACE
                || !item.hasItemMeta()) {
            return false;
        }

        return item.getItemMeta().getPersistentDataContainer().has(
                plugin.getMaceKey(),
                PersistentDataType.BYTE
        );
    }

    @EventHandler
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }

        if (!isDoomMace(
                player.getInventory().getItemInMainHand())) {
            return;
        }

        double multiplier = plugin.getConfig().getDouble(
                "normal-attack-multiplier", 1.5
        );

        event.setDamage(event.getDamage() * multiplier);
    }

    @EventHandler
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Action action = event.getAction();

        if (action != Action.RIGHT_CLICK_AIR
                && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();

        if (!isDoomMace(
                player.getInventory().getItemInMainHand())) {
            return;
        }

        event.setCancelled(true);

        long now = System.currentTimeMillis();
        long readyAt = plugin.getCooldowns().getOrDefault(
                player.getUniqueId(), 0L
        );

        if (now < readyAt) {
            long remaining = (readyAt - now + 999) / 1000;

            player.sendMessage(
                    "§cDoom Smash is recharging! §7("
                            + remaining + "s)"
            );
            return;
        }

        plugin.getCooldowns().put(
                player.getUniqueId(),
                now + getCooldownMs()
        );

        doomSmash(player);
    }

    private void doomSmash(Player player) {
        Location center = player.getLocation().add(0, 0.5, 0);
        World world = player.getWorld();

        if (plugin.getConfig().getBoolean(
                "effects.explosion-sound", true)) {
            world.playSound(
                    center,
                    Sound.ENTITY_GENERIC_EXPLODE,
                    2.0f,
                    0.7f
            );
        }

        if (plugin.getConfig().getBoolean(
                "effects.crimson-particles", true)) {
            world.spawnParticle(
                    Particle.EXPLOSION_EMITTER,
                    center,
                    1
            );

            world.spawnParticle(
                    Particle.DUST,
                    center,
                    100,
                    2.0, 1.5, 2.0,
                    new Particle.DustOptions(
                            Color.fromRGB(150, 0, 0),
                            2.0f
                    )
            );
        }

        double radius = getExplosionRadius();

        for (Entity entity : world.getNearbyEntities(
                center, radius, radius, radius)) {

            if (!(entity instanceof LivingEntity target)
                    || target.equals(player)) {
                continue;
            }

            if (target.getLocation().distance(center) > radius) {
                continue;
            }

            target.damage(getSmashDamage(), player);

            Vector knockback = target.getLocation()
                    .toVector()
                    .subtract(center.toVector());

            if (knockback.lengthSquared() > 0) {
                knockback.normalize().multiply(1.15);
                knockback.setY(0.35);
                target.setVelocity(knockback);
            }
        }

        if (plugin.getConfig().getBoolean(
                "block-breaking", true)) {

            int blockRadius = (int) Math.ceil(radius);

            for (int x = -blockRadius; x <= blockRadius; x++) {
                for (int y = -blockRadius; y <= blockRadius; y++) {
                    for (int z = -blockRadius; z <= blockRadius; z++) {

                        if (x * x + y * y + z * z
                                > radius * radius) {
                            continue;
                        }

                        Block block = world.getBlockAt(
                                center.getBlockX() + x,
                                center.getBlockY() + y,
                                center.getBlockZ() + z
                        );

                        if (block.getType().isAir()
                                || block.getType() == Material.BEDROCK
                                || block.getState() instanceof Container) {
                            continue;
                        }

                        block.breakNaturally();
                    }
                }
            }
        }

        player.sendMessage(
                "§4§lDOOM SMASH! §cYour mace unleashed destruction!"
        );
    }
}
