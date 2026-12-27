package pl.firestar.duels;

import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;
import org.bukkit.plugin.Plugin;
import java.util.*;

/** Gotowe kity i areny tworzone przy pierwszym starcie. */
class Setup {
    static final String WORLD = "duels_areny";
    static class Empty extends ChunkGenerator {}

    final Duels pl;
    Setup(Duels pl) { this.pl = pl; }

    void run(boolean fresh) {
        World w = new WorldCreator(WORLD).generator(new Empty()).createWorld();
        if (w == null) { pl.getLogger().severe("Nie udalo sie utworzyc swiata " + WORLD); return; }
        w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        w.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        w.setTime(6000);
        if (pl.kitNames().isEmpty()) kits();
        if (pl.arenaNames().isEmpty()) arenas(w);
        Plugin mv = Bukkit.getPluginManager().getPlugin("Multiverse-Core");
        if (fresh && mv != null) {
            String flag = mv.getDescription().getVersion().startsWith("4") ? "-g" : "--generator";
            Bukkit.getScheduler().runTaskLater(pl, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                    "mv import " + WORLD + " normal " + flag + " FirestarDuels"), 40);
        }
    }

    static ItemStack it(Material m, int n) { return new ItemStack(m, n); }

    static ItemStack en(Material m, Enchantment e, int lvl) {
        ItemStack i = new ItemStack(m);
        i.addUnsafeEnchantment(e, lvl);
        i.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
        return i;
    }

    static ItemStack potion(Material m, PotionType type) {
        ItemStack i = new ItemStack(m);
        PotionMeta meta = (PotionMeta) i.getItemMeta();
        meta.setBasePotionType(type);
        i.setItemMeta(meta);
        return i;
    }

    static void armor(ItemStack[] k, String type, int prot) {
        String[] parts = {"BOOTS", "LEGGINGS", "CHESTPLATE", "HELMET"};
        for (int i = 0; i < 4; i++) {
            Material m = Material.valueOf(type + "_" + parts[i]);
            k[36 + i] = prot > 0 ? en(m, Enchantment.PROTECTION, prot) : new ItemStack(m);
        }
    }

    void kit(String name, Material icon, ItemStack[] items, String... flags) {
        String p = "kity." + name;
        if (pl.kits.contains(p)) return;
        pl.kits.set(p + ".ikona", icon.name());
        pl.kits.set(p + ".itemy", Arrays.asList(items));
        for (String f : flags) pl.kits.set(p + "." + f, true);
    }

    void kits() {
        ItemStack[] k = new ItemStack[41];
        armor(k, "DIAMOND", 0);
        k[0] = it(Material.DIAMOND_SWORD, 1);
        kit("Miecz", Material.DIAMOND_SWORD, k);

        k = new ItemStack[41];
        armor(k, "DIAMOND", 0);
        k[0] = it(Material.DIAMOND_AXE, 1);
        k[1] = it(Material.DIAMOND_SWORD, 1);
        k[2] = it(Material.CROSSBOW, 1);
        k[3] = it(Material.BOW, 1);
        k[9] = it(Material.ARROW, 6);
        k[40] = it(Material.SHIELD, 1);
        kit("Topor", Material.DIAMOND_AXE, k);

        k = new ItemStack[41];
        armor(k, "DIAMOND", 2);
        k[0] = en(Material.DIAMOND_SWORD, Enchantment.SHARPNESS, 2);
        k[1] = en(Material.DIAMOND_AXE, Enchantment.EFFICIENCY, 3);
        k[2] = en(Material.BOW, Enchantment.POWER, 1);
        k[3] = it(Material.GOLDEN_APPLE, 6);
        k[4] = it(Material.COBBLESTONE, 64);
        k[5] = it(Material.LAVA_BUCKET, 1);
        k[6] = it(Material.WATER_BUCKET, 1);
        k[9] = it(Material.ARROW, 16);
        k[40] = it(Material.SHIELD, 1);
        kit("UHC", Material.GOLDEN_APPLE, k, "budowanie", "bez-regeneracji");

        k = new ItemStack[41];
        armor(k, "DIAMOND", 2);
        k[0] = en(Material.DIAMOND_SWORD, Enchantment.SHARPNESS, 3);
        k[1] = it(Material.ENDER_PEARL, 16);
        for (int i = 2; i < 36; i++) k[i] = potion(Material.SPLASH_POTION, PotionType.STRONG_HEALING);
        k[7] = potion(Material.POTION, PotionType.STRONG_SWIFTNESS);
        k[8] = it(Material.COOKED_BEEF, 64);
        kit("NoDebuff", Material.SPLASH_POTION, k);

        k = new ItemStack[41];
        armor(k, "IRON", 0);
        k[0] = en(Material.BOW, Enchantment.POWER, 2);
        k[9] = it(Material.ARROW, 32);
        kit("Luk", Material.BOW, k);

        k = new ItemStack[41];
        armor(k, "NETHERITE", 4);
        k[0] = en(Material.NETHERITE_SWORD, Enchantment.SHARPNESS, 5);
        k[1] = it(Material.END_CRYSTAL, 64);
        k[2] = it(Material.OBSIDIAN, 64);
        k[3] = it(Material.ENDER_PEARL, 16);
        k[4] = it(Material.GOLDEN_APPLE, 64);
        k[5] = it(Material.TOTEM_OF_UNDYING, 1);
        for (int i = 9; i < 18; i++) k[i] = it(Material.TOTEM_OF_UNDYING, 1);
        k[40] = it(Material.TOTEM_OF_UNDYING, 1);
        kit("Crystal", Material.END_CRYSTAL, k, "budowanie");

        k = new ItemStack[41];
        armor(k, "NETHERITE", 4);
        k[0] = en(Material.NETHERITE_SWORD, Enchantment.SHARPNESS, 5);
        k[1] = en(Material.NETHERITE_AXE, Enchantment.SHARPNESS, 5);
        k[2] = it(Material.ENDER_PEARL, 16);
        k[3] = it(Material.GOLDEN_APPLE, 64);
        k[4] = it(Material.COBWEB, 32);
        k[5] = it(Material.WATER_BUCKET, 1);
        k[6] = it(Material.EXPERIENCE_BOTTLE, 64);
        k[40] = it(Material.TOTEM_OF_UNDYING, 1);
        kit("Anarchia", Material.NETHERITE_SWORD, k, "budowanie");

        kit("Boxing", Material.DIAMOND_CHESTPLATE, one(it(Material.DIAMOND_SWORD, 1)), "boxing");
        kit("Sumo", Material.SLIME_BALL, new ItemStack[41], "sumo");
        pl.save(pl.kits, "kits.yml");
    }

    static ItemStack[] one(ItemStack i) {
        ItemStack[] k = new ItemStack[41];
        k[0] = i;
        return k;
    }

    void arenas(World w) {
        Material[][] themes = {
                {Material.GRASS_BLOCK, Material.STONE_BRICKS}, {Material.SAND, Material.SMOOTH_SANDSTONE},
                {Material.SNOW_BLOCK, Material.PACKED_ICE}, {Material.SMOOTH_STONE, Material.RED_CONCRETE},
                {Material.GRASS_BLOCK, Material.DARK_OAK_PLANKS}, {Material.WHITE_CONCRETE, Material.BLACK_CONCRETE},
                {Material.PODZOL, Material.DEEPSLATE_BRICKS}, {Material.MOSS_BLOCK, Material.MOSSY_STONE_BRICKS}};
        for (int n = 0; n < themes.length; n++) {
            int cx = n * 200;
            for (int x = -21; x <= 21; x++)
                for (int z = -21; z <= 21; z++) {
                    boolean edge = Math.abs(x) >= 20 || Math.abs(z) >= 20 || x == 0;
                    w.getBlockAt(cx + x, 100, z).setType(edge ? themes[n][1] : themes[n][0], false);
                    for (int y = 97; y < 100; y++) w.getBlockAt(cx + x, y, z).setType(Material.STONE, false);
                    if (Math.abs(x) == 21 || Math.abs(z) == 21) {
                        w.getBlockAt(cx + x, 101, z).setType(themes[n][1], false);
                        for (int y = 102; y <= 115; y++) w.getBlockAt(cx + x, y, z).setType(Material.BARRIER, false);
                        if ((x + z) % 7 == 0) w.getBlockAt(cx + x, 102, z).setType(Material.SEA_LANTERN, false);
                    }
                }
            save("arena" + (n + 1), w, cx, 0, 14, false);
        }
        for (int n = 0; n < 3; n++) {
            int cx = n * 200, cz = 300;
            for (int x = -7; x <= 7; x++)
                for (int z = -7; z <= 7; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d <= 7) w.getBlockAt(cx + x, 100, cz + z).setType(d > 6 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE, false);
                }
            save("sumo" + (n + 1), w, cx, cz, 4, true);
        }
        pl.save(pl.arenas, "arenas.yml");
    }

    void save(String name, World w, int cx, int cz, int off, boolean sumo) {
        String p = "areny." + name;
        pl.arenas.set(p + ".wlaczona", true);
        pl.arenas.set(p + ".sumo", sumo);
        pl.arenas.set(p + ".pos1", new Location(w, cx - off + .5, 101, cz + .5, -90, 0));
        pl.arenas.set(p + ".pos2", new Location(w, cx + off + .5, 101, cz + .5, 90, 0));
        pl.arenas.set(p + ".rog1", new Location(w, cx - 20, 96, cz - 20));
        pl.arenas.set(p + ".rog2", new Location(w, cx + 20, 120, cz + 20));
    }
}
