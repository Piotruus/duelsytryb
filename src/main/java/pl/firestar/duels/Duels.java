package pl.firestar.duels;

import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.*;
import java.io.File;
import java.io.IOException;
import java.util.*;

public class Duels extends JavaPlugin {
    YamlConfiguration kits, arenas, data;
    Game game;
    Menus menus;
    static final NamespacedKey KEY = new NamespacedKey("firestarduels", "menu");

    @Override
    public void onEnable() {
        saveDefaultConfig();
        kits = load("kits.yml");
        boolean fresh = !new File(getServer().getWorldContainer(), Setup.WORLD).exists();
        for (String name : List.of(Setup.WORLD, Setup.END)) {
            World loaded = Bukkit.getWorld(name);
            if (loaded != null && !(loaded.getGenerator() instanceof Setup.Empty)) Bukkit.unloadWorld(loaded, true);
        }
        new WorldCreator(Setup.WORLD).generator(new Setup.Empty()).createWorld();
        new WorldCreator(Setup.END).environment(World.Environment.THE_END).generator(new Setup.Empty()).createWorld();
        arenas = load("arenas.yml");
        data = load("data.yml");
        game = new Game(this);
        menus = new Menus(this);
        new Setup(this).run(fresh);
        getServer().getPluginManager().registerEvents(new Events(this), this);
        getServer().getPluginManager().registerEvents(menus, this);
        Commands c = new Commands(this);
        for (String name : getDescription().getCommands().keySet()) {
            getCommand(name).setExecutor(c);
            getCommand(name).setTabCompleter(c);
        }
        getServer().getScheduler().runTaskTimer(this, () -> {
            game.tick();
            if (getConfig().getBoolean("scoreboard")) getServer().getOnlinePlayers().forEach(this::board);
        }, 20, 20);
        getServer().getScheduler().runTaskTimer(this, this::saveData, 1200, 1200);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) new Papi(this).register();
    }

    @Override
    public org.bukkit.generator.ChunkGenerator getDefaultWorldGenerator(String world, String id) {
        return new Setup.Empty();
    }

    @Override
    public void onDisable() {
        if (game != null) game.shutdown();
        if (data != null) saveData();
    }

    YamlConfiguration load(String name) {
        return YamlConfiguration.loadConfiguration(new File(getDataFolder(), name));
    }

    void save(YamlConfiguration y, String name) {
        try {
            y.save(new File(getDataFolder(), name));
        } catch (IOException e) {
            getLogger().severe("Nie moge zapisac " + name + ": " + e.getMessage());
        }
    }

    void saveData() { save(data, "data.yml"); }

    static String c(String s) { return ChatColor.translateAlternateColorCodes('&', s); }

    /** Gradient hex (&x...) z pogrubieniem. */
    static String grad(String text, String from, String to) {
        int a = Integer.parseInt(from.substring(1), 16), b = Integer.parseInt(to.substring(1), 16);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            double t = text.length() < 2 ? 0 : (double) i / (text.length() - 1);
            int rgb = 0;
            for (int s = 16; s >= 0; s -= 8)
                rgb |= (int) Math.round(((a >> s) & 255) * (1 - t) + ((b >> s) & 255) * t) << s;
            out.append("\u00a7x");
            for (char h : String.format("%06x", rgb).toCharArray()) out.append('\u00a7').append(h);
            out.append("\u00a7l").append(text.charAt(i));
        }
        return out.toString();
    }

    String display(String kit) {
        String[] g = kits.getString("kity." + kit + ".gradient", "#ff3b3b:#ffb13b").split(":");
        return grad(kits.getString("kity." + kit + ".nazwa", kit).toUpperCase(), g[0], g[1]);
    }

    String kitType(String kit) {
        return kits.getString("kity." + kit + ".typ", kits.getBoolean("kity." + kit + ".sumo") ? "sumo" : "zwykla");
    }

    String arenaType(String a) {
        return arenas.getString("areny." + a + ".typ", arenas.getBoolean("areny." + a + ".sumo") ? "sumo" : "zwykla");
    }

    String day() { return "dzis." + java.time.LocalDate.now(); }

    void daily(UUID u, String kit, boolean won) {
        var old = data.getConfigurationSection("dzis");
        if (old != null) for (String d : old.getKeys(false))
            if (!day().endsWith(d)) data.set("dzis." + d, null);
        String p = day() + "." + kit + "." + u;
        int now = won ? data.getInt(p + ".teraz") + 1 : 0;
        data.set(p + ".teraz", now);
        data.set(p + ".best", Math.max(now, data.getInt(p + ".best")));
    }

    List<Map.Entry<String, Integer>> todayTop(String kit) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>();
        var s = data.getConfigurationSection(day() + "." + kit);
        if (s == null) return list;
        for (String id : s.getKeys(false))
            if (s.getInt(id + ".best") > 0) list.add(Map.entry(data.getString("gracze." + id + ".nick", "?"), s.getInt(id + ".best")));
        list.sort((a, b) -> b.getValue() - a.getValue());
        return list.subList(0, Math.min(3, list.size()));
    }

    /** Top 10 po statystyce: wygrane albo best. */
    List<Map.Entry<String, Integer>> topStat(String key) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>();
        var s = data.getConfigurationSection("gracze");
        if (s == null) return list;
        for (String id : s.getKeys(false))
            if (s.getInt(id + "." + key) > 0) list.add(Map.entry(s.getString(id + ".nick", "?"), s.getInt(id + "." + key)));
        list.sort((a, b) -> b.getValue() - a.getValue());
        return list.subList(0, Math.min(10, list.size()));
    }

    void msg(org.bukkit.command.CommandSender to, String s) { to.sendMessage(c("&8[&cDuels&8] &7" + s)); }

    static ItemStack item(Material m, String name, String... lore) {
        ItemStack i = new ItemStack(m);
        ItemMeta meta = i.getItemMeta();
        meta.setDisplayName(c(name));
        meta.setLore(Arrays.stream(lore).map(Duels::c).toList());
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        meta.getPersistentDataContainer().set(KEY, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
        i.setItemMeta(meta);
        return i;
    }

    // ---------- lobby ----------
    Location lobby() { return getConfig().getLocation("lobby"); }

    boolean inLobbyWorld(Player p) {
        Location l = lobby();
        return l != null && p.getWorld().equals(l.getWorld());
    }

    void toLobby(Player p) {
        Location l = lobby();
        if (l == null) return;
        p.setGameMode(GameMode.ADVENTURE);
        p.teleport(l);
        reset(p);
        lobbyItems(p);
    }

    void reset(Player p) {
        p.closeInventory();
        p.getInventory().clear();
        p.setItemOnCursor(null);
        p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
        p.setHealth(p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
        p.setFoodLevel(20);
        p.setSaturation(10);
        p.setFireTicks(0);
        p.setFallDistance(0);
        p.setAbsorptionAmount(0);
        p.setLevel(0);
        p.setExp(0);
    }

    void lobbyItems(Player p) {
        p.getInventory().clear();
        if (game.queue.containsKey(p.getUniqueId())) {
            p.getInventory().setItem(4, item(Material.RED_DYE, "&cOpusc kolejke"));
            return;
        }
        p.getInventory().setItem(0, item(Material.IRON_SWORD, grad("KOLEJKA RANKINGOWA", "#ff2e2e", "#ffb02e")));
        p.getInventory().setItem(1, item(Material.STONE_SWORD, grad("KOLEJKA ZWYKLA", "#ffe259", "#ffa751")));
        p.getInventory().setItem(2, item(Material.NAME_TAG, grad("PARTY", "#da22ff", "#ff6fd8")));
        p.getInventory().setItem(4, item(Material.BOOK, grad("EDYTOR KITOW", "#00c6ff", "#7df9ff")));
        p.getInventory().setItem(7, item(Material.CLOCK, grad("HISTORIA WALK", "#f7971e", "#ffd200")));
        p.getInventory().setItem(8, item(Material.EMERALD, grad("TOPKI", "#11998e", "#38ef7d")));
    }

    // ---------- statystyki ----------
    String path(UUID u) { return "gracze." + u; }

    int elo(UUID u, String kit) { return data.getInt(path(u) + ".kity." + kit + ".elo", getConfig().getInt("elo-start")); }

    /** ELO ogolne = srednia z kitow, na ktorych gracz gral rankingowo. */
    int elo(UUID u) {
        ConfigurationSection s = data.getConfigurationSection(path(u) + ".kity");
        if (s == null || s.getKeys(false).isEmpty()) return getConfig().getInt("elo-start");
        return (int) Math.round(s.getKeys(false).stream().mapToInt(k -> elo(u, k)).average().orElse(0));
    }

    void setElo(UUID u, String kit, int v) { data.set(path(u) + ".kity." + kit + ".elo", Math.max(0, v)); }

    int stat(UUID u, String key) { return data.getInt(path(u) + "." + key); }

    void add(UUID u, String key, int v) { data.set(path(u) + "." + key, stat(u, key) + v); }

    String rank(int elo) {
        String best = "";
        int min = -1;
        ConfigurationSection s = getConfig().getConfigurationSection("rangi");
        if (s == null) return best;
        for (String k : s.getKeys(false)) {
            int v = Integer.parseInt(k);
            if (elo >= v && v > min) { min = v; best = s.getString(k); }
        }
        return c(best);
    }

    /** Top 10; kit == null oznacza ranking ogolny. */
    List<Map.Entry<String, Integer>> top(String kit) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>();
        ConfigurationSection s = data.getConfigurationSection("gracze");
        if (s == null) return list;
        for (String id : s.getKeys(false)) {
            UUID u = UUID.fromString(id);
            if (kit != null && !data.contains(path(u) + ".kity." + kit)) continue;
            list.add(Map.entry(data.getString(path(u) + ".nick", "?"), kit == null ? elo(u) : elo(u, kit)));
        }
        list.sort((a, b) -> b.getValue() - a.getValue());
        return list.subList(0, Math.min(10, list.size()));
    }

    void board(Player p) {
        if (!inLobbyWorld(p) && game.match(p) == null) return;
        Scoreboard b = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective o = b.registerNewObjective("fsd", Criteria.DUMMY, c(getConfig().getString("scoreboard-tytul")));
        o.setDisplaySlot(DisplaySlot.SIDEBAR);
        UUID u = p.getUniqueId();
        List<String> lines = new ArrayList<>(List.of("&1", "&7Nick: &f" + p.getName(),
                "&7Ranga: " + rank(elo(u)), "&7ELO: &e" + elo(u), "&2",
                "&7Wygrane: &a" + stat(u, "wygrane"), "&7Przegrane: &c" + stat(u, "przegrane"),
                "&7Winstreak: &6" + stat(u, "streak"), "&3"));
        Game.Match m = game.match(p);
        if (m != null) lines.add("&7Kit: &f" + m.kit + " &8| &f" + m.time() + "s");
        else if (game.queue.containsKey(u)) lines.add("&7W kolejce: &f" + game.queue.get(u).kit());
        else lines.add("&7Walk trwa: &f" + game.matches.size());
        for (int i = 0; i < lines.size(); i++) o.getScore(c(lines.get(i))).setScore(lines.size() - i);
        p.setScoreboard(b);
    }

    // ---------- kity i areny ----------
    Set<String> kitNames() {
        ConfigurationSection s = kits.getConfigurationSection("kity");
        return s == null ? Set.of() : s.getKeys(false);
    }

    Set<String> arenaNames() {
        ConfigurationSection s = arenas.getConfigurationSection("areny");
        return s == null ? Set.of() : s.getKeys(false);
    }

    boolean kitEnabled(String k) { return kits.contains("kity." + k) && kits.getBoolean("kity." + k + ".wlaczony", true); }

    ItemStack[] contents(YamlConfiguration y, String path) {
        List<?> l = y.getList(path);
        ItemStack[] out = new ItemStack[41];
        if (l != null) for (int i = 0; i < Math.min(41, l.size()); i++) out[i] = (ItemStack) l.get(i);
        return out;
    }

    ItemStack[] layout(UUID u, String kit) {
        String p = path(u) + ".uklady." + kit;
        return data.contains(p) ? contents(data, p) : contents(kits, "kity." + kit + ".itemy");
    }
}
