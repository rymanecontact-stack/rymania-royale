package me.rymania;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import java.util.*;

/** Plain Minecraft loot. Edit these tables to change what spawns. */
public class Items {
    private static final Material[] WEAPONS = {Material.STONE_SWORD, Material.IRON_SWORD, Material.IRON_SWORD,
        Material.DIAMOND_SWORD, Material.IRON_AXE, Material.BOW, Material.BOW, Material.CROSSBOW};
    private static final Material[] ARMOR = {
        Material.CHAINMAIL_HELMET, Material.CHAINMAIL_CHESTPLATE, Material.IRON_HELMET, Material.IRON_CHESTPLATE,
        Material.IRON_LEGGINGS, Material.IRON_BOOTS, Material.DIAMOND_HELMET, Material.DIAMOND_BOOTS};
    private static final Material[] RICH = {Material.DIAMOND_SWORD, Material.DIAMOND_CHESTPLATE,
        Material.DIAMOND_LEGGINGS, Material.DIAMOND_PICKAXE};

    private static ItemStack pick(Random r, Material[] from) { return new ItemStack(from[r.nextInt(from.length)]); }
    private static ItemStack stack(Material m, int min, int max, Random r) {
        return new ItemStack(m, min + r.nextInt(max - min + 1));
    }
    static ItemStack extra(Random r) {
        return switch (r.nextInt(14)) {
            case 0 -> stack(Material.GOLDEN_APPLE, 1, 3, r);
            case 1 -> stack(Material.ENDER_PEARL, 1, 3, r);
            case 2 -> stack(Material.COBWEB, 2, 8, r);
            case 3 -> stack(Material.TNT, 2, 6, r);
            case 4 -> new ItemStack(Material.FLINT_AND_STEEL);
            case 5 -> new ItemStack(Material.WATER_BUCKET);
            case 6 -> new ItemStack(Material.LAVA_BUCKET);
            case 7 -> new ItemStack(Material.SHIELD);
            case 8 -> stack(Material.WIND_CHARGE, 4, 12, r);
            case 9 -> stack(Material.IRON_INGOT, 4, 12, r);
            case 10 -> stack(Material.DIAMOND, 1, 4, r);
            case 11 -> pick(r, new Material[]{Material.IRON_PICKAXE, Material.IRON_SHOVEL});
            case 12 -> new ItemStack(Material.CRAFTING_TABLE);
            default -> stack(Material.OAK_PLANKS, 16, 48, r);
        };
    }
    static ItemStack floor(Random r) {
        return switch (r.nextInt(4)) {
            case 0 -> pick(r, WEAPONS);
            case 1 -> pick(r, ARMOR);
            case 2 -> stack(Material.ARROW, 6, 16, r);
            default -> extra(r);
        };
    }
    static void fill(Inventory inv, Random r, boolean rich) {
        List<ItemStack> loot = new ArrayList<>();
        loot.add(pick(r, WEAPONS));
        loot.add(pick(r, ARMOR));
        loot.add(pick(r, ARMOR));
        loot.add(stack(Material.ARROW, 8, 24, r));
        loot.add(stack(Material.COBBLESTONE, 24, 64, r));
        loot.add(stack(Material.GOLDEN_APPLE, 1, 2, r));
        for (int i = 0; i < 6; i++) loot.add(extra(r));
        if (rich) {
            ItemStack best = pick(r, RICH);
            best.addUnsafeEnchantment(best.getType() == Material.DIAMOND_SWORD ? Enchantment.SHARPNESS
                : best.getType() == Material.DIAMOND_PICKAXE ? Enchantment.EFFICIENCY : Enchantment.PROTECTION, 2);
            loot.add(best);
            loot.add(new ItemStack(Material.TOTEM_OF_UNDYING));
        }
        inv.clear();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.getSize(); i++) slots.add(i);
        Collections.shuffle(slots, r);
        for (int i = 0; i < loot.size(); i++) inv.setItem(slots.get(i), loot.get(i));
    }
}
