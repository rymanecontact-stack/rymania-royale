package me.rymania;

import org.bukkit.Material;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import java.util.*;

/** The island is fully deterministic: structures are planned once, then stamped into each chunk. */
public class MapGen extends ChunkGenerator {
    public record Poi(String name, int x, int z) {}
    private record Put(int x, int y, int z, Material m) {}

    public static final List<Poi> POIS = List.of(
        new Poi("Puddleford", 0, 0), new Poi("Stackworks", 140, 20), new Poi("Mossgrave Keep", -135, -60),
        new Poi("Neon Nook", 40, -140), new Poi("Cluck Ranch", -60, 135), new Poi("Frostpeak Lodge", 105, 120),
        new Poi("Titan Arena", 65, -50), new Poi("Dune Tomb", -175, 55), new Poi("Deepdelve Mine", -50, -165),
        new Poi("Wizard Spire", 165, -90));
    public static final int GROUND = 66, LOBBY = 1000, LOBBY_Y = 150;
    public final List<int[]> chests = new ArrayList<>();
    private final Map<Long, List<Put>> plan = new HashMap<>();

    public MapGen() {
        Random r = new Random(1234);
        for (int i = 1; i < POIS.size(); i++) road(POIS.get(i));
        for (int i = 0; i < 500; i++) {
            int x = r.nextInt(460) - 230, z = r.nextInt(460) - 230;
            if (Math.hypot(x, z) < 225 && poiDistance(x, z) > 38) tree(x, height(x, z), z, 4 + r.nextInt(3));
        }
        // Puddleford: cosy village round a fountain
        for (int[] o : new int[][]{{-22,-20},{12,-22},{-24,10},{10,12}})
            house(o[0], GROUND, o[1], 11, 9, 5, Material.OAK_PLANKS, Material.BRICKS);
        box(-3, GROUND+1, -3, 3, GROUND+1, 3, Material.STONE_BRICKS);
        box(-2, GROUND+1, -2, 2, GROUND+1, 2, Material.WATER);
        // Stackworks: shipping containers
        Material[] c = {Material.RED_CONCRETE, Material.BLUE_CONCRETE, Material.YELLOW_CONCRETE, Material.GREEN_CONCRETE};
        for (int i = 0; i < 9; i++) {
            int x = 118 + (i % 3) * 16, z = -2 + (i / 3) * 16;
            house(x, GROUND, z, 11, 6, 4, c[i % 4], c[i % 4]);
            if (i % 2 == 0) house(x, GROUND + 5, z, 11, 6, 4, c[(i + 1) % 4], c[(i + 1) % 4]);
        }
        // Mossgrave Keep: walls, corner towers, central hall
        for (int y = 1; y <= 6; y++) for (int i = -24; i <= 24; i++) {
            if (Math.abs(i) > 2 || y > 4) put(-135 + i, GROUND + y, -36, Material.MOSSY_STONE_BRICKS);
            put(-135 + i, GROUND + y, -84, Material.STONE_BRICKS);
            put(-159, GROUND + y, -60 + i, Material.STONE_BRICKS);
            put(-111, GROUND + y, -60 + i, Material.MOSSY_STONE_BRICKS);
        }
        for (int[] o : new int[][]{{-162,-87},{-114,-87},{-162,-39},{-114,-39}})
            house(o[0], GROUND, o[1], 7, 7, 10, Material.COBBLESTONE, Material.DARK_OAK_PLANKS);
        house(-143, GROUND, -69, 17, 17, 7, Material.STONE_BRICKS, Material.DARK_OAK_PLANKS);
        // Neon Nook: towers with a chest on every floor
        int[][] towers = {{18,-162,4},{46,-165,6},{20,-132,5},{50,-134,3}};
        Material[] neon = {Material.MAGENTA_CONCRETE, Material.CYAN_CONCRETE, Material.PURPLE_CONCRETE, Material.LIME_CONCRETE};
        for (int t = 0; t < towers.length; t++)
            for (int f = 0; f < towers[t][2]; f++)
                house(towers[t][0], GROUND + f * 5, towers[t][1], 11, 11, 4, neon[t], Material.SMOOTH_STONE);
        // Cluck Ranch: barns, hay, fields
        house(-80, GROUND, 118, 17, 13, 7, Material.RED_TERRACOTTA, Material.SPRUCE_PLANKS);
        house(-48, GROUND, 140, 11, 9, 5, Material.BIRCH_PLANKS, Material.SPRUCE_PLANKS);
        for (int i = 0; i < 12; i++) box(-60 + i * 2, GROUND+1, 108, -60 + i * 2, GROUND+1 + i % 2, 118, Material.HAY_BLOCK);
        // Frostpeak Lodge
        box(80, GROUND, 95, 130, GROUND, 145, Material.SNOW_BLOCK);
        house(92, GROUND, 108, 21, 15, 7, Material.SPRUCE_PLANKS, Material.SNOW_BLOCK);
        house(118, GROUND, 130, 9, 9, 5, Material.SPRUCE_LOG, Material.SNOW_BLOCK);
        // Titan Arena: boss ring with four gates
        for (int x = -18; x <= 18; x++) for (int z = -18; z <= 18; z++) {
            double d = Math.hypot(x, z);
            if (d > 18) continue;
            put(65 + x, GROUND, -50 + z, Material.POLISHED_DEEPSLATE);
            if (d >= 16.5 && Math.abs(x) > 2 && Math.abs(z) > 2)
                box(65 + x, GROUND+1, -50 + z, 65 + x, GROUND+6, -50 + z, Material.DEEPSLATE_BRICKS);
        }
        for (int[] o : new int[][]{{-11,-11},{11,-11},{-11,11},{11,11}}) chest(65 + o[0], GROUND+1, -50 + o[1]);
        // Dune Tomb: stepped pyramid with a treasure room
        box(-197, GROUND, 33, -153, GROUND, 77, Material.SAND);
        for (int i = 0; i < 12; i++) box(-189+i, GROUND+1+i, 41+i, -161-i, GROUND+1+i, 69-i, Material.SANDSTONE);
        box(-181, GROUND+1, 49, -169, GROUND+5, 61, Material.AIR);
        box(-176, GROUND+1, 61, -174, GROUND+3, 69, Material.AIR);
        for (int[] o : new int[][]{{-180,50},{-170,50},{-180,60},{-170,60},{-175,50}}) chest(o[0], GROUND+1, o[1]);
        // Deepdelve Mine: a hut over a shaft with two loot tunnels
        house(-55, GROUND, -170, 11, 11, 5, Material.COBBLESTONE, Material.SPRUCE_PLANKS);
        box(-51, 46, -166, -49, GROUND, -164, Material.AIR);
        box(-80, 46, -166, -20, 49, -164, Material.AIR);
        box(-51, 46, -195, -49, 49, -135, Material.AIR);
        box(-50, 46, -166, -50, GROUND, -166, Material.LADDER);
        for (int[] o : new int[][]{{-79,-165},{-65,-165},{-35,-165},{-21,-165},{-50,-194},{-50,-136}}) chest(o[0], 46, o[1]);
        // Wizard Spire: tall tower, loot on every floor
        for (int f = 0; f < 7; f++)
            house(160, GROUND + f * 5, -95, 11, 11, 4, f % 2 == 0 ? Material.DEEPSLATE_BRICKS : Material.PURPUR_BLOCK, Material.DARK_OAK_PLANKS);
        // Lobby platform
        box(LOBBY-12, LOBBY_Y, LOBBY-12, LOBBY+12, LOBBY_Y, LOBBY+12, Material.PURPLE_STAINED_GLASS);
        for (int i = -12; i <= 12; i++) for (int[] e : new int[][]{{i,-12},{i,12},{-12,i},{12,i}})
            box(LOBBY+e[0], LOBBY_Y+1, LOBBY+e[1], LOBBY+e[0], LOBBY_Y+3, LOBBY+e[1], Material.GLASS);
    }

    private void put(int x, int y, int z, Material m) {
        plan.computeIfAbsent(key(x >> 4, z >> 4), k -> new ArrayList<>()).add(new Put(x, y, z, m));
    }
    private static long key(int x, int z) { return ((long) x << 32) | (z & 0xffffffffL); }
    private void box(int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) put(x, y, z, m);
    }
    /** Hollow room with floor, roof, two doors, windows, a ladder and one chest. y = floor level. */
    private void house(int x, int y, int z, int w, int d, int h, Material wall, Material roof) {
        int x2 = x + w - 1, z2 = z + d - 1, mx = x + w / 2, top = y + h;
        box(x, y, z, x2, y, z2, Material.SMOOTH_STONE);
        box(x, y+1, z, x2, top, z2, wall);
        box(x+1, y+1, z+1, x2-1, top-1, z2-1, Material.AIR);
        box(x, top, z, x2, top, z2, roof);
        for (int i = x + 2; i < x2 - 1; i += 3) { put(i, y+2, z, Material.GLASS); put(i, y+2, z2, Material.GLASS); }
        box(mx, y+1, z, mx, y+2, z, Material.AIR);
        box(mx, y+1, z2, mx, y+2, z2, Material.AIR);
        box(x2-1, y+1, z2-1, x2-1, top, z2-1, Material.LADDER);
        chest(x+1, y+1, z+1);
        chest(x+1, y+1, z2-1);
    }
    private void chest(int x, int y, int z) {
        put(x, y, z, Material.CHEST);
        chests.add(new int[]{x, y, z});
    }
    /** Fixed ore placement so tunnelling pays off. */
    private static Material underground(int x, int y, int z) {
        int n = Math.floorMod((x * 73856093) ^ (y * 19349663) ^ (z * 83492791), 1000);
        if (n < 25) return Material.COAL_ORE;
        if (n < 45) return Material.IRON_ORE;
        if (n < 53) return Material.GOLD_ORE;
        if (n < 57 && y < 48) return Material.DIAMOND_ORE;
        return Material.STONE;
    }
    private void tree(int x, int y, int z, int h) {
        box(x-2, y+h-1, z-2, x+2, y+h, z+2, Material.OAK_LEAVES);
        box(x-1, y+h+1, z-1, x+1, y+h+1, z+1, Material.OAK_LEAVES);
        box(x, y+1, z, x, y+h, z, Material.OAK_LOG);
    }
    private void road(Poi p) {
        int steps = (int) Math.hypot(p.x, p.z);
        for (int i = 0; i <= steps; i++) {
            int x = p.x * i / steps, z = p.z * i / steps;
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++)
                put(x+a, height(x+a, z+b), z+b, Material.DIRT_PATH);
        }
    }
    private static double poiDistance(int x, int z) {
        double best = 1e9;
        for (Poi p : POIS) best = Math.min(best, Math.hypot(x - p.x, z - p.z));
        return best;
    }
    public static int height(int x, int z) {
        double hills = 66 + 5 * Math.sin(x / 31.0) * Math.cos(z / 27.0) + 3 * Math.sin((x + z) / 17.0);
        double flat = Math.clamp((poiDistance(x, z) - 35) / 20.0, 0, 1);
        double h = GROUND + (hills - GROUND) * flat;
        double coast = Math.clamp((Math.hypot(x, z) - 215) / 35.0, 0, 1);
        return (int) Math.round(h - coast * 20);
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData data) {
        if (Math.abs(cx) <= 20 && Math.abs(cz) <= 20) {
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int h = height(cx * 16 + x, cz * 16 + z);
                data.setBlock(x, 30, z, Material.BEDROCK);
                for (int y = 31; y <= Math.max(h, 62); y++) {
                    Material m = y > h ? Material.WATER : y < h - 3 ? underground(cx * 16 + x, y, cz * 16 + z)
                        : h <= 63 ? Material.SAND : y == h ? Material.GRASS_BLOCK : Material.DIRT;
                    data.setBlock(x, y, z, m);
                }
            }
        }
        for (Put p : plan.getOrDefault(key(cx, cz), List.of())) data.setBlock(p.x & 15, p.y, p.z & 15, p.m);
    }
}
