package pl.firestar.duels;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import java.util.*;

class Menus implements Listener {
    static class Menu implements InventoryHolder {
        final Inventory inv;
        final String mode;
        final Map<Integer, String> slots = new HashMap<>();
        Menu(String mode, int size, String title) {
            this.mode = mode;
            inv = Bukkit.createInventory(this, size, Duels.c(title));
        }
        public Inventory getInventory() { return inv; }
    }

    final Duels pl;
    Menus(Duels pl) { this.pl = pl; }

    void kits(Player p, String mode) {
        String title = switch (mode) {
            case "ranked" -> "&8Kolejka rankingowa";
            case "unranked" -> "&8Kolejka zwykla";
            case "party" -> "&8Walka party";
            case "edit" -> "&8Edytor kitow";
            default -> "&8Wybierz kit";
        };
        Menu m = new Menu(mode, 54, title);
        int i = 10;
        for (String kit : pl.kitNames()) {
            if (!pl.kitEnabled(kit) || i > 43) continue;
            Material icon = Material.matchMaterial(pl.kits.getString("kity." + kit + ".ikona", "IRON_SWORD"));
            long waiting = pl.game.queue.values().stream().filter(t -> t.kit().equals(kit)).count();
            List<String> lore = new ArrayList<>();
            lore.add("");
            pl.kits.getStringList("kity." + kit + ".opis").forEach(line -> lore.add("&7" + line));
            lore.add("");
            lore.add("&8| &f\u0262\u0280\u1d00\u1d04\u1d22\u1d07 \u1d21 \u1d0b\u1d0f\u029f\u1d07\u1d0a\u1d04\u1d07: &a" + waiting);
            lore.add("");
            lore.add("&8| &f\u1d1b\u1d0f\u1d183 &6\u1d21\u026a\u0274s\u1d1b\u0280\u1d07\u1d00\u1d0b &f\u1d05\u1d22\u026as\u026a\u1d00\u1d0a:");
            int pos = 1;
            for (var t : pl.todayTop(kit)) lore.add("   &6" + pos++ + ". &f" + t.getKey() + ": &e" + t.getValue());
            if (pos == 1) lore.add("   &8Brak - badz pierwszy!");
            lore.add("");
            lore.add("&8| &7Twoje ELO: &e" + pl.elo(p.getUniqueId(), kit));
            lore.add("&a\u25b6 Kliknij, aby wybrac");
            m.inv.setItem(i, Duels.item(icon == null ? Material.IRON_SWORD : icon, pl.display(kit), lore.toArray(String[]::new)));
            m.slots.put(i, kit);
            i += i % 9 == 7 ? 3 : 1;
        }
        List<String> enabled = pl.kitNames().stream().filter(pl::kitEnabled).toList();
        if ((mode.equals("ranked") || mode.equals("unranked")) && !enabled.isEmpty()) {
            m.inv.setItem(48, Duels.item(Material.ENDER_CHEST, "&d&lLosowy zestaw", "&7Kliknij, aby wylosowac"));
            m.slots.put(48, enabled.get(new Random().nextInt(enabled.size())));
        }
        m.inv.setItem(49, Duels.item(Material.BARRIER, "&cZamknij"));
        p.openInventory(m.inv);
    }

    void ranking(Player p) {
        Menu m = new Menu("top", 54, "&8Ranking ELO");
        List<String> names = new ArrayList<>();
        names.add(null);
        names.addAll(pl.kitNames());
        for (int i = 0; i < Math.min(45, names.size()); i++) {
            String kit = names.get(i);
            List<String> lore = new ArrayList<>();
            int pos = 1;
            for (var t : pl.top(kit)) lore.add("&e" + pos++ + ". &f" + t.getKey() + " &7- &a" + t.getValue());
            if (lore.isEmpty()) lore.add("&7Brak danych");
            m.inv.setItem(i, Duels.item(kit == null ? Material.NETHER_STAR : Material.EMERALD,
                    kit == null ? "&6&lTOP 10 OGOLNY" : "&a&lTOP 10: " + kit, lore.toArray(String[]::new)));
        }
        p.openInventory(m.inv);
    }

    void topki(Player p) {
        Menu m = new Menu("top", 54, "&8Topki serwera");
        m.inv.setItem(11, board(Material.NETHER_STAR, Duels.grad("TOP ELO", "#f7971e", "#ffd200"), pl.top(null), " ELO"));
        m.inv.setItem(13, board(Material.DIAMOND_SWORD, Duels.grad("TOP WYGRANE", "#00c6ff", "#7df9ff"), pl.topStat("wygrane"), " wygr."));
        m.inv.setItem(15, board(Material.BLAZE_POWDER, Duels.grad("TOP WINSTREAK", "#ff2e2e", "#ffb02e"), pl.topStat("best"), " serii"));
        int i = 28;
        for (String kit : pl.kitNames()) {
            if (i > 52) break;
            Material icon = Material.matchMaterial(pl.kits.getString("kity." + kit + ".ikona", "PAPER"));
            m.inv.setItem(i, board(icon == null ? Material.PAPER : icon, pl.display(kit), pl.top(kit), " ELO"));
            i += i % 9 == 7 ? 3 : 1;
        }
        p.openInventory(m.inv);
    }

    org.bukkit.inventory.ItemStack board(Material icon, String title, List<Map.Entry<String, Integer>> list, String unit) {
        List<String> lore = new ArrayList<>();
        lore.add("");
        int pos = 1;
        for (var t : list) lore.add("&e" + pos++ + ". &f" + t.getKey() + " &8- &a" + t.getValue() + unit);
        if (list.isEmpty()) lore.add("&7Brak danych");
        return Duels.item(icon, title, lore.toArray(String[]::new));
    }

    void history(Player p) {
        Menu m = new Menu("history", 54, "&8Historia walk");
        List<String> h = pl.data.getStringList(pl.path(p.getUniqueId()) + ".historia");
        for (int i = 0; i < Math.min(54, h.size()); i++) {
            String[] x = h.get(i).split(";");
            boolean won = x[0].equals("W");
            m.inv.setItem(i, Duels.item(won ? Material.LIME_DYE : Material.RED_DYE, won ? "&aWygrana" : "&cPrzegrana",
                    "&7Przeciwnik: &f" + x[1], "&7Kit: &f" + x[2], "&7ELO: &f" + x[3], "&7Data: &f" + x[4]));
        }
        p.openInventory(m.inv);
    }

    @EventHandler
    public void drag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    @EventHandler
    public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menu m)) return;
        e.setCancelled(true);
        Player p = (Player) e.getWhoClicked();
        if (e.getClickedInventory() != m.inv) return;
        if (e.getSlot() == 49 && m.inv.getItem(49) != null && m.inv.getItem(49).getType() == Material.BARRIER) {
            p.closeInventory();
            return;
        }
        String kit = m.slots.get(e.getSlot());
        if (kit == null) return;
        p.closeInventory();
        switch (m.mode) {
            case "ranked" -> pl.game.join(p, kit, true);
            case "unranked" -> pl.game.join(p, kit, false);
            case "party" -> pl.game.partyFight(p, kit);
            case "edit" -> edit(p, kit);
            default -> {
                if (m.mode.startsWith("duel:")) {
                    Player to = Bukkit.getPlayer(UUID.fromString(m.mode.substring(5)));
                    if (to != null) pl.game.challenge(p, to, kit);
                }
            }
        }
    }

    void edit(Player p, String kit) {
        if (pl.game.busy(p) || pl.game.queue.containsKey(p.getUniqueId()) || !pl.inLobbyWorld(p)) return;
        pl.game.editing.put(p.getUniqueId(), kit);
        p.getInventory().setContents(pl.layout(p.getUniqueId(), kit));
        pl.msg(p, "Poukladaj itemy w ekwipunku (klawisz E), potem &a/savekit&7. Przywrocenie: &e/resetkit");
    }
}
