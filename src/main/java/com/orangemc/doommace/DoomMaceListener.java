
package com.orangemc.doommace;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DoomMaceListener implements Listener {

    private final DoomMace plugin;
    private final NamespacedKey recipeKey;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    private static final double SMASH_DAMAGE = 30.0;
    private static final double EXPLOSION_RADIUS = 5.0;
    private static final long COOLDOWN_MS = 18_000L;

    public DoomMaceListener(DoomMace plugin) {
        this.plugin = plugin;
        this.recipeKey = new NamespacedKey(plugin, "doom_mace_recipe");
        registerRecipe();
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
        if (item == null || item.getType() != Material.MACE || !item.hasItemMeta()) {
            return false;
        }

        return item.getItemMeta().getPersistentDataContainer().has(
                plugin.getMaceKey(),
                PersistentDataType.BYTE
        );
    }

    private void registerRecipe() {
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, createDoomMace());

        recipe.shape(
                "GPG",
                "SIS",
                "GPG"
        );

        recipe.setIngredient('G', Material.GOLD_BLOCK);
        recipe.setIngredient('P', Material.GUNPOWDER);
        recipe.setIngredient('S', Material.SAND);
        recipe.setIngredient('I', Material.IRON_SWORD);

        Bukkit.addRecipe(recipe);
    }

    @EventHandler
    public void onCraft(CraftItemEvent event) {
        if (!(event.getRecipe() instanceof ShapedRecipe recipe)) {
            return;
        }

        if (!recipe.getKey().equals(recipeKey)) {
            return;
        }

        if (plugin.getConfig().getBoolean("crafted-once", false)) {
            event.setCancelled(true);
            return;
        }

        plugin.getConfig().set("crafted-once", true);
        plugin.saveConfig();
    }

    @EventHandler
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }

        if (!isDoomMace(player.getInventory().getItemInMainHand())) {
            return;
        }

        event.setDamage(event.getDamage() * 1.5);
    }

    @EventHandler
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();

        if (!isDoomMace(player.getInventory().getItemInMainHand())) {
            return;
        }

        event.setCancelled(true);

        long now = System.currentTimeMillis();
        long readyAt = cooldowns.getOrDefault(player.getUniqueId(), 0L);

        if (now < readyAt) {
            long remaining = (readyAt - now + 999) / 1000;
            player.sendMessage("§cDoom Smash is recharging! §7(" + remaining + "s)");
            return;
        }

        cooldowns.put(player.getUniqueId(), now + COOLDOWN_MS);
        doomSmash(player);
    }

    private void doomSmash(Player player) {
        Location center = player.getLocation().add(0, 0.5, 0);
        World world = player.getWorld();

        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.7f);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, center, 1);
        world.spawnParticle(Particle.DUST, center, 100,
                2.0, 1.5, 2.0,
                new Particle.DustOptions(org.bukkit.Color.fromRGB(150, 0, 0), 2.0f));

        // Damage nearby living entities, excluding the wielder.
        for (Entity entity : world.getNearbyEntities(
                center, EXPLOSION_RADIUS, EXPLOSION_RADIUS, EXPLOSION_RADIUS)) {

            if (!(entity instanceof LivingEntity target) || target.equals(player)) {
                continue;
            }

            if (target.getLocation().distance(center) > EXPLOSION_RADIUS) {
                continue;
            }

            target.damage(SMASH_DAMAGE, player);

            Vector knockback = target.getLocation().toVector()
                    .subtract(center.toVector());

            if (knockback.lengthSquared() > 0) {
                knockback.normalize().multiply(1.15);
                knockback.setY(0.35);
                target.setVelocity(knockback);
            }
        }

        // Break nearby blocks in a five-block spherical area.
        int radius = (int) Math.ceil(EXPLOSION_RADIUS);

        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + y * y + z * z > EXPLOSION_RADIUS * EXPLOSION_RADIUS) {
                        continue;
                    }

                    Block block = world.getBlockAt(
                            center.getBlockX() + x,
                            center.getBlockY() + y,
                            center.getBlockZ() + z
                    );

                    if (block.getType().isAir()
                            || block.getType() == Material.BEDROCK
                            || block.getState() instanceof org.bukkit.block.Container) {
                        continue;
                    }

                    block.breakNaturally();
                }
            }
        }

        player.sendMessage("§4§lDOOM SMASH! §cYour mace unleashed destruction!");
    }
}
