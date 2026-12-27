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
    static final String WORLD = "duels_areny", END = "duels_end";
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
        if (pl.kits.getInt("wersja") < 2) {
            pl.kits.set("wersja", 2);
            kits();
        }
        World end = Bukkit.getWorld(END);
        end.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        end.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        if (pl.arenas.getInt("wersja") < 2) {
            pl.arenas.set("wersja", 2);
            new Maps(pl, w, end).build();
        }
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
        newKits();
        pl.save(pl.kits, "kits.yml");
    }

    void newKits() {
        ItemStack[] k = new ItemStack[41];
        armor(k, "DIAMOND", 3);
        k[38] = en(Material.ELYTRA, Enchantment.PROTECTION, 1);
        ItemStack mace = en(Material.MACE, Enchantment.DENSITY, 3);
        mace.addUnsafeEnchantment(Enchantment.WIND_BURST, 1);
        k[0] = mace;
        k[1] = en(Material.DIAMOND_SWORD, Enchantment.SHARPNESS, 3);
        k[2] = it(Material.WIND_CHARGE, 64);
        k[3] = it(Material.ENDER_PEARL, 16);
        k[4] = it(Material.GOLDEN_APPLE, 16);
        k[5] = it(Material.FIREWORK_ROCKET, 64);
        k[40] = it(Material.TOTEM_OF_UNDYING, 1);
        k[9] = it(Material.TOTEM_OF_UNDYING, 1);
        kit("AnarchiaEnd", Material.ELYTRA, k, "budowanie");
        pl.kits.set("kity.AnarchiaEnd.typ", "end");

        ItemStack[] c = k.clone();
        c[1] = it(Material.END_CRYSTAL, 64);
        c[2] = it(Material.OBSIDIAN, 64);
        c[6] = en(Material.NETHERITE_SWORD, Enchantment.SHARPNESS, 5);
        for (int i = 10; i < 16; i++) c[i] = it(Material.TOTEM_OF_UNDYING, 1);
        kit("EndCrystal", Material.END_CRYSTAL, c, "budowanie");
        pl.kits.set("kity.EndCrystal.typ", "end");

        k = new ItemStack[41];
        armor(k, "DIAMOND", 2);
        k[0] = mace;
        k[1] = en(Material.DIAMOND_AXE, Enchantment.SHARPNESS, 3);
        k[2] = it(Material.WIND_CHARGE, 64);
        k[3] = it(Material.GOLDEN_APPLE, 12);
        k[4] = it(Material.ENDER_PEARL, 8);
        k[40] = it(Material.SHIELD, 1);
        kit("Mace", Material.MACE, k);

        k = new ItemStack[41];
        armor(k, "DIAMOND", 2);
        k[0] = en(Material.DIAMOND_SWORD, Enchantment.KNOCKBACK, 2);
        k[1] = it(Material.COBWEB, 2);
        k[2] = it(Material.OBSIDIAN, 32);
        k[3] = en(Material.DIAMOND_PICKAXE, Enchantment.EFFICIENCY, 3);
        k[4] = it(Material.GOLDEN_APPLE, 8);
        k[5] = it(Material.WATER_BUCKET, 1);
        k[6] = it(Material.COBBLESTONE, 64);
        k[7] = it(Material.ENDER_PEARL, 2);
        kit("Nemosy", Material.BEDROCK, k, "budowanie");
        pl.kits.set("kity.Nemosy.typ", "nemos");

        look("Miecz", "Miecz", "#8e9eab:#eef2f3", "Czysty pojedynek na miecze.", "Liczy sie tylko aim i timing.");
        look("Topor", "Topor", "#f7971e:#ffd200", "Topor, tarcza i kusza.", "Rozbij tarcze i zakoncz walke.");
        look("UHC", "UHC", "#f9d423:#ff4e50", "Bez naturalnej regeneracji.", "Lawa, woda i zlote jablka.");
        look("NoDebuff", "NoDebuff", "#ff416c:#ff9a9e", "Klasyk PvP z miksturami.", "Lecz sie szybciej niz rywal.");
        look("Luk", "Luk", "#56ab2f:#a8e063", "Pojedynek strzelcow.", "Kazda strzala ma znaczenie.");
        look("Crystal", "Crystal PvP", "#da22ff:#9733ee", "Krysztaly, obsydian i totemy.", "Walka dla najlepszych.");
        look("Anarchia", "Anarchia", "#cb2d3e:#ef473a", "Pelny netherite bez litosci.", "Pajeczyny, perly i refy.");
        look("Boxing", "Boxing", "#2193b0:#6dd5ed", "Pierwszy do 100 trafien wygrywa.", "Zero obrazen, sama technika.");
        look("Sumo", "Sumo", "#11998e:#38ef7d", "Zrzuc rywala z platformy.", "Jeden blad i spadasz.");
        look("AnarchiaEnd", "Anarchia - End", "#8e2de2:#ff00cc", "Walka w Endzie!", "Mace, elytra i ladunki wiatru.");
        look("EndCrystal", "Anarchia - End Crystal", "#ff00cc:#333399", "Krysztaly pod niebem Endu.", "Elytra, mace i obsydian.");
        look("Mace", "Mace", "#bdc3c7:#5d6d7e", "Wybij sie i uderz z gory.", "Im wyzej, tym mocniej.");
        look("Nemosy", "Nemosy", "#434343:#bdbdbd", "Klatka z bedrocku.", "Knockback, pajeczyny i obsydian.");
    }

    void look(String id, String name, String gradient, String... desc) {
        String p = "kity." + id;
        if (!pl.kits.contains(p) || pl.kits.contains(p + ".gradient")) return;
        pl.kits.set(p + ".nazwa", name);
        pl.kits.set(p + ".gradient", gradient);
        pl.kits.set(p + ".opis", List.of(desc));
    }

    static ItemStack[] one(ItemStack i) {
        ItemStack[] k = new ItemStack[41];
        k[0] = i;
        return k;
    }
}
