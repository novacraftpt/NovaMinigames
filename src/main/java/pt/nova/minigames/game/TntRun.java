package pt.nova.minigames.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import pt.nova.minigames.*;

public final class TntRun extends Game {
    private final Map<Block, Integer> timers = new HashMap<>();

    public TntRun(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onTick() {
        Set<Block> occupied = new HashSet<>();
        for (Player p : online(alive)) {
            Location l = p.getLocation();
            if (l.getBlock().getType() == Material.LAVA || l.getY() < arena.minY()) { eliminate(p); continue; }
            // os 4 cantos da hitbox, para apanhar quem está na borda
            for (double x : new double[]{-0.3, 0.3}) for (double z : new double[]{-0.3, 0.3}) {
                Block b = l.clone().add(x, -0.1, z).getBlock();
                if (b.getType() == Material.TNT && arena.contains(b.getLocation())) occupied.add(b);
            }
        }
        if (state != State.RUNNING || elapsed < arena.num("grace-seconds")) return;
        if (arena.flag("require-continuous")) timers.keySet().retainAll(occupied);
        for (Block b : occupied) timers.putIfAbsent(b, 0);
        int delay = arena.num("delay-ticks");
        timers.entrySet().removeIf(e -> {
            e.setValue(e.getValue() + 1);
            if (e.getValue() <= delay) return false;
            plugin.journal.set(arena.id, e.getKey(), Material.AIR.createBlockData());
            return true;
        });
    }
}
