package pl.firestar.duels;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import java.util.*;

class Commands implements TabExecutor {
    final Duels pl;
    Commands(Duels pl) { this.pl = pl; }

    static final List<String> HELP = List.of(
            "&c/da setlobby &7- lobby w miejscu, gdzie stoisz",
            "&c/da reload &7- przeladuj config, kity, areny",
            "&c/da kit create|delete|save|load <nazwa>",
            "&c/da kit icon <nazwa> &7(item w rece)",
            "&c/da kit toggle|build|break <nazwa>",
            "&c/da kit opis <nazwa> <linia|linia> &8| &c/da kit gradient <nazwa> #hex #hex",
            "&c/da kit list",
            "&c/da arena create|delete|toggle|tp <nazwa>",
            "&c/da arena pos1|pos2|rog1|rog2 <nazwa>",
            "&c/da arena kit <nazwa> <kit> &7(dodaj/usun; pusto = wszystkie)",
            "&c/da arena list",
            "&c/da elo set|add|remove <nick> <kit> <ile>",
            "&c/da resetstats <nick> &8| &c/da season confirm",
            "&c/da ban <nick> <minuty> &8| &c/da unban <nick>",
            "&c/da stop <nick> &8| &c/da stopall &8| &c/da matches",
            "&c/da lock &7- zablokuj/odblokuj kolejki");

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (cmd.getName().equals("duelsadmin")) { admin(s, a); return true; }
        if (!(s instanceof Player p)) return true;
        Game g = pl.game;
        UUID u = p.getUniqueId();
        switch (cmd.getName()) {
            case "kolejka" -> { if (!g.busy(p)) pl.menus.kits(p, "ranked"); }
            case "top" -> pl.menus.ranking(p);
            case "topki" -> pl.menus.topki(p);
            case "historia" -> pl.menus.history(p);
            case "kiteditor" -> pl.menus.kits(p, "edit");
            case "leave" -> {
                if (g.editing.remove(u) != null) pl.lobbyItems(p);
                else if (g.match(p) != null) g.eliminate(p);
                else g.leaveQueue(p);
            }
            case "savekit" -> saveKit(p);
            case "resetkit" -> {
                String kit = g.editing.get(u);
                if (kit == null) { pl.msg(p, "Nie jestes w edytorze."); break; }
                pl.data.set(pl.path(u) + ".uklady." + kit, null);
                p.getInventory().setContents(pl.layout(u, kit));
            }
            case "spec" -> {
                Player t = a.length == 1 ? Bukkit.getPlayer(a[0]) : null;
                if (t == null) pl.msg(p, "/spec <nick>"); else g.spectate(p, t);
            }
            case "stats" -> {
                OfflinePlayer t = a.length == 0 ? p : Bukkit.getOfflinePlayerIfCached(a[0]);
                if (t == null) { pl.msg(p, "Nie znam takiego gracza."); break; }
                UUID id = t.getUniqueId();
                pl.msg(p, "&f" + t.getName() + " &8| " + pl.rank(pl.elo(id)) + " &e" + pl.elo(id) + " ELO");
                pl.msg(p, "W: &a" + pl.stat(id, "wygrane") + " &7P: &c" + pl.stat(id, "przegrane") + " &7Seria: &6" + pl.stat(id, "streak") + " &7Rekord: &6" + pl.stat(id, "best"));
                pl.kitNames().forEach(k -> pl.msg(p, "- " + k + ": &e" + pl.elo(id, k)));
            }
            case "duel" -> {
                if (a.length == 2 && (a[0].equalsIgnoreCase("accept") || a[0].equalsIgnoreCase("deny"))) {
                    Player from = Bukkit.getPlayer(a[1]);
                    if (from != null) g.answer(p, from, a[0].equalsIgnoreCase("accept"));
                    else pl.msg(p, "Gracz jest offline.");
                    break;
                }
                Player to = a.length >= 1 ? Bukkit.getPlayer(a[0]) : null;
                if (to == null) pl.msg(p, "/duel <nick> [kit]");
                else if (a.length >= 2) g.challenge(p, to, a[1]);
                else pl.menus.kits(p, "duel:" + to.getUniqueId());
            }
            case "party" -> party(p, a);
            default -> {}
        }
        return true;
    }

    void saveKit(Player p) {
        String kit = pl.game.editing.get(p.getUniqueId());
        if (kit == null) { pl.msg(p, "Nie jestes w edytorze."); return; }
        p.closeInventory();
        ItemStack[] now = p.getInventory().getContents();
        ItemStack[] base = pl.contents(pl.kits, "kity." + kit + ".itemy");
        // ochrona przed duplikowaniem: te same itemy w tej samej ilosci
        if (!same(now, base) || !same(base, now) || p.getItemOnCursor().getType() != Material.AIR) {
            pl.msg(p, "&cItemy nie zgadzaja sie z kitem. Uzyj /resetkit.");
            return;
        }
        pl.data.set(pl.path(p.getUniqueId()) + ".uklady." + kit, Arrays.asList(now));
        pl.saveData();
        pl.game.editing.remove(p.getUniqueId());
        pl.lobbyItems(p);
        pl.msg(p, "&aZapisano uklad kitu " + kit);
    }

    static int count(ItemStack[] items, ItemStack like) {
        int n = 0;
        for (ItemStack i : items) if (i != null && i.isSimilar(like)) n += i.getAmount();
        return n;
    }

    static boolean same(ItemStack[] a, ItemStack[] b) {
        for (ItemStack i : a) if (i != null && i.getType() != Material.AIR && count(a, i) != count(b, i)) return false;
        return true;
    }

    void party(Player p, String[] a) {
        Game g = pl.game;
        UUID u = p.getUniqueId();
        Game.Party party = g.parties.get(u);
        String sub = a.length == 0 ? "" : a[0].toLowerCase();
        Player t = a.length > 1 ? Bukkit.getPlayer(a[1]) : null;
        boolean leader = party != null && party.leader.equals(u);
        switch (sub) {
            case "create" -> {
                if (party != null || g.busy(p)) { pl.msg(p, "Nie mozesz teraz zalozyc party."); return; }
                g.leaveQueue(p);
                party = new Game.Party();
                party.leader = u;
                party.members.add(u);
                g.parties.put(u, party);
                pl.msg(p, "Stworzyles party. Zapros: &a/party invite <nick>");
            }
            case "invite" -> {
                if (!leader || t == null || g.parties.containsKey(t.getUniqueId())) { pl.msg(p, "Nie mozesz zaprosic tego gracza."); return; }
                party.invites.put(t.getUniqueId(), System.currentTimeMillis() + 60000);
                pl.msg(p, "Zaproszono &f" + t.getName());
                pl.msg(t, "&f" + p.getName() + " &7zaprasza Cie do party: &a/party accept " + p.getName());
            }
            case "accept" -> {
                Game.Party other = t == null ? null : g.parties.get(t.getUniqueId());
                if (party != null || g.busy(p) || other == null || other.invites.getOrDefault(u, 0L) < System.currentTimeMillis()) {
                    pl.msg(p, "Brak aktywnego zaproszenia.");
                    return;
                }
                g.leaveQueue(p);
                other.invites.remove(u);
                other.members.add(u);
                g.parties.put(u, other);
                for (UUID m : other.members) if (Bukkit.getPlayer(m) != null) pl.msg(Bukkit.getPlayer(m), "&f" + p.getName() + " &7dolaczyl do party.");
            }
            case "leave" -> { g.partyLeave(u); pl.msg(p, "Opusciles party."); }
            case "kick" -> {
                if (leader && t != null && !t.equals(p) && g.parties.get(t.getUniqueId()) == party) {
                    g.partyLeave(t.getUniqueId());
                    pl.msg(t, "Wyrzucono Cie z party.");
                }
            }
            case "disband" -> {
                if (!leader) return;
                for (UUID m : party.members) {
                    g.parties.remove(m);
                    if (Bukkit.getPlayer(m) != null) pl.msg(Bukkit.getPlayer(m), "Party rozwiazane.");
                }
            }
            case "list" -> {
                if (party != null) pl.msg(p, "Party: &f" + String.join(", ", party.members.stream().map(g::name).toList()));
            }
            case "fight" -> { if (party != null) pl.menus.kits(p, "party"); }
            default -> pl.msg(p, "/party create|invite|accept|leave|kick|disband|list|fight");
        }
    }

    UUID player(CommandSender s, String nick) {
        OfflinePlayer o = Bukkit.getOfflinePlayerIfCached(nick);
        if (o == null) { pl.msg(s, "Nie znam gracza " + nick); return null; }
        pl.data.set(pl.path(o.getUniqueId()) + ".nick", o.getName());
        return o.getUniqueId();
    }

    void admin(CommandSender s, String[] a) {
        if (!s.hasPermission("firestarduels.admin")) return;
        try {
            String sub = a.length == 0 ? "help" : a[0].toLowerCase();
            switch (sub) {
                case "setlobby" -> {
                    pl.getConfig().set("lobby", ((Player) s).getLocation());
                    pl.saveConfig();
                    pl.msg(s, "&aUstawiono lobby.");
                }
                case "reload" -> {
                    pl.reloadConfig();
                    pl.kits = pl.load("kits.yml");
                    pl.arenas = pl.load("arenas.yml");
                    pl.msg(s, "&aPrzeladowano.");
                }
                case "kit" -> kit(s, a);
                case "arena" -> arena(s, a);
                case "elo" -> {
                    UUID id = player(s, a[2]);
                    if (id == null) return;
                    if (!pl.kitNames().contains(a[3])) { pl.msg(s, "Nie ma takiego kitu."); return; }
                    int n = Integer.parseInt(a[4]);
                    int now = pl.elo(id, a[3]);
                    int v = switch (a[1]) { case "set" -> n; case "add" -> now + n; case "remove" -> now - n; default -> now; };
                    pl.setElo(id, a[3], v);
                    pl.saveData();
                    pl.msg(s, a[2] + " (" + a[3] + "): &e" + pl.elo(id, a[3]) + " ELO");
                }
                case "resetstats" -> {
                    UUID id = player(s, a[1]);
                    if (id == null) return;
                    pl.data.set(pl.path(id), null);
                    pl.saveData();
                    pl.msg(s, "Zresetowano " + a[1]);
                }
                case "season" -> {
                    if (a.length < 2 || !a[1].equals("confirm")) { pl.msg(s, "To zresetuje ELO i staty wszystkich. Wpisz /da season confirm"); return; }
                    pl.saveData();
                    pl.save(pl.data, "data-sezon-" + System.currentTimeMillis() + ".yml");
                    pl.data.set("gracze", null);
                    pl.saveData();
                    pl.msg(s, "&aNowy sezon. Kopia starych danych zapisana w folderze pluginu.");
                }
                case "ban", "unban" -> {
                    UUID id = player(s, a[1]);
                    if (id == null) return;
                    long until = sub.equals("ban") ? System.currentTimeMillis() + Long.parseLong(a[2]) * 60000 : 0;
                    pl.data.set(pl.path(id) + ".ban", until);
                    pl.saveData();
                    Player t = Bukkit.getPlayer(id);
                    if (t != null && until > 0) pl.game.leaveQueue(t);
                    pl.msg(s, "&aGotowe.");
                }
                case "stop" -> {
                    Player t = Bukkit.getPlayer(a[1]);
                    Game.Match m = t == null ? null : pl.game.match(t);
                    if (m == null) pl.msg(s, "Ten gracz nie walczy.");
                    else { pl.game.end(m, -1); pl.msg(s, "Przerwano walke."); }
                }
                case "stopall" -> new ArrayList<>(pl.game.matches).forEach(m -> pl.game.end(m, -1));
                case "matches" -> {
                    pl.msg(s, "Walki: &f" + pl.game.matches.size());
                    for (Game.Match m : pl.game.matches)
                        pl.msg(s, m.arena + " | " + m.kit + " | " + m.teams.stream().map(t -> t.stream().map(pl.game::name).toList()).toList() + " | " + m.seconds + "s");
                }
                case "lock" -> {
                    pl.game.locked = !pl.game.locked;
                    if (pl.game.locked) new ArrayList<>(pl.game.queue.keySet()).forEach(id -> pl.game.leaveQueue(Bukkit.getPlayer(id)));
                    pl.msg(s, pl.game.locked ? "&cKolejki zablokowane." : "&aKolejki odblokowane.");
                }
                case "test" -> {
                    Player p = (Player) s;
                    ItemStack hand = p.getInventory().getItemInMainHand();
                    pl.msg(s, "Wersja: &a" + pl.getDescription().getVersion());
                    pl.msg(s, "Lobby: &f" + (pl.lobby() == null ? "&cNIE USTAWIONE" : pl.lobby().getWorld().getName()) + " &7| Twoj swiat: &f" + p.getWorld().getName());
                    pl.msg(s, "Tryb: &f" + p.getGameMode() + " &7| W walce: &f" + (pl.game.match(p) != null));
                    pl.msg(s, "Item w rece: &f" + hand.getType() + " &7| z menu: &f" + (hand.hasItemMeta() && hand.getItemMeta().getPersistentDataContainer().has(Duels.KEY)));
                    pl.msg(s, "Kity: &f" + pl.kitNames().size() + " &7| Areny: &f" + pl.arenaNames().size());
                    pl.lobbyItems(p);
                    pl.msg(s, "&aDano nowe itemy lobby.");
                }
                default -> HELP.forEach(h -> s.sendMessage(Duels.c(h)));
            }
        } catch (ArrayIndexOutOfBoundsException | NumberFormatException | ClassCastException e) {
            pl.msg(s, "Zle uzycie. Wpisz /da help");
        }
    }

    void kit(CommandSender s, String[] a) {
        if (a[1].equals("list")) { pl.msg(s, "Kity: &f" + String.join(", ", pl.kitNames())); return; }
        String n = a[2];
        String path = "kity." + n;
        if (!a[1].equals("create") && !pl.kits.contains(path)) { pl.msg(s, "Nie ma takiego kitu."); return; }
        if (!n.matches("[A-Za-z0-9_-]+")) { pl.msg(s, "Nazwa: litery, cyfry, _ i -"); return; }
        switch (a[1]) {
            case "opis" -> pl.kits.set(path + ".opis", List.of(String.join(" ", Arrays.copyOfRange(a, 3, a.length)).split("\\|")));
            case "gradient" -> {
                if (!a[3].matches("#[0-9a-fA-F]{6}") || !a[4].matches("#[0-9a-fA-F]{6}")) { pl.msg(s, "Podaj dwa kolory, np. #ff0000 #ffaa00"); return; }
                pl.kits.set(path + ".gradient", a[3] + ":" + a[4]);
            }
            case "create", "save" -> {
                Player p = (Player) s;
                if (pl.game.busy(p)) { pl.msg(s, "Wyjdz z walki/edytora."); return; }
                pl.kits.set(path + ".itemy", Arrays.asList(p.getInventory().getContents()));
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (a[1].equals("create") && hand.getType() != Material.AIR) pl.kits.set(path + ".ikona", hand.getType().name());
                // stare uklady graczy nie pasuja do nowych itemow
                if (pl.data.contains("gracze"))
                    for (String id : pl.data.getConfigurationSection("gracze").getKeys(false)) pl.data.set("gracze." + id + ".uklady." + n, null);
            }
            case "load" -> ((Player) s).getInventory().setContents(pl.contents(pl.kits, path + ".itemy"));
            case "icon" -> pl.kits.set(path + ".ikona", ((Player) s).getInventory().getItemInMainHand().getType().name());
            case "delete" -> pl.kits.set(path, null);
            case "toggle" -> pl.kits.set(path + ".wlaczony", !pl.kits.getBoolean(path + ".wlaczony", true));
            case "build" -> pl.kits.set(path + ".budowanie", !pl.kits.getBoolean(path + ".budowanie"));
            case "break" -> pl.kits.set(path + ".niszczenie-areny", !pl.kits.getBoolean(path + ".niszczenie-areny"));
            default -> { pl.msg(s, "Nieznana opcja."); return; }
        }
        pl.save(pl.kits, "kits.yml");
        pl.msg(s, "&aKit " + n + ": " + a[1] + (List.of("toggle", "build", "break").contains(a[1])
                ? " -> " + pl.kits.getBoolean(path + (a[1].equals("toggle") ? ".wlaczony" : a[1].equals("build") ? ".budowanie" : ".niszczenie-areny")) : " OK"));
    }

    void arena(CommandSender s, String[] a) {
        if (a[1].equals("list")) {
            pl.arenaNames().forEach(n -> pl.msg(s, n + (pl.game.arenaReady(n) ? " &agotowa" : " &cbrak pozycji")
                    + (pl.arenas.getBoolean("areny." + n + ".wlaczona", true) ? "" : " &c(wylaczona)")));
            return;
        }
        String n = a[2];
        String path = "areny." + n;
        if (!a[1].equals("create") && !pl.arenas.contains(path)) { pl.msg(s, "Nie ma takiej areny."); return; }
        if (!n.matches("[A-Za-z0-9_-]+")) { pl.msg(s, "Nazwa: litery, cyfry, _ i -"); return; }
        if (pl.game.matches.stream().anyMatch(m -> m.arena.equals(n))) { pl.msg(s, "Na arenie trwa walka."); return; }
        switch (a[1]) {
            case "create" -> pl.arenas.set(path + ".wlaczona", true);
            case "delete" -> pl.arenas.set(path, null);
            case "toggle" -> pl.arenas.set(path + ".wlaczona", !pl.arenas.getBoolean(path + ".wlaczona", true));
            case "pos1", "pos2", "rog1", "rog2" -> pl.arenas.set(path + "." + a[1], ((Player) s).getLocation());
            case "tp" -> { Location l = pl.game.arenaLoc(n, "pos1"); if (l != null) ((Player) s).teleport(l); }
            case "kit" -> {
                List<String> l = new ArrayList<>(pl.arenas.getStringList(path + ".kity"));
                if (!l.remove(a[3])) l.add(a[3]);
                pl.arenas.set(path + ".kity", l);
            }
            default -> { pl.msg(s, "Nieznana opcja."); return; }
        }
        pl.save(pl.arenas, "arenas.yml");
        pl.msg(s, "&aArena " + n + ": " + a[1] + " OK");
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> o = new ArrayList<>();
        if (cmd.getName().equals("duelsadmin")) {
            if (a.length == 1) o.addAll(List.of("help", "setlobby", "reload", "kit", "arena", "elo", "resetstats", "season", "ban", "unban", "stop", "stopall", "matches", "lock"));
            else if (a.length == 2 && a[0].equals("kit")) o.addAll(List.of("create", "delete", "save", "load", "icon", "opis", "gradient", "toggle", "build", "break", "list"));
            else if (a.length == 2 && a[0].equals("arena")) o.addAll(List.of("create", "delete", "toggle", "tp", "pos1", "pos2", "rog1", "rog2", "kit", "list"));
            else if (a.length == 3 && a[0].equals("kit")) o.addAll(pl.kitNames());
            else if (a.length == 3 && a[0].equals("arena")) o.addAll(pl.arenaNames());
            else if (a.length == 4) o.addAll(pl.kitNames());
            else return null;
        } else if (cmd.getName().equals("party") && a.length == 1) {
            o.addAll(List.of("create", "invite", "accept", "leave", "kick", "disband", "list", "fight"));
        } else if (cmd.getName().equals("duel") && a.length == 2) {
            o.addAll(pl.kitNames());
        } else return null;
        o.removeIf(x -> !x.toLowerCase().startsWith(a[a.length - 1].toLowerCase()));
        return o;
    }
}
