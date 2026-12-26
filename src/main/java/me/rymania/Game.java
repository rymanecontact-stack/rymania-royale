package me.rymania;

import io.papermc.paper.entity.TeleportFlag;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scoreboard.*;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import java.util.*;

public class Game {
    enum State { LOBBY, COUNTDOWN, RUNNING, ENDING }
    final RyMania plugin; final World world; final MapGen map;
    final Random random = new Random();
    State state = State.LOBBY;
    Boss boss;
    final Set<UUID> alive = new HashSet<>(), dropping = new HashSet<>(), gliding = new HashSet<>();
    final Map<UUID, Integer> kills = new HashMap<>();
    final Map<UUID, Long> safeFall = new HashMap<>();
    final Map<Location, BlockData> changed = new LinkedHashMap<>();
    final Map<UUID, ArmorStand> seats = new HashMap<>();
    private final Map<BlockDisplay, Vector> bus = new HashMap<>();
    private final BossBar bar = BossBar.bossBar(Component.text("RyMania Royale"), 1f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
    private int tick, countdown, phase, phaseTick, started;
    private double cx, cz, size, fromX, fromZ, fromSize, toX, toZ, toSize;
    private Location busAt; private Vector busStep;
    private BlockDisplay crate; private Location crateTo;

    Game(RyMania plugin, World world, MapGen map) { this.plugin = plugin; this.world = world; this.map = map; boss = new Boss(this); }

    void toLobby(Player p) {
        p.leaveVehicle();
        p.getInventory().clear();
        p.setGameMode(GameMode.ADVENTURE);
        p.setHealth(20); p.setFoodLevel(20); p.setFireTicks(0); p.clearActivePotionEffects();
        p.teleport(new Location(world, MapGen.LOBBY + .5, MapGen.LOBBY_Y + 1, MapGen.LOBBY + .5));
    }

    void startCountdown() {
        if (state != State.LOBBY) return;
        state = State.COUNTDOWN;
        countdown = plugin.getConfig().getInt("countdown-seconds");
    }

    private void start() {
        state = State.RUNNING;
        phase = 0; phaseTick = 0;
        cx = cz = 0; size = 520;
        WorldBorder b = world.getWorldBorder();
        b.setCenter(0, 0); b.setSize(size); b.setDamageAmount(0); b.setWarningDistance(8);
        fillLoot();
        boss.spawn();
        double angle = random.nextDouble() * Math.PI * 2;
        busAt = new Location(world, Math.cos(angle) * 220, 160, Math.sin(angle) * 220);
        busStep = new Vector(-Math.cos(angle), 0, -Math.sin(angle)).multiply(0.9);
        spawnBus();
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            alive.add(id); kills.put(id, 0);
            toLobby(p);
            p.teleport(busAt);
            ArmorStand seat = world.spawn(busAt, ArmorStand.class, s -> {
                s.setInvisible(true); s.setGravity(false); s.setMarker(true); s.setPersistent(false);
            });
            seat.addPassenger(p);
            seats.put(id, seat);
            p.showTitle(Title.title(Component.text("RyMania Royale", NamedTextColor.LIGHT_PURPLE),
                Component.text("Sneak to jump from the Sky Bus")));
        }
        started = alive.size();
    }

    private void part(Material m, float x, float y, float z, float w, float h, float d) {
        BlockDisplay e = world.spawn(busAt, BlockDisplay.class, s -> {
            s.setBlock(m.createBlockData()); s.setPersistent(false); s.setTeleportDuration(2);
            s.setTransformation(new Transformation(new Vector3f(x, y, z), new AxisAngle4f(), new Vector3f(w, h, d), new AxisAngle4f()));
        });
        bus.put(e, new Vector());
    }
    private void spawnBus() {
        part(Material.PURPLE_CONCRETE, -3, -2, -3, 6, 2, 6);
        part(Material.GLASS, -3, 0, -3, 6, 1.5f, 6);
        part(Material.YELLOW_CONCRETE, -3, 1.5f, -3, 6, .5f, 6);
        part(Material.MAGENTA_WOOL, -4, 6, -4, 8, 6, 8);
        part(Material.OAK_FENCE, -.5f, 2, -.5f, 1, 4, 1);
    }

    private void fillLoot() {
        world.getEntitiesByClass(Item.class).forEach(Entity::remove);
        for (int[] c : map.chests) {
            Block block = world.getBlockAt(c[0], c[1], c[2]);
            if (block.getType() != Material.CHEST) block.setType(Material.CHEST);
            // the boss arena and the pyramid hold the best loot
            boolean rich = Math.hypot(c[0] - 65, c[2] + 50) < 20 || Math.hypot(c[0] + 175, c[2] - 55) < 20;
            if (block.getState() instanceof Chest chest) Items.fill(chest.getBlockInventory(), random, rich);
        }
        for (MapGen.Poi p : MapGen.POIS) for (int i = 0; i < 16; i++) {
            int x = p.x() + random.nextInt(50) - 25, z = p.z() + random.nextInt(50) - 25;
            Location at = world.getHighestBlockAt(x, z).getLocation().add(.5, 1, .5);
            world.dropItem(at, Items.floor(random)).setUnlimitedLifetime(true);
        }
    }

    /** Called once when a player leaves the bus. */
    void jump(Player p) {
        ArmorStand seat = seats.remove(p.getUniqueId());
        if (seat == null) return;
        seat.removePassenger(p);
        seat.remove();
        dropping.add(p.getUniqueId());
        p.getInventory().addItem(new ItemStack(Material.STONE_PICKAXE), new ItemStack(Material.STONE_SHOVEL));
    }
    boolean canJump() { return busAt != null && busAt.distanceSquared(new Location(world, 0, 160, 0)) < 200 * 200; }

    void tick() {
        tick++;
        world.setTime(6000);
        if (tick % 20 == 0) second();
        if (state != State.RUNNING) return;
        if (busAt != null) moveBus();
        for (UUID id : new ArrayList<>(dropping)) fall(id);
        storm();
        boss.tick();
        moveCrate();
    }

    private void moveBus() {
        busAt.add(busStep);
        for (BlockDisplay d : bus.keySet()) d.teleport(busAt);
        for (var e : new ArrayList<>(seats.entrySet()))
            e.getValue().teleport(busAt, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        if (Math.hypot(busAt.getX(), busAt.getZ()) > 225 && busAt.toVector().dot(busStep) > 0) {
            for (UUID id : new ArrayList<>(seats.keySet())) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) jump(p);
            }
            bus.keySet().forEach(Entity::remove); bus.clear(); busAt = null;
        }
    }

    private void fall(UUID id) {
        Player p = Bukkit.getPlayer(id);
        if (p == null || p.isInWater() || (p.getLocation().getY() < 150 && p.isOnGround())) {
            dropping.remove(id); gliding.remove(id);
            safeFall.put(id, System.currentTimeMillis() + 2000);
            if (p != null) p.setGameMode(GameMode.SURVIVAL);
            return;
        }
        int above = p.getLocation().getBlockY() - world.getHighestBlockYAt(p.getLocation());
        if (above < 35 && gliding.add(id)) p.playSound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1, 1);
        boolean glide = gliding.contains(id);
        Vector v = p.getLocation().getDirection().setY(0);
        if (v.lengthSquared() > 0.01) v.normalize().multiply(glide ? 0.45 : 0.7);
        v.setY(glide ? -0.22 : p.getLocation().getPitch() > 45 ? -1.4 : -0.7);
        p.setVelocity(v);
        p.setFallDistance(0);
        if (glide) world.spawnParticle(Particle.CLOUD, p.getLocation().add(0, 2.5, 0), 6, .8, .1, .8, 0);
    }

    private void storm() {
        List<String> phases = plugin.getConfig().getStringList("storm");
        if (phase >= phases.size()) return;
        String[] s = phases.get(phase).split(",");
        int wait = Integer.parseInt(s[0].trim()) * 20, shrink = Integer.parseInt(s[1].trim()) * 20;
        if (phaseTick == 0) {
            fromX = cx; fromZ = cz; fromSize = size;
            toSize = Double.parseDouble(s[2].trim());
            double room = Math.max(0, (size - toSize) / 2);
            toX = cx + (random.nextDouble() * 2 - 1) * room;
            toZ = cz + (random.nextDouble() * 2 - 1) * room;
            Bukkit.broadcast(Component.text("Next safe zone centre: " + (int) toX + ", " + (int) toZ, NamedTextColor.AQUA));
            if (phase > 0) dropCrate();
        }
        phaseTick++;
        if (phaseTick > wait) {
            double t = Math.min(1, (phaseTick - wait) / (double) shrink);
            cx = fromX + (toX - fromX) * t; cz = fromZ + (toZ - fromZ) * t; size = fromSize + (toSize - fromSize) * t;
            world.getWorldBorder().setCenter(cx, cz);
            world.getWorldBorder().setSize(size);
        }
        boolean waiting = phaseTick <= wait;
        int left = (waiting ? wait - phaseTick : wait + shrink - phaseTick) / 20;
        bar.name(Component.text((waiting ? "Storm moves in " : "Storm closing ") + Math.max(0, left) + "s"));
        bar.progress((float) Math.clamp(waiting ? 1 - phaseTick / (double) Math.max(1, wait) : (phaseTick - wait) / (double) shrink, 0, 1));
        if (phaseTick >= wait + shrink && phase < phases.size() - 1) { phase++; phaseTick = 0; }
    }

    private void dropCrate() {
        int x = (int) (toX + (random.nextDouble() - .5) * toSize * .7), z = (int) (toZ + (random.nextDouble() - .5) * toSize * .7);
        if (crate != null) crate.remove();
        crateTo = world.getHighestBlockAt(x, z).getLocation().add(0, 1, 0);
        crate = world.spawn(crateTo.clone().add(0, 60, 0), BlockDisplay.class, d -> {
            d.setBlock(Material.GOLD_BLOCK.createBlockData()); d.setPersistent(false); d.setGlowing(true); d.setTeleportDuration(2);
        });
        Bukkit.broadcast(Component.text("Supply drop incoming at " + x + ", " + z + "!", NamedTextColor.GOLD));
    }
    private void moveCrate() {
        if (crate == null) return;
        Location next = crate.getLocation().subtract(0, .2, 0);
        if (next.getY() > crateTo.getY()) { crate.teleport(next); return; }
        crate.remove(); crate = null;
        Block block = crateTo.getBlock();
        remember(block);
        block.setType(Material.CHEST);
        if (block.getState() instanceof Chest chest) Items.fill(chest.getBlockInventory(), random, true);
    }

    private void second() {
        int online = Bukkit.getOnlinePlayers().size();
        if (state == State.LOBBY && online >= plugin.getConfig().getInt("min-players")) startCountdown();
        if (state == State.COUNTDOWN) {
            if (online == 0) state = State.LOBBY;
            else if (countdown-- <= 0) start();
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            p.setFoodLevel(20);
            board(p);
            if (state != State.RUNNING) { p.hideBossBar(bar); continue; }
            p.showBossBar(bar);
            if (!alive.contains(id)) continue;
            Location l = p.getLocation();
            boolean outside = Math.abs(l.getX() - cx) > size / 2 || Math.abs(l.getZ() - cz) > size / 2;
            if (outside && !seats.containsKey(id)) {
                String[] s = plugin.getConfig().getStringList("storm").get(phase).split(",");
                double hp = p.getHealth() - Double.parseDouble(s[3].trim());
                p.playSound(l, Sound.ENTITY_PLAYER_HURT_FREEZE, 1, 1);
                if (hp <= 0) eliminate(p, null); else p.setHealth(hp);
            }
        }
    }

    private void board(Player p) {
        Scoreboard sb = p.getScoreboard();
        if (sb == Bukkit.getScoreboardManager().getMainScoreboard()) {
            sb = Bukkit.getScoreboardManager().getNewScoreboard();
            p.setScoreboard(sb);
        }
        Objective o = sb.getObjective("rm");
        if (o == null) {
            o = sb.registerNewObjective("rm", Criteria.DUMMY, Component.text("RyMania Royale", NamedTextColor.LIGHT_PURPLE));
            o.setDisplaySlot(DisplaySlot.SIDEBAR);
            o.numberFormat(NumberFormat.blank());
        }
        String near = "Wilds";
        for (MapGen.Poi poi : MapGen.POIS)
            if (Math.hypot(p.getX() - poi.x(), p.getZ() - poi.z()) < 40) near = poi.name();
        String[] lines = state == State.RUNNING
            ? new String[]{"Alive: " + alive.size(), "Kills: " + kills.getOrDefault(p.getUniqueId(), 0), "Zone: " + (int) cx + ", " + (int) cz, "Area: " + near}
            : new String[]{"Players: " + Bukkit.getOnlinePlayers().size(), state == State.COUNTDOWN ? "Starting in " + countdown : "Waiting...", "", ""};
        for (int i = 0; i < lines.length; i++) {
            Score score = o.getScore("line" + i);
            score.setScore(10 - i);
            score.customName(Component.text(lines[i]));
        }
    }

    void eliminate(Player p, Player killer) {
        UUID id = p.getUniqueId();
        if (!alive.remove(id)) return;
        jump(p);
        dropping.remove(id); gliding.remove(id);
        for (ItemStack s : p.getInventory().getContents())
            if (s != null && !s.getType().isAir()) world.dropItemNaturally(p.getLocation(), s);
        p.getInventory().clear();
        p.setGameMode(GameMode.SPECTATOR);
        p.setHealth(20);
        String by = "";
        if (killer != null && killer != p) {
            kills.merge(killer.getUniqueId(), 1, Integer::sum);
            plugin.addStat(killer, "kills");
            by = " by " + killer.getName();
        }
        Bukkit.broadcast(Component.text(p.getName() + " was eliminated" + by + ". " + alive.size() + " left.", NamedTextColor.RED));
        if (alive.size() <= (started > 1 ? 1 : 0)) finish();
    }

    private void finish() {
        state = State.ENDING;
        for (UUID id : alive) {
            Player w = Bukkit.getPlayer(id);
            if (w == null) continue;
            plugin.addStat(w, "wins");
            Bukkit.getServer().showTitle(Title.title(Component.text("RYMANIA CHAMPION", NamedTextColor.GOLD), Component.text(w.getName())));
            world.spawn(w.getLocation().add(0, 2, 0), Firework.class, f -> {
                var meta = f.getFireworkMeta();
                meta.addEffect(FireworkEffect.builder().withColor(Color.PURPLE, Color.YELLOW).with(FireworkEffect.Type.BALL_LARGE).build());
                f.setFireworkMeta(meta);
            });
        }
        Bukkit.getScheduler().runTaskLater(plugin, this::reset, 200);
    }

    void remember(Block b) { changed.putIfAbsent(b.getLocation(), b.getBlockData()); }

    void reset() {
        state = State.LOBBY;
        boss.remove();
        changed.forEach((l, data) -> l.getBlock().setBlockData(data, false));
        changed.clear();
        seats.values().forEach(Entity::remove); seats.clear();
        bus.keySet().forEach(Entity::remove); bus.clear(); busAt = null;
        if (crate != null) crate.remove();
        crate = null;
        world.getEntitiesByClass(Item.class).forEach(Entity::remove);
        world.getEntitiesByClass(AbstractArrow.class).forEach(Entity::remove);
        world.getEntitiesByClass(TNTPrimed.class).forEach(Entity::remove);
        alive.clear(); dropping.clear(); gliding.clear(); safeFall.clear();
        world.getWorldBorder().reset();
        for (Player p : Bukkit.getOnlinePlayers()) { p.hideBossBar(bar); toLobby(p); }
    }
}
