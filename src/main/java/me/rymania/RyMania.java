package me.rymania;

import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class RyMania extends JavaPlugin {
    private Game game;

    @Override public void onEnable() {
        saveDefaultConfig();
        Items.KEY = new NamespacedKey(this, "item");
        MapGen map = new MapGen();
        World world = new WorldCreator("rymania_island").generator(map).createWorld();
        world.setSpawnLocation(MapGen.LOBBY, MapGen.LOBBY_Y + 1, MapGen.LOBBY);
        world.setAutoSave(false);
        game = new Game(this, world, map);
        getServer().getPluginManager().registerEvents(new Events(game), this);
        getServer().getScheduler().runTaskTimer(this, game::tick, 1, 1);
    }

    @Override public void onDisable() { if (game != null) game.reset(); }

    void addStat(Player p, String stat) {
        String path = "stats." + p.getUniqueId() + "." + stat;
        getConfig().set(path, getConfig().getInt(path) + 1);
        saveConfig();
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length > 0 ? args[0].toLowerCase() : "";
        if (sub.equals("stats") && sender instanceof Player p) {
            String path = "stats." + p.getUniqueId() + ".";
            p.sendMessage("Wins: " + getConfig().getInt(path + "wins") + "  Kills: " + getConfig().getInt(path + "kills"));
        } else if ((sub.equals("start") || sub.equals("stop")) && sender.isOp()) {
            if (sub.equals("start")) game.startCountdown(); else game.reset();
            sender.sendMessage("OK");
        } else return false;
        return true;
    }
}
