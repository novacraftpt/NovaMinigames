package pt.nova.minigames.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import pt.nova.minigames.*;

/** O chão é marcado com bedrock; é substituído por concreto e volta a bedrock no fim. */
public final class BlockParty extends Game {
    private final Map<Block, Material> floor = new HashMap<>();
    private final List<Material> palette = new ArrayList<>();
    private Material color;
    private final Deque<Material> recent = new ArrayDeque<>();
    private int ticks, round, lowest;
    private boolean removed;

    public BlockParty(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onStart() {
        for (String s : arena.list("colors")) { Material m = Material.matchMaterial(s); if (m != null) palette.add(m); }
        Location a = arena.loc("pos1"), b = arena.loc("pos2");
        lowest = Integer.MAX_VALUE;
        for (int x = Math.min(a.getBlockX(), b.getBlockX()); x <= Math.max(a.getBlockX(), b.getBlockX()); x++)
            for (int y = arena.minY(); y <= Math.max(a.getBlockY(), b.getBlockY()); y++)
                for (int z = Math.min(a.getBlockZ(), b.getBlockZ()); z <= Math.max(a.getBlockZ(), b.getBlockZ()); z++) {
                    Block block = a.getWorld().getBlockAt(x, y, z);
                    if (block.getType() == Material.BEDROCK) {
                        floor.put(block, Material.BEDROCK);
                        lowest = Math.min(lowest, y);
                    }
                }
        if (floor.isEmpty() || palette.isEmpty()) {
            broadcast("no-bedrock");
            stop();
            return;
        }
        next();
    }

    private void paint() {
        int size = Math.max(1, arena.num("tile-size"));
        Map<String, Material> tiles = new HashMap<>();
        for (Map.Entry<Block, Material> e : floor.entrySet()) {
            Block b = e.getKey();
            String tile = Math.floorDiv(b.getX(), size) + ":" + Math.floorDiv(b.getZ(), size);
            Material m = tiles.computeIfAbsent(tile, k -> palette.get(random.nextInt(palette.size())));
            e.setValue(m);
            plugin.journal.set(arena.id, b, m.createBlockData());
        }
        if (!floor.containsValue(color)) { // garante que a cor pedida existe no chão
            Block any = new ArrayList<>(floor.keySet()).get(random.nextInt(floor.size()));
            String tile = Math.floorDiv(any.getX(), size) + ":" + Math.floorDiv(any.getZ(), size);
            for (Map.Entry<Block, Material> e : floor.entrySet()) {
                Block b = e.getKey();
                if (!tile.equals(Math.floorDiv(b.getX(), size) + ":" + Math.floorDiv(b.getZ(), size))) continue;
                e.setValue(color);
                plugin.journal.set(arena.id, b, color.createBlockData());
            }
        }
    }

    private void next() {
        removed = false;
        List<Material> options = new ArrayList<>(palette);
        options.removeAll(recent);
        if (options.isEmpty()) options = palette; // menos de 3 cores configuradas
        color = options.get(random.nextInt(options.size()));
        recent.addLast(color);
        if (recent.size() > 2) recent.removeFirst();
        paint();
        double seconds = Math.max(arena.decimal("time-min"), arena.decimal("time-start") - round++ * arena.decimal("time-step"));
        ticks = (int) (seconds * 20);
        for (Player p : online(players)) title(p, plugin.text.get(p, "color", "color", colorName(p)), "");
        for (Player p : online(alive)) for (int i = 0; i < 9; i++) p.getInventory().setItem(i, new ItemStack(color));
    }

    private String colorName(Player p) { return plugin.text.get(p, "color-" + color.name().replace("_CONCRETE", "")); }

    @Override protected void onTick() {
        for (Player p : online(alive)) if (p.getLocation().getY() < lowest - 1 || inLiquid(p.getLocation())) eliminate(p);
        if (state != State.RUNNING) return;
        if (!removed && ticks % 20 == 0)
            for (Player p : online(players)) bar(p, plugin.text.get(p, "color-time", "color", colorName(p), "time", (ticks + 19) / 20));
        if (--ticks > 0) return;
        if (!removed) {
            floor.forEach((block, m) -> {
                if (m != color) plugin.journal.set(arena.id, block, Material.AIR.createBlockData());
            });
            removed = true;
            ticks = arena.num("gap") * 20;
        } else next();
    }
}
