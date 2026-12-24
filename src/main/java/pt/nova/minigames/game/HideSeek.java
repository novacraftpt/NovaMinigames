package pt.nova.minigames.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import pt.nova.minigames.*;

public final class HideSeek extends Game {
    private static final class Disguise {
        Material material;
        BlockDisplay display;
        Block solid;
        Location last;
        int still;
    }

    private final Set<UUID> seekers = new HashSet<>();
    private final Map<UUID, Disguise> hiders = new HashMap<>();
    private int hideLeft;

    public HideSeek(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onStart() {
        List<Player> list = online(alive);
        Collections.shuffle(list);
        List<Material> mats = new ArrayList<>();
        for (String s : arena.list("blocks")) { Material m = Material.matchMaterial(s); if (m != null && m.isBlock()) mats.add(m); }
        if (mats.isEmpty()) mats.add(Material.BOOKSHELF);
        int n = list.size() < 2 ? 0 : Math.max(1, list.size() / Math.max(1, arena.num("seeker-ratio")));
        hideLeft = arena.num("hide-time");
        for (int i = 0; i < list.size(); i++) {
            Player p = list.get(i);
            if (i < n) {
                seekers.add(p.getUniqueId());
                p.teleport(arena.loc("spawns.seekers"));
                p.setGlowing(true);
                title(p, plugin.text.get(p, "seeker"), "");
            } else {
                Disguise d = new Disguise();
                d.material = mats.get(random.nextInt(mats.size()));
                d.last = p.getLocation();
                hiders.put(p.getUniqueId(), d);
                p.setInvisible(true);
                show(p, d);
                title(p, plugin.text.get(p, "hider"), "");
            }
        }
    }

    private static Location corner(Location l) {
        return new Location(l.getWorld(), l.getX() - 0.5, l.getY(), l.getZ() - 0.5);
    }

    private void show(Player p, Disguise d) {
        d.display = p.getWorld().spawn(corner(p.getLocation()), BlockDisplay.class, e -> {
            e.setBlock(d.material.createBlockData());
            e.setPersistent(false);
        });
    }

    private void unsolid(Player p, Disguise d) {
        if (d.solid == null) return;
        plugin.journal.set(arena.id, d.solid, Material.AIR.createBlockData());
        d.solid = null;
        for (Player o : online(players)) o.showPlayer(plugin, p);
    }

    @Override protected void onTick() {
        for (Player p : online(hiders.keySet())) {
            Disguise d = hiders.get(p.getUniqueId());
            Location now = p.getLocation();
            if (d.solid != null) {
                if (d.solid.getLocation().add(0.5, 0, 0.5).distanceSquared(now) > 0.8) { unsolid(p, d); show(p, d); d.still = 0; }
            } else {
                if (d.display != null) d.display.teleport(corner(now));
                boolean moved = now.getWorld() != d.last.getWorld() || now.distanceSquared(d.last) > 0.01;
                d.still = moved ? 0 : d.still + 1;
                Block b = now.getBlock();
                if (d.still >= arena.num("still-ticks") && b.isEmpty() && arena.contains(now)) {
                    if (d.display != null) d.display.remove();
                    plugin.journal.set(arena.id, b, d.material.createBlockData());
                    d.solid = b;
                    for (Player o : online(players)) if (!o.equals(p)) o.hidePlayer(plugin, p);
                    bar(p, plugin.text.get(p, "solid"));
                }
            }
            d.last = now;
        }
    }

    @Override protected void onSecond() {
        if (hideLeft <= 0) { taunt(); return; }
        if (--hideLeft > 0) {
            for (Player p : online(players)) bar(p, plugin.text.get(p, "countdown", "time", hideLeft));
            return;
        }
        List<Location> spawns = arena.locs("spawns.game");
        for (Player p : online(seekers)) {
            if (!alive.contains(p.getUniqueId())) continue;
            p.teleport(spawns.get(random.nextInt(spawns.size())));
            p.getInventory().setItem(0, new ItemStack(Material.WOODEN_SWORD));
        }
        broadcast("released");
        elapsed = 0; // a duração conta a partir da libertação
    }

    private void taunt() {
        int every = Math.max(5, arena.num("taunt-interval")), warn = Math.max(1, arena.num("taunt-warning"));
        int left = every - (elapsed + 1) % every;
        if (left == every) {
            String sound = plugin.getConfig().getString("sounds.taunt", "");
            for (Player p : online(hiders.keySet())) p.getWorld().playSound(p.getLocation(), sound, 2f, 1f);
            broadcast("taunt-now");
        } else if (left % warn == 0) broadcast("taunt-in", "time", left);
    }

    @Override public boolean onMove(Player p, Location to) {
        if (hideLeft > 0 && seekers.contains(p.getUniqueId())) {
            Location box = arena.loc("spawns.seekers");
            if (to.getWorld() != box.getWorld() || to.distanceSquared(box) > 25) p.teleport(box);
            return true;
        }
        return false;
    }

    public void onHitBlock(Player seeker, Block b) {
        if (state != State.RUNNING || hideLeft > 0 || !seekers.contains(seeker.getUniqueId())) return;
        for (Map.Entry<UUID, Disguise> e : hiders.entrySet()) {
            if (b.equals(e.getValue().solid)) {
                Player p = Bukkit.getPlayer(e.getKey());
                if (p != null) eliminate(p);
                return;
            }
        }
    }

    @Override public void onDamage(Player victim, Player attacker, EntityDamageEvent e) {
        e.setCancelled(true);
        if (hideLeft <= 0 && attacker != null && seekers.contains(attacker.getUniqueId()) && hiders.containsKey(victim.getUniqueId()))
            eliminate(victim);
    }

    @Override protected void onOut(Player p) {
        Disguise d = hiders.remove(p.getUniqueId());
        if (d != null) {
            unsolid(p, d);
            if (d.display != null) d.display.remove();
        }
        p.setInvisible(false);
    }

    @Override protected void checkWin() {
        if (hiders.isEmpty()) end(seekers);
        else if (Collections.disjoint(seekers, alive)) end(hiders.keySet());
    }

    @Override protected void timeUp() { end(new ArrayList<>(hiders.keySet())); }
    @Override protected boolean isDraw() { return false; }

    @Override protected void onCleanup() {
        for (Disguise d : hiders.values()) if (d.display != null) d.display.remove();
        for (Player p : online(players)) p.setInvisible(false);
    }
}
