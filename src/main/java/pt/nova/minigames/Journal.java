package pt.nova.minigames;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

/** Regista o bloco original em disco antes de cada alteração, para sobreviver a crashes. */
public final class Journal {
    private final NovaMinigames plugin;
    private final File dir;
    private final Map<String, Set<String>> seen = new HashMap<>();

    Journal(NovaMinigames plugin) {
        this.plugin = plugin;
        dir = new File(plugin.getDataFolder(), "journal");
        dir.mkdirs();
    }

    public void set(String arena, Block b, BlockData data) {
        String pos = b.getWorld().getName() + ";" + b.getX() + ";" + b.getY() + ";" + b.getZ();
        if (seen.computeIfAbsent(arena, k -> new HashSet<>()).add(pos)) {
            try {
                Files.writeString(new File(dir, arena + ".log").toPath(), pos + ";" + b.getBlockData().getAsString() + "\n",
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                throw new IllegalStateException("Journal indisponível", e); // não altera o mapa sem cópia
            }
        }
        b.setBlockData(data, false);
    }

    public void restore(String arena) {
        File f = new File(dir, arena + ".log");
        seen.remove(arena);
        if (!f.exists()) return;
        try {
            boolean complete = true;
            for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
                String[] a = line.split(";", 5);
                if (a.length < 5) continue;
                World w = Bukkit.getWorld(a[0]);
                if (w == null) { complete = false; continue; }
                w.getBlockAt(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]))
                    .setBlockData(Bukkit.createBlockData(a[4]), false);
            }
            if (complete) Files.delete(f.toPath());
        } catch (Exception e) {
            plugin.getLogger().severe("Falha ao restaurar " + arena + ": " + e);
        }
    }

    public void recoverAll() {
        File[] files = dir.listFiles((d, n) -> n.endsWith(".log"));
        if (files == null) return;
        for (File f : files) {
            String arena = f.getName().substring(0, f.getName().length() - 4);
            if (!plugin.games.containsKey(arena)) restore(arena);
        }
    }
}
