package pt.nova.minigames.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import pt.nova.minigames.*;

public final class BlockParty extends Game {
    private final Map<Block, BlockData> floor = new HashMap<>();
    private Material color;
    private int ticks, round, lowest;
    private boolean removed;

    public BlockParty(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onStart() {
        Set<Material> palette = new HashSet<>();
        for (String s : arena.list("colors")) { Material m = Material.matchMaterial(s); if (m != null) palette.add(m); }
        Location a = arena.loc("pos1"), b = arena.loc("pos2");
        lowest = Integer.MAX_VALUE;
        for (int x = Math.min(a.getBlockX(), b.getBlockX()); x <= Math.max(a.getBlockX(), b.getBlockX()); x++)
            for (int y = arena.minY(); y <= Math.max(a.getBlockY(), b.getBlockY()); y++)
                for (int z = Math.min(a.getBlockZ(), b.getBlockZ()); z <= Math.max(a.getBlockZ(), b.getBlockZ()); z++) {
                    Block block = a.getWorld().getBlockAt(x, y, z);
                    if (palette.contains(block.getType())) {
                        floor.put(block, block.getBlockData());
                        lowest = Math.min(lowest, y);
                    }
                }
        if (floor.isEmpty()) { stop(); return; }
        next();
    }

    private void next() {
        removed = false;
        List<Material> present = floor.values().stream().map(BlockData::getMaterial).distinct().toList();
        color = present.get(random.nextInt(present.size()));
        double seconds = Math.max(arena.decimal("time-min"), arena.decimal("time-start") - round++ * arena.decimal("time-step"));
        ticks = (int) (seconds * 20);
        String name = color.name().replace("_WOOL", "").replace('_', ' ');
        for (Player p : online(players)) title(p, plugin.text.get(p, "color", "color", name), "");
        for (Player p : online(alive)) for (int i = 0; i < 9; i++) p.getInventory().setItem(i, new ItemStack(color));
    }

    @Override protected void onTick() {
        for (Player p : online(alive)) if (p.getLocation().getY() < lowest - 1 || inLiquid(p.getLocation())) eliminate(p);
        if (state != State.RUNNING || --ticks > 0) return;
        if (!removed) {
            floor.forEach((block, data) -> {
                if (data.getMaterial() != color) plugin.journal.set(arena.id, block, Material.AIR.createBlockData());
            });
            removed = true;
            ticks = arena.num("gap") * 20;
        } else {
            floor.forEach((block, data) -> block.setBlockData(data, false));
            next();
        }
    }
}
