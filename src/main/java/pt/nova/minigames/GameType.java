package pt.nova.minigames;

import java.util.function.BiFunction;
import pt.nova.minigames.game.*;

public enum GameType {
    TNTRUN("TNT Run", TntRun::new), TNTTAG("TNT Tag", TntTag::new), SUMO("Sumo", Sumo::new),
    MURDER("Murder Mystery", Murder::new), HIDESEEK("Hide and Seek", HideSeek::new),
    PARKOUR("Parkour", Parkour::new), TOPKILLER("Top Killer", TopKiller::new), BLOCKPARTY("Block Party", BlockParty::new),
    BATTLEROYALE("Battle Royale", BattleRoyale::new);

    public final String title;
    private final BiFunction<NovaMinigames, Arena, Game> factory;

    GameType(String title, BiFunction<NovaMinigames, Arena, Game> factory) { this.title = title; this.factory = factory; }
    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    public Game create(NovaMinigames plugin, Arena arena) { return factory.apply(plugin, arena); }

    public static GameType of(String s) {
        String n = s.replace("_", "").replace("-", "");
        for (GameType t : values()) if (t.name().equalsIgnoreCase(n)) return t;
        return null;
    }
}
