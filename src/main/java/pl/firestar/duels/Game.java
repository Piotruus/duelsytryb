package pl.firestar.duels;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import java.text.SimpleDateFormat;
import java.util.*;

class Game {
    record Ticket(String kit, boolean ranked, long since) {}
    record Request(UUID from, String kit, long until) {}

    static class Party {
        UUID leader;
        final Set<UUID> members = new LinkedHashSet<>();
        final Map<UUID, Long> invites = new HashMap<>();
    }

    class Match {
        String kit, arena;
        boolean ranked, fighting, over;
        int countdown, seconds;
        BoundingBox box;
        final List<List<UUID>> teams = new ArrayList<>();
        final Set<UUID> alive = new HashSet<>();
        final Set<UUID> spectators = new HashSet<>();
        final Map<Location, BlockData> changed = new LinkedHashMap<>();
        final Set<Location> placed = new HashSet<>();
        final Map<UUID, Integer> hits = new HashMap<>();

        int time() { return seconds; }

        int team(UUID u) { return teams.get(0).contains(u) ? 0 : teams.get(1).contains(u) ? 1 : -1; }

        List<Player> everyone() {
            List<Player> out = new ArrayList<>();
            teams.forEach(t -> t.forEach(u -> add(out, u)));
            spectators.forEach(u -> add(out, u));
            return out;
        }

        private void add(List<Player> l, UUID u) {
            Player p = Bukkit.getPlayer(u);
            if (p != null && match(p) == this) l.add(p);
        }

        boolean inside(Location l) {
            World w = arenaLoc(arena, "pos1").getWorld();
            return l.getWorld().equals(w) && box.contains(l.getBlockX() + .5, l.getBlockY() + .5, l.getBlockZ() + .5);
        }

        void remember(Block b) { changed.putIfAbsent(b.getLocation(), b.getBlockData()); }
    }

    final Duels pl;
    final Map<UUID, Ticket> queue = new LinkedHashMap<>();
    final Set<Match> matches = new HashSet<>();
    final Map<UUID, Match> players = new HashMap<>();
    final Map<UUID, List<Request>> requests = new HashMap<>();
    final Map<UUID, Party> parties = new HashMap<>();
    final Map<UUID, String> editing = new HashMap<>();
    boolean locked;

    Game(Duels pl) { this.pl = pl; }

    Match match(Player p) { return players.get(p.getUniqueId()); }

    Location arenaLoc(String a, String key) { return pl.arenas.getLocation("areny." + a + "." + key); }

    boolean arenaReady(String a) {
        for (String k : List.of("pos1", "pos2", "rog1", "rog2")) {
            Location l = arenaLoc(a, k);
            if (l == null || l.getWorld() == null) return false;
        }
        return true;
    }

    String freeArena(String kit) {
        List<String> ok = new ArrayList<>();
        for (String a : pl.arenaNames()) {
            if (pl.arenas.getBoolean("areny." + a + ".sumo") != pl.kits.getBoolean("kity." + kit + ".sumo")) continue;
            List<String> allowed = pl.arenas.getStringList("areny." + a + ".kity");
            if (arenaReady(a) && pl.arenas.getBoolean("areny." + a + ".wlaczona", true)
                    && (allowed.isEmpty() || allowed.contains(kit))
                    && matches.stream().noneMatch(m -> m.arena.equals(a))) ok.add(a);
        }
        return ok.isEmpty() ? null : ok.get(new Random().nextInt(ok.size()));
    }

    boolean busy(Player p) { return match(p) != null || editing.containsKey(p.getUniqueId()); }

    void join(Player p, String kit, boolean ranked) {
        if (locked) { pl.msg(p, "Kolejki sa chwilowo zablokowane."); return; }
        if (busy(p) || parties.containsKey(p.getUniqueId())) { pl.msg(p, "Najpierw opusc walke, edytor lub party."); return; }
        if (!pl.inLobbyWorld(p) || !pl.kitEnabled(kit)) return;
        long ban = pl.data.getLong(pl.path(p.getUniqueId()) + ".ban");
        if (ban > System.currentTimeMillis()) {
            pl.msg(p, "Masz blokade kolejki jeszcze przez &c" + ((ban - System.currentTimeMillis()) / 60000 + 1) + " min.");
            return;
        }
        queue.put(p.getUniqueId(), new Ticket(kit, ranked, System.currentTimeMillis()));
        pl.lobbyItems(p);
        pl.msg(p, "Dolaczyles do kolejki &f" + kit + (ranked ? " &a(rankingowa)" : " &e(zwykla)"));
    }

    void leaveQueue(Player p) {
        if (queue.remove(p.getUniqueId()) != null) {
            pl.lobbyItems(p);
            pl.msg(p, "Opusciles kolejke.");
        }
    }

    void tick() {
        List<UUID> ids = new ArrayList<>(queue.keySet());
        for (int i = 0; i < ids.size(); i++) {
            Ticket a = queue.get(ids.get(i));
            if (a == null) continue;
            for (int j = i + 1; j < ids.size(); j++) {
                Ticket b = queue.get(ids.get(j));
                if (b == null || !a.kit().equals(b.kit()) || a.ranked() != b.ranked()) continue;
                long wait = (System.currentTimeMillis() - a.since()) / 1000;
                long range = pl.getConfig().getInt("zakres-elo") + wait * pl.getConfig().getInt("zakres-elo-na-sekunde");
                if (a.ranked() && Math.abs(pl.elo(ids.get(i), a.kit()) - pl.elo(ids.get(j), a.kit())) > range) continue;
                if (start(a.kit(), a.ranked(), List.of(ids.get(i)), List.of(ids.get(j)))) break;
            }
        }
        for (Match m : new ArrayList<>(matches)) {
            if (m.over) continue;
            if (!m.fighting) {
                if (m.countdown > 0) {
                    title(m, "&c" + m.countdown, "&7Przygotuj sie", Sound.BLOCK_NOTE_BLOCK_HAT);
                    m.countdown--;
                } else {
                    m.fighting = true;
                    title(m, "&aWALKA!", "", Sound.ENTITY_PLAYER_LEVELUP);
                }
            } else if (++m.seconds >= pl.getConfig().getInt("czas-walki-sekundy")) {
                end(m, -1);
            }
        }
    }

    void title(Match m, String a, String b, Sound s) {
        for (Player p : m.everyone()) {
            p.sendTitle(Duels.c(a), Duels.c(b), 0, 25, 5);
            p.playSound(p, s, 1, 1);
        }
    }

    boolean start(String kit, boolean ranked, List<UUID> a, List<UUID> b) {
        String arena = freeArena(kit);
        if (arena == null) return false;
        List<UUID> all = new ArrayList<>(a);
        all.addAll(b);
        for (UUID u : all) {
            Player p = Bukkit.getPlayer(u);
            if (p == null || busy(p)) return false;
        }
        Match m = new Match();
        m.kit = kit;
        m.arena = arena;
        m.ranked = ranked && a.size() == 1 && b.size() == 1;
        m.countdown = pl.getConfig().getInt("odliczanie");
        m.box = BoundingBox.of(arenaLoc(arena, "rog1").getBlock(), arenaLoc(arena, "rog2").getBlock());
        m.teams.add(new ArrayList<>(a));
        m.teams.add(new ArrayList<>(b));
        matches.add(m);
        for (UUID u : all) {
            Player p = Bukkit.getPlayer(u);
            queue.remove(u);
            players.put(u, m);
            m.alive.add(u);
            p.teleport(arenaLoc(arena, m.team(u) == 0 ? "pos1" : "pos2"));
            pl.reset(p);
            p.setGameMode(GameMode.SURVIVAL);
            p.getInventory().setContents(pl.layout(u, kit));
        }
        for (Player p : m.everyone()) {
            String foe = String.join(", ", m.teams.get(1 - m.team(p.getUniqueId())).stream().map(this::name).toList());
            pl.msg(p, "Przeciwnik: &c" + foe + " &8| &7Kit: &f" + kit + " &8| &7Arena: &f" + arena);
        }
        return true;
    }

    String name(UUID u) { return Objects.requireNonNullElse(Bukkit.getOfflinePlayer(u).getName(), "?"); }

    /** Gracz odpada: smierc, wyjscie z serwera albo /leave. */
    void eliminate(Player p) {
        Match m = match(p);
        if (m == null) return;
        if (m.spectators.remove(p.getUniqueId())) {
            players.remove(p.getUniqueId());
            pl.toLobby(p);
            return;
        }
        if (m.over || !m.alive.remove(p.getUniqueId())) return;
        p.getInventory().clear();
        p.setHealth(p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
        p.setFireTicks(0);
        p.setGameMode(GameMode.SPECTATOR);
        m.everyone().forEach(x -> pl.msg(x, "&c" + p.getName() + " &7odpadl z walki."));
        for (int t = 0; t < 2; t++) {
            if (m.teams.get(t).stream().noneMatch(m.alive::contains)) {
                end(m, 1 - t);
                return;
            }
        }
    }

    /** winner: 0, 1 albo -1 (remis / przerwana). */
    void end(Match m, int winner) {
        if (m.over) return;
        m.over = true;
        int change = winner >= 0 && m.ranked ? rate(m, m.teams.get(winner).get(0), m.teams.get(1 - winner).get(0)) : 0;
        if (winner >= 0) {
            for (int t = 0; t < 2; t++) {
                boolean won = t == winner;
                for (UUID u : m.teams.get(t)) {
                    pl.data.set(pl.path(u) + ".nick", name(u));
                    pl.add(u, won ? "wygrane" : "przegrane", 1);
                    pl.data.set(pl.path(u) + ".streak", won ? pl.stat(u, "streak") + 1 : 0);
                    pl.data.set(pl.path(u) + ".best", Math.max(pl.stat(u, "best"), pl.stat(u, "streak")));
                    List<String> h = new ArrayList<>(pl.data.getStringList(pl.path(u) + ".historia"));
                    h.add(0, (won ? "W" : "P") + ";" + String.join(", ", m.teams.get(1 - t).stream().map(this::name).toList())
                            + ";" + m.kit + ";" + (m.ranked ? (won ? "+" : "-") + change : "-")
                            + ";" + new SimpleDateFormat("dd.MM.yyyy HH:mm").format(new Date()));
                    pl.data.set(pl.path(u) + ".historia", h.subList(0, Math.min(45, h.size())));
                }
            }
        }
        for (Player p : m.everyone()) {
            int team = m.team(p.getUniqueId());
            String head = winner < 0 ? "&eREMIS" : team == winner ? "&a&lWYGRANA" : team < 0 ? "&eKONIEC" : "&c&lPRZEGRANA";
            String sub = change > 0 && team >= 0 ? (team == winner ? "&a+" : "&c-") + change + " ELO" : "";
            p.sendTitle(Duels.c(head), Duels.c(sub), 5, 50, 10);
        }
        Runnable finish = () -> {
            for (Player p : m.everyone()) {
                players.remove(p.getUniqueId());
                pl.toLobby(p);
            }
            restore(m);
            matches.remove(m);
        };
        if (pl.isEnabled()) Bukkit.getScheduler().runTaskLater(pl, finish, 60);
        else finish.run();
    }

    int rate(Match m, UUID w, UUID l) {
        Player a = Bukkit.getPlayer(w), b = Bukkit.getPlayer(l);
        if (pl.getConfig().getBoolean("blokada-tego-samego-ip") && a != null && b != null && a.getAddress() != null
                && b.getAddress() != null && a.getAddress().getAddress().equals(b.getAddress().getAddress())) return 0;
        int rw = pl.elo(w, m.kit), rl = pl.elo(l, m.kit);
        double expected = 1 / (1 + Math.pow(10, (rl - rw) / 400.0));
        int d = (int) Math.max(1, Math.round(pl.getConfig().getInt("elo-k") * (1 - expected)));
        pl.setElo(w, m.kit, rw + d);
        pl.setElo(l, m.kit, rl - d);
        return d;
    }

    void restore(Match m) {
        m.changed.forEach((loc, data) -> loc.getBlock().setBlockData(data, false));
        World w = arenaLoc(m.arena, "pos1").getWorld();
        for (Entity e : w.getNearbyEntities(m.box)) if (!(e instanceof Player)) e.remove();
    }

    void shutdown() {
        for (Match m : new ArrayList<>(matches)) {
            m.over = true;
            m.everyone().forEach(p -> { players.remove(p.getUniqueId()); pl.toLobby(p); });
            restore(m);
        }
        matches.clear();
        for (UUID u : editing.keySet()) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) p.getInventory().clear();
        }
    }

    void spectate(Player p, Player target) {
        Match m = match(target);
        if (m == null || busy(p)) { pl.msg(p, "Nie mozesz teraz ogladac tej walki."); return; }
        queue.remove(p.getUniqueId());
        m.spectators.add(p.getUniqueId());
        players.put(p.getUniqueId(), m);
        p.getInventory().clear();
        p.setGameMode(GameMode.SPECTATOR);
        p.teleport(target.getLocation());
        pl.msg(p, "Ogladasz walke. Wyjscie: &f/leave");
    }

    // ---------- wyzwania i party ----------
    void challenge(Player from, Player to, String kit) {
        if (from.equals(to) || !pl.kitEnabled(kit) || busy(from) || busy(to)) { pl.msg(from, "Nie mozesz teraz wyslac tego wyzwania."); return; }
        List<Request> l = requests.computeIfAbsent(to.getUniqueId(), k -> new ArrayList<>());
        l.removeIf(r -> r.from().equals(from.getUniqueId()));
        l.add(new Request(from.getUniqueId(), kit, System.currentTimeMillis() + 30000));
        pl.msg(from, "Wyslano wyzwanie do &f" + to.getName());
        pl.msg(to, "&f" + from.getName() + " &7wyzywa Cie (&f" + kit + "&7). &a/duel accept " + from.getName() + " &8| &c/duel deny " + from.getName());
    }

    void answer(Player p, Player from, boolean yes) {
        List<Request> l = requests.getOrDefault(p.getUniqueId(), new ArrayList<>());
        Request r = l.stream().filter(x -> x.from().equals(from.getUniqueId()) && x.until() > System.currentTimeMillis()).findFirst().orElse(null);
        if (r == null) { pl.msg(p, "Brak aktywnego wyzwania."); return; }
        l.remove(r);
        if (!yes) { pl.msg(from, "&f" + p.getName() + " &7odrzucil wyzwanie."); return; }
        if (!start(r.kit(), false, List.of(from.getUniqueId()), List.of(p.getUniqueId()))) pl.msg(p, "Brak wolnej areny lub gracz jest zajety.");
    }

    void partyFight(Player p, String kit) {
        Party party = parties.get(p.getUniqueId());
        if (party == null || !party.leader.equals(p.getUniqueId()) || party.members.size() < 2) {
            pl.msg(p, "Musisz byc liderem party z min. 2 graczami.");
            return;
        }
        List<UUID> all = new ArrayList<>(party.members);
        Collections.shuffle(all);
        int half = (all.size() + 1) / 2;
        if (!start(kit, false, all.subList(0, half), all.subList(half, all.size()))) pl.msg(p, "Brak wolnej areny lub ktos z party jest zajety.");
    }

    void partyLeave(UUID u) {
        Party party = parties.remove(u);
        if (party == null) return;
        party.members.remove(u);
        if (party.leader.equals(u) && !party.members.isEmpty()) party.leader = party.members.iterator().next();
        party.members.forEach(x -> {
            Player p = Bukkit.getPlayer(x);
            if (p != null) pl.msg(p, "&f" + name(u) + " &7opuscil party. Lider: &f" + name(party.leader));
        });
    }
}
