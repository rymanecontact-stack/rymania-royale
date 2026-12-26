package me.rymania;

import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import java.util.*;

public class Events implements Listener {
    private final Game game;
    Events(Game game) { this.game = game; }

    private boolean playing(Player p) { return game.state == Game.State.RUNNING && game.alive.contains(p.getUniqueId()); }

    @EventHandler public void join(PlayerJoinEvent e) {
        game.toLobby(e.getPlayer());
        if (game.state == Game.State.RUNNING) e.getPlayer().setGameMode(GameMode.SPECTATOR);
    }
    @EventHandler public void quit(PlayerQuitEvent e) { game.eliminate(e.getPlayer(), null); }

    @EventHandler public void dismount(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p) || !(e.getDismounted() instanceof ArmorStand) || !playing(p)) return;
        // forced drops remove the seat first, so never block those
        if (!game.seats.containsKey(p.getUniqueId()) || !p.isSneaking()) return;
        if (!game.canJump()) { e.setCancelled(true); return; }
        Bukkit.getScheduler().runTask(game.plugin, () -> game.jump(p));
    }

    @EventHandler(ignoreCancelled = true) public void damage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        UUID id = p.getUniqueId();
        boolean safe = !playing(p) || game.dropping.contains(id) || (e.getCause() == EntityDamageEvent.DamageCause.FALL
            && game.safeFall.getOrDefault(id, 0L) > System.currentTimeMillis());
        if (safe) { e.setCancelled(true); return; }
        if (e.getFinalDamage() < p.getHealth()) return;
        // let a held totem do its job
        var inv = p.getInventory();
        if (inv.getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
            || inv.getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING) return;
        e.setCancelled(true);
        game.eliminate(p, e.getDamageSource().getCausingEntity() instanceof Player k ? k : null);
    }

    @EventHandler public void bossDeath(EntityDeathEvent e) {
        if (e.getEntity() != game.boss.mob) return;
        e.getDrops().clear();
        game.boss.defeated(e.getEntity().getKiller());
    }

    // Break anything except bedrock; every change is recorded so the map resets
    @EventHandler(ignoreCancelled = true) public void breaking(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE) return;
        if (!playing(p) || e.getBlock().getType() == Material.BEDROCK) { e.setCancelled(true); return; }
        rememberAround(e.getBlock());
    }
    private void rememberAround(Block b) {
        game.remember(b);
        for (BlockFace f : new BlockFace[]{BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST})
            game.remember(b.getRelative(f));
    }
    private boolean running(Block b) { return game.state != Game.State.LOBBY && b.getWorld() == game.world; }

    @EventHandler(ignoreCancelled = true) public void place(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE) return;
        if (!playing(p)) { e.setCancelled(true); return; }
        game.changed.putIfAbsent(e.getBlock().getLocation(), e.getBlockReplacedState().getBlockData());
    }
    @EventHandler(ignoreCancelled = true) public void empty(PlayerBucketEmptyEvent e) { if (running(e.getBlock())) game.remember(e.getBlock()); }
    @EventHandler(ignoreCancelled = true) public void fill(PlayerBucketFillEvent e) { if (running(e.getBlock())) game.remember(e.getBlock()); }
    @EventHandler(ignoreCancelled = true) public void flow(BlockFromToEvent e) { if (running(e.getToBlock())) game.remember(e.getToBlock()); }
    @EventHandler(ignoreCancelled = true) public void form(BlockFormEvent e) { if (running(e.getBlock())) game.remember(e.getBlock()); }
    @EventHandler(ignoreCancelled = true) public void spread(BlockSpreadEvent e) { if (running(e.getBlock())) game.remember(e.getBlock()); }
    @EventHandler(ignoreCancelled = true) public void burn(BlockBurnEvent e) { if (running(e.getBlock())) rememberAround(e.getBlock()); }
    @EventHandler(ignoreCancelled = true) public void primed(TNTPrimeEvent e) { if (running(e.getBlock())) game.remember(e.getBlock()); }
    @EventHandler(ignoreCancelled = true) public void falling(EntityChangeBlockEvent e) { if (running(e.getBlock())) game.remember(e.getBlock()); }
    @EventHandler(ignoreCancelled = true) public void explode(EntityExplodeEvent e) {
        if (game.state != Game.State.LOBBY) e.blockList().forEach(this::rememberAround);
    }
    @EventHandler public void decay(LeavesDecayEvent e) { e.setCancelled(true); }
    @EventHandler public void dropItem(PlayerDropItemEvent e) { if (!playing(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void mobs(CreatureSpawnEvent e) {
        if (e.getLocation().getWorld() == game.world && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CUSTOM) e.setCancelled(true);
    }
    @EventHandler public void weather(org.bukkit.event.weather.WeatherChangeEvent e) { if (e.toWeatherState()) e.setCancelled(true); }
}
