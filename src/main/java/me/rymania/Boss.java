package me.rymania;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vindicator;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/** The Mace Titan guards the arena. Every 8 seconds he leaps and slams the ground. */
public class Boss {
    private final Game game;
    private final BossBar bar = BossBar.bossBar(Component.text("The Mace Titan", NamedTextColor.RED), 1f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
    private final Location home;
    Vindicator mob;
    private int timer;
    private boolean leaping;

    Boss(Game game) {
        this.game = game;
        home = new Location(game.world, 65.5, MapGen.GROUND + 1, -49.5);
    }

    private static ItemStack mace() {
        ItemStack mace = new ItemStack(Material.MACE);
        mace.addUnsafeEnchantment(Enchantment.DENSITY, 3);
        mace.addUnsafeEnchantment(Enchantment.WIND_BURST, 1);
        return mace;
    }

    void spawn() {
        // keep the arena loaded so he stays put
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            game.world.addPluginChunkTicket((home.getBlockX() >> 4) + x, (home.getBlockZ() >> 4) + z, game.plugin);
        mob = game.world.spawn(home, Vindicator.class, v -> {
            v.getAttribute(Attribute.MAX_HEALTH).setBaseValue(200);
            v.setHealth(200);
            v.getAttribute(Attribute.SCALE).setBaseValue(1.8);
            v.getAttribute(Attribute.KNOCKBACK_RESISTANCE).setBaseValue(0.8);
            v.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(4);
            v.getEquipment().setItemInMainHand(mace());
            v.getEquipment().setItemInMainHandDropChance(0);
            v.customName(Component.text("The Mace Titan", NamedTextColor.RED));
            v.setCustomNameVisible(true);
            v.setRemoveWhenFarAway(false);
            v.setCanJoinRaid(false);
            v.setPatrolLeader(false);
        });
    }

    void tick() {
        if (mob == null || !mob.isValid()) return;
        bar.progress((float) Math.clamp(mob.getHealth() / 200, 0, 1));
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getWorld() == game.world && p.getLocation().distanceSquared(home) < 40 * 40) p.showBossBar(bar);
            else p.hideBossBar(bar);
        }
        if (mob.getLocation().distanceSquared(home) > 30 * 30) mob.teleport(home);
        if (leaping && mob.isOnGround() && timer > 10) slam();
        if (++timer < 160) return;
        for (Player p : mob.getLocation().getNearbyPlayers(20)) {
            if (!game.alive.contains(p.getUniqueId())) continue;
            Vector jump = p.getLocation().toVector().subtract(mob.getLocation().toVector()).multiply(0.1);
            mob.setVelocity(jump.setY(1.1));
            leaping = true;
            timer = 0;
            break;
        }
    }

    private void slam() {
        leaping = false;
        game.world.playSound(mob.getLocation(), Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 2, 1);
        game.world.spawnParticle(Particle.EXPLOSION, mob.getLocation(), 12, 3, .2, 3, 0);
        for (Player p : mob.getLocation().getNearbyPlayers(6)) {
            if (!game.alive.contains(p.getUniqueId())) continue;
            p.damage(7, mob);
            p.setVelocity(new Vector(0, 0.9, 0));
        }
    }

    void defeated(Player killer) {
        Location at = mob.getLocation();
        game.world.dropItemNaturally(at, mace());
        game.world.dropItemNaturally(at, new ItemStack(Material.NETHERITE_CHESTPLATE));
        game.world.dropItemNaturally(at, new ItemStack(Material.WIND_CHARGE, 32));
        game.world.dropItemNaturally(at, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 2));
        Bukkit.broadcast(Component.text("The Mace Titan has fallen" + (killer == null ? "!" : " to " + killer.getName() + "!"), NamedTextColor.GOLD));
        remove();
    }

    void remove() {
        if (mob != null) mob.remove();
        mob = null;
        leaping = false;
        timer = 0;
        for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bar);
        game.world.removePluginChunkTickets(game.plugin);
    }
}
