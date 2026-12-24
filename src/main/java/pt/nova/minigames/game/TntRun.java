package pt.nova.minigames.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import pt.nova.minigames.*;

/**
 * Só a largura/comprimento de pos1-pos2 importa: as camadas de TNT são procuradas em altura,
 * por isso não faz diferença o Y em que o staff marcou os cantos.
 */
public final class TntRun extends Game {
    private final Set<Block> floor = new HashSet<>();
    private final Map<Block, Long> breaking = new LinkedHashMap<>(); // bloco -> tick em que parte
    private long now;
    private int lowest = Integer.MAX_VALUE;

    public TntRun(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onStart() {
        Location a = arena.loc("pos1"), b = arena.loc("pos2");
        World w = a.getWorld();
        int from = Math.max(w.getMinHeight(), arena.minY() - 64);
        int to = Math.min(w.getMaxHeight() - 1, Math.max(a.getBlockY(), b.getBlockY()) + 16);
        for (int x = Math.min(a.getBlockX(), b.getBlockX()); x <= Math.max(a.getBlockX(), b.getBlockX()); x++)
            for (int z = Math.min(a.getBlockZ(), b.getBlockZ()); z <= Math.max(a.getBlockZ(), b.getBlockZ()); z++)
                for (int y = from; y <= to; y++) {
                    Block block = w.getBlockAt(x, y, z);
                    if (block.getType() == Material.TNT) {
                        floor.add(block);
                        lowest = Math.min(lowest, y);
                    }
                }
        if (floor.isEmpty()) {
            broadcast("no-tnt");
            stop();
        }
    }

    @Override protected void onTick() {
        now++;
        boolean armed = now > arena.num("grace-seconds") * 20L;
        for (Player p : online(alive)) {
            Location l = p.getLocation();
            if (l.getBlock().getType() == Material.LAVA || l.getY() < lowest - 4) {
                eliminate(p);
                if (state != State.RUNNING) return;
                continue;
            }
            if (!armed) continue;
            // centro e cantos da hitbox, para apanhar quem está na borda
            for (double x : new double[]{-0.3, 0, 0.3})
                for (double z : new double[]{-0.3, 0, 0.3}) {
                    Block under = l.clone().add(x, -0.1, z).getBlock();
                    if (floor.contains(under)) breaking.putIfAbsent(under, now + arena.num("delay-ticks"));
                }
        }
        Iterator<Map.Entry<Block, Long>> it = breaking.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Block, Long> e = it.next();
            if (e.getValue() > now) continue;
            plugin.journal.set(arena.id, e.getKey(), Material.AIR.createBlockData());
            floor.remove(e.getKey());
            it.remove();
        }
    }
}
