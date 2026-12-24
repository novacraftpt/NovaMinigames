package pt.nova.minigames.game;

import java.util.*;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import pt.nova.minigames.*;

public final class Parkour extends Game {
    private static final class Run {
        long start = -1;
        int checkpoint;
        Location respawn, origin;
    }

    private final Map<UUID, Run> runs = new HashMap<>();
    private List<Location> checkpoints;

    public Parkour(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onStart() {
        checkpoints = arena.locs("checkpoints");
        boolean together = arena.str("start-mode").equalsIgnoreCase("together");
        for (Player p : online(alive)) {
            Run r = new Run();
            r.origin = r.respawn = p.getLocation(); // cada um no seu spawn
            if (together) r.start = System.currentTimeMillis();
            runs.put(p.getUniqueId(), r);
            for (Player o : online(alive)) if (!o.equals(p)) p.hidePlayer(plugin, o);
        }
    }

    private static boolean near(Location a, Location b) {
        return a.getWorld() == b.getWorld() && a.distanceSquared(b) <= 2.25;
    }

    @Override protected void onTick() {
        for (Player p : online(alive)) {
            Run r = runs.get(p.getUniqueId());
            if (r == null) continue;
            Location l = p.getLocation();
            if (r.start < 0 && !near(l, r.origin)) r.start = System.currentTimeMillis();
            if (l.getY() < r.respawn.getY() - arena.num("fall-depth") || l.getY() < arena.minY() || inLiquid(l)) {
                p.setFallDistance(0);
                p.teleport(r.respawn);
                continue;
            }
            if (r.checkpoint < checkpoints.size() && near(l, checkpoints.get(r.checkpoint))) {
                r.respawn = checkpoints.get(r.checkpoint++);
                bar(p, plugin.text.get(p, "checkpoint", "count", r.checkpoint, "max", checkpoints.size()));
            }
            if (r.start >= 0 && arena.inFinish(l) && (!arena.flag("require-checkpoints") || r.checkpoint >= checkpoints.size())) {
                long ms = System.currentTimeMillis() - r.start;
                String best = "best." + arena.id;
                int old = plugin.store.stat(p.getUniqueId(), best);
                if (old == 0 || ms < old) plugin.store.add(p.getUniqueId(), best, (int) ms - old);
                broadcast("finished", "player", p.getName(), "time", String.format("%.2f", ms / 1000.0));
                end(List.of(p.getUniqueId()));
                return;
            }
        }
    }

    @Override protected void checkWin() { if (alive.isEmpty()) end(List.of()); }

    @Override protected void onOut(Player p) { runs.remove(p.getUniqueId()); }
}
