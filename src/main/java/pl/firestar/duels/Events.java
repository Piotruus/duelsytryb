package pl.firestar.duels;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import java.util.List;

class Events implements Listener {
    final Duels pl;
    Events(Duels pl) { this.pl = pl; }

    boolean lobbyLocked(Player p) {
        return pl.inLobbyWorld(p) && pl.game.match(p) == null && p.getGameMode() != GameMode.CREATIVE;
    }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        pl.data.set(pl.path(e.getPlayer().getUniqueId()) + ".nick", e.getPlayer().getName());
        if (pl.lobby() != null) Bukkit.getScheduler().runTask(pl, () -> pl.toLobby(e.getPlayer()));
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        pl.game.queue.remove(p.getUniqueId());
        pl.game.editing.remove(p.getUniqueId());
        pl.game.requests.remove(p.getUniqueId());
        pl.game.partyLeave(p.getUniqueId());
        if (pl.game.match(p) != null) {
            pl.game.eliminate(p);
            pl.game.players.remove(p.getUniqueId());
            p.getInventory().clear();
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void damage(EntityDamageEvent e) {
        Player attacker = null;
        if (e instanceof EntityDamageByEntityEvent by) {
            if (by.getDamager() instanceof Player a) attacker = a;
            else if (by.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player a) attacker = a;
        }
        if (!(e.getEntity() instanceof Player p)) {
            if (attacker != null && lobbyLocked(attacker)) e.setCancelled(true);
            return;
        }
        Game.Match m = pl.game.match(p);
        if (m == null) {
            if (pl.inLobbyWorld(p) || attacker != null && pl.game.match(attacker) != null) e.setCancelled(true);
            return;
        }
        boolean ally = attacker != null && !attacker.equals(p)
                && (pl.game.match(attacker) != m || m.team(attacker.getUniqueId()) == m.team(p.getUniqueId()));
        if (!m.fighting || m.over || ally || !m.alive.contains(p.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (pl.kits.getBoolean("kity." + m.kit + ".sumo")) e.setDamage(0);
        if (pl.kits.getBoolean("kity." + m.kit + ".boxing")) {
            e.setDamage(0);
            if (attacker != null) {
                int n = m.hits.merge(attacker.getUniqueId(), 1, Integer::sum);
                attacker.sendActionBar(net.kyori.adventure.text.Component.text("Trafienia: " + n + "/100"));
                if (n >= 100) {
                    for (var id : new java.util.ArrayList<>(m.teams.get(m.team(p.getUniqueId())))) {
                        Player foe = Bukkit.getPlayer(id);
                        if (foe != null && pl.game.match(foe) == m) pl.game.eliminate(foe);
                    }
                }
            }
            return;
        }
        boolean totem = p.getInventory().getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                || p.getInventory().getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING;
        if (e.getFinalDamage() >= p.getHealth() && (!totem || e.getCause() == EntityDamageEvent.DamageCause.VOID)) {
            e.setCancelled(true);
            pl.game.eliminate(p);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void regain(EntityRegainHealthEvent e) {
        if (!(e.getEntity() instanceof Player p) || e.getRegainReason() != EntityRegainHealthEvent.RegainReason.SATIATED) return;
        Game.Match m = pl.game.match(p);
        if (m != null && pl.kits.getBoolean("kity." + m.kit + ".bez-regeneracji")) e.setCancelled(true);
    }

    @EventHandler
    public void death(PlayerDeathEvent e) {
        Player p = e.getEntity();
        if (pl.game.match(p) == null) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        Bukkit.getScheduler().runTask(pl, () -> { p.spigot().respawn(); pl.game.eliminate(p); });
    }

    @EventHandler
    public void move(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        Game.Match m = pl.game.match(p);
        if (m == null || m.over || !m.alive.contains(p.getUniqueId())) {
            if (m == null && pl.inLobbyWorld(p) && e.getTo().getY() < pl.lobby().getY() - 40) p.teleport(pl.lobby());
            return;
        }
        if (!m.fighting) {
            if (e.getFrom().getX() != e.getTo().getX() || e.getFrom().getZ() != e.getTo().getZ()) e.setCancelled(true);
        } else if (e.getTo().getY() < m.box.getMinY() - 3) {
            pl.game.eliminate(p);
        } else if (e.getTo().getX() < m.box.getMinX() || e.getTo().getX() > m.box.getMaxX()
                || e.getTo().getZ() < m.box.getMinZ() || e.getTo().getZ() > m.box.getMaxZ()) {
            e.setCancelled(true);
        }
    }

    boolean build(Game.Match m) { return m.fighting && !m.over && pl.kits.getBoolean("kity." + m.kit + ".budowanie"); }

    @EventHandler(ignoreCancelled = true)
    public void place(BlockPlaceEvent e) {
        Game.Match m = pl.game.match(e.getPlayer());
        if (m == null) { if (lobbyLocked(e.getPlayer())) e.setCancelled(true); return; }
        if (!build(m) || !m.inside(e.getBlock().getLocation())) { e.setCancelled(true); return; }
        m.changed.putIfAbsent(e.getBlock().getLocation(), e.getBlockReplacedState().getBlockData());
        m.placed.add(e.getBlock().getLocation());
    }

    @EventHandler(ignoreCancelled = true)
    public void broke(BlockBreakEvent e) {
        Game.Match m = pl.game.match(e.getPlayer());
        if (m == null) { if (lobbyLocked(e.getPlayer())) e.setCancelled(true); return; }
        boolean arenaBlocks = pl.kits.getBoolean("kity." + m.kit + ".niszczenie-areny");
        if (!build(m) || !m.inside(e.getBlock().getLocation()) || !arenaBlocks && !m.placed.contains(e.getBlock().getLocation())) {
            e.setCancelled(true);
            return;
        }
        m.remember(e.getBlock());
        e.setDropItems(false);
    }

    @EventHandler(ignoreCancelled = true)
    public void bucket(PlayerBucketEmptyEvent e) { bucket(e.getPlayer(), e.getBlock(), e, true); }

    @EventHandler(ignoreCancelled = true)
    public void bucket(PlayerBucketFillEvent e) { bucket(e.getPlayer(), e.getBlock(), e, false); }

    void bucket(Player p, Block b, Cancellable e, boolean empty) {
        Game.Match m = pl.game.match(p);
        if (m == null) { if (lobbyLocked(p)) e.setCancelled(true); return; }
        if (!build(m) || !m.inside(b.getLocation())) { e.setCancelled(true); return; }
        m.remember(b);
        if (empty) m.placed.add(b.getLocation());
    }

    Game.Match at(Block b) {
        for (Game.Match m : pl.game.matches) if (m.inside(b.getLocation())) return m;
        return null;
    }

    @EventHandler(ignoreCancelled = true)
    public void flow(BlockFromToEvent e) {
        Game.Match m = at(e.getBlock());
        if (m == null) return;
        if (!m.inside(e.getToBlock().getLocation())) e.setCancelled(true);
        else m.remember(e.getToBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void form(BlockFormEvent e) {
        Game.Match m = at(e.getBlock());
        if (m == null) return;
        m.remember(e.getBlock());
        m.placed.add(e.getBlock().getLocation());
    }

    @EventHandler(ignoreCancelled = true)
    public void spread(BlockSpreadEvent e) { if (at(e.getBlock()) != null) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void burn(BlockBurnEvent e) { if (at(e.getBlock()) != null) e.setCancelled(true); }

    void explode(List<Block> blocks, Block origin) {
        Game.Match m = at(origin);
        if (m == null) return;
        blocks.removeIf(b -> !m.placed.contains(b.getLocation()));
        blocks.forEach(m::remember);
    }

    @EventHandler public void explode(EntityExplodeEvent e) { explode(e.blockList(), e.getLocation().getBlock()); }
    @EventHandler public void explode(BlockExplodeEvent e) { explode(e.blockList(), e.getBlock()); }

    @EventHandler
    public void drop(PlayerDropItemEvent e) {
        if (lobbyLocked(e.getPlayer()) || pl.game.editing.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler
    public void pickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && lobbyLocked(p)) e.setCancelled(true);
    }

    @EventHandler
    public void food(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && lobbyLocked(p)) e.setCancelled(true);
    }

    @EventHandler
    public void click(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p && lobbyLocked(p) && !pl.game.editing.containsKey(p.getUniqueId()))
            e.setCancelled(true);
    }

    @EventHandler
    public void swap(PlayerSwapHandItemsEvent e) {
        if (lobbyLocked(e.getPlayer()) && !pl.game.editing.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler
    public void use(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!pl.inLobbyWorld(p) || pl.game.match(p) != null || e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND
                || !e.getAction().isRightClick() || e.getItem() == null || !e.getItem().hasItemMeta()
                || !e.getItem().getItemMeta().getPersistentDataContainer().has(Duels.KEY)) return;
        e.setCancelled(true);
        if (pl.game.editing.containsKey(p.getUniqueId())) return;
        switch (e.getItem().getType()) {
            case IRON_SWORD -> pl.menus.kits(p, "ranked");
            case STONE_SWORD -> pl.menus.kits(p, "unranked");
            case NAME_TAG -> {
                if (pl.game.parties.containsKey(p.getUniqueId())) pl.menus.kits(p, "party");
                else p.performCommand("party create");
            }
            case BOOK -> pl.menus.kits(p, "edit");
            case CLOCK -> pl.menus.history(p);
            case EMERALD -> pl.menus.topki(p);
            case RED_DYE -> pl.game.leaveQueue(p);
            default -> {}
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void command(PlayerCommandPreprocessEvent e) {
        if (pl.game.match(e.getPlayer()) == null || e.getPlayer().hasPermission("firestarduels.admin")) return;
        String cmd = e.getMessage().substring(1).split(" ")[0].toLowerCase();
        if (!pl.getConfig().getStringList("komendy-w-walce").contains(cmd)) {
            e.setCancelled(true);
            pl.msg(e.getPlayer(), "Ta komenda jest zablokowana podczas walki.");
        }
    }
}
