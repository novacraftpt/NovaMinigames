package pt.nova.minigames;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import pt.nova.minigames.game.Game;

public final class NovaMinigames extends JavaPlugin {
    public Text text;
    public Store store;
    public Journal journal;
    public Arenas arenas;
    public Menus menus;
    /** arena id -> partida ativa */
    public final Map<String, Game> games = new LinkedHashMap<>();
    private long ticks;

    @Override public void onEnable() {
        saveDefaultConfig();
        text = new Text(this);
        store = new Store(this);
        journal = new Journal(this);
        journal.recoverAll();
        arenas = new Arenas(this);
        menus = new Menus(this);
        MinigameCommand cmd = new MinigameCommand(this);
        getCommand("minigame").setExecutor(cmd);
        getCommand("minigame").setTabCompleter(cmd);
        getServer().getPluginManager().registerEvents(new GameListener(this), this);
        getServer().getPluginManager().registerEvents(menus, this);
        // recupera jogadores que ficaram presos após /reload ou crash
        Bukkit.getOnlinePlayers().forEach(store::restore);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            ticks++;
            for (Game g : new ArrayList<>(games.values())) {
                try {
                    g.tick();
                    if (ticks % 20 == 0) g.tickSecond();
                } catch (Exception ex) {
                    getLogger().log(java.util.logging.Level.SEVERE, "Erro na arena " + g.arena.id, ex);
                    g.stop();
                }
            }
        }, 1L, 1L);
    }

    @Override public void onDisable() { stopAll(); }

    public void stopAll() { new ArrayList<>(games.values()).forEach(Game::stop); }

    public Game gameOf(Player p) {
        for (Game g : games.values()) if (g.players.contains(p.getUniqueId())) return g;
        return null;
    }
}
