package pt.nova.minigames;

import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.world.WorldLoadEvent;
import pt.nova.minigames.game.*;

final class GameListener implements Listener {
    private final NovaMinigames plugin;

    GameListener(NovaMinigames plugin) { this.plugin = plugin; }

    private boolean inGame(Entity e) { return e instanceof Player p && plugin.gameOf(p) != null; }

    private boolean isProtected(Player p, Location l) {
        if (plugin.gameOf(p) != null) return true;
        if (p.hasPermission("novaminigames.bypass")) return false;
        return plugin.games.values().stream().anyMatch(g -> g.arena.contains(l));
    }

    @EventHandler void quit(PlayerQuitEvent e) {
        Game g = plugin.gameOf(e.getPlayer());
        if (g != null) g.leave(e.getPlayer());
    }

    @EventHandler void join(PlayerJoinEvent e) { plugin.store.restore(e.getPlayer()); }

    @EventHandler void world(WorldLoadEvent e) { plugin.journal.recoverAll(); }

    @EventHandler(priority = EventPriority.HIGHEST) void damage(EntityDamageEvent e) {
        Player attacker = null;
        if (e instanceof EntityDamageByEntityEvent by) {
            Entity d = by.getDamager();
            if (d instanceof Player p) attacker = p;
            else if (d instanceof Projectile pr && pr.getShooter() instanceof Player p) attacker = p;
        }
        Game g = e.getEntity() instanceof Player p ? plugin.gameOf(p) : null;
        if (g == null) {
            if (attacker != null && plugin.gameOf(attacker) != null) e.setCancelled(true);
            return;
        }
        Player victim = (Player) e.getEntity();
        boolean valid = g.state == Game.State.RUNNING && g.alive.contains(victim.getUniqueId())
            && (attacker == null || g.alive.contains(attacker.getUniqueId()));
        if (!valid) e.setCancelled(true);
        else g.onDamage(victim, attacker, e);
    }

    @EventHandler(priority = EventPriority.HIGHEST) void move(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        Game g = plugin.gameOf(p);
        Location to = e.getTo();
        if (g == null || g.state != Game.State.RUNNING || to == null) return;
        if (g.onMove(p, to)) return;
        if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR) {
            Location spec = g.arena.loc("spawns.spectator");
            if (!g.arena.contains(to) && (to.getWorld() != spec.getWorld() || to.distanceSquared(spec) > 900)) p.teleport(spec);
            return;
        }
        // limites horizontais e teto; a queda é tratada por cada jogo
        if (to.getY() >= g.arena.minY()) {
            if (!g.arena.contains(to)) {
                if (g.arena.contains(e.getFrom())) e.setTo(e.getFrom());
                else p.teleport(g.arena.loc("spawns.spectator"));
            }
        } else {
            Location check = to.clone();
            check.setY(g.arena.minY());
            if (!g.arena.contains(check)) e.setTo(e.getFrom());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST) void command(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (plugin.gameOf(p) == null || p.hasPermission("novaminigames.bypass")) return;
        String label = e.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        label = label.substring(label.indexOf(':') + 1);
        if (!plugin.getConfig().getStringList("allowed-commands").contains(label)) {
            e.setCancelled(true);
            plugin.text.send(p, "blocked");
        }
    }

    @EventHandler void breakBlock(BlockBreakEvent e) {
        if (isProtected(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler void place(BlockPlaceEvent e) {
        if (isProtected(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler void bucket(PlayerBucketEmptyEvent e) {
        if (isProtected(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler void bucketFill(PlayerBucketFillEvent e) {
        if (isProtected(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler void explode(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.games.values().stream().anyMatch(g -> g.arena.contains(b.getLocation())));
    }

    @EventHandler void interact(PlayerInteractEvent e) {
        Game g = plugin.gameOf(e.getPlayer());
        if (g == null || e.getClickedBlock() == null) return;
        if (e.getAction() == Action.LEFT_CLICK_BLOCK && g instanceof HideSeek h) h.onHitBlock(e.getPlayer(), e.getClickedBlock());
        e.setUseInteractedBlock(Event.Result.DENY);
        if (e.getAction() == Action.PHYSICAL) e.setCancelled(true);
    }

    @EventHandler void pickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Game g = plugin.gameOf(p);
        if (g == null) return;
        e.setCancelled(true);
        if (g instanceof Murder m) m.onPickup(p, e.getItem());
    }

    @EventHandler void arrowPickup(PlayerPickupArrowEvent e) { if (inGame(e.getPlayer())) e.setCancelled(true); }
    @EventHandler void drop(PlayerDropItemEvent e) { if (inGame(e.getPlayer())) e.setCancelled(true); }
    @EventHandler void swap(PlayerSwapHandItemsEvent e) { if (inGame(e.getPlayer())) e.setCancelled(true); }
    @EventHandler void click(InventoryClickEvent e) { if (inGame(e.getWhoClicked())) e.setCancelled(true); }
    @EventHandler void food(FoodLevelChangeEvent e) { if (inGame(e.getEntity())) e.setCancelled(true); }

    @EventHandler void projectile(ProjectileHitEvent e) {
        if (e.getEntity().getShooter() instanceof Player p && inGame(p) && e.getHitBlock() != null) e.getEntity().remove();
    }

    @EventHandler void teleport(PlayerTeleportEvent e) {
        // espectadores não podem saltar para fora do evento pelo menu do modo espectador
        if (e.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE && inGame(e.getPlayer())
                && !plugin.gameOf(e.getPlayer()).arena.contains(e.getTo())) e.setCancelled(true);
    }
}
