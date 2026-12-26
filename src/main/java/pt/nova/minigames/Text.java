package pt.nova.minigames;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public final class Text {
    /** Serializador que mantém as cores hexadecimais dos gradientes. */
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
        .character('\u00a7').hexColors().useUnusualXRepeatedCharacterHexFormat().build();
    private final NovaMinigames plugin;
    private final Map<String, YamlConfiguration> langs = new HashMap<>();

    Text(NovaMinigames plugin) { this.plugin = plugin; load(); }

    void load() {
        for (String l : new String[]{"pt", "en"}) {
            File f = new File(plugin.getDataFolder(), "lang/" + l + ".yml");
            if (!f.exists()) plugin.saveResource("lang/" + l + ".yml", false);
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            y.setDefaults(YamlConfiguration.loadConfiguration(
                new InputStreamReader(plugin.getResource("lang/" + l + ".yml"), StandardCharsets.UTF_8)));
            langs.put(l, y);
        }
    }

    public static String color(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
    public static Component c(String s) { return LEGACY.deserialize(color(s)); }

    /** O prefixo vem do config.yml em formato MiniMessage. */
    private String prefix() {
        String raw = java.util.Objects.requireNonNullElse(plugin.getConfig().getString("prefix"), "");
        return LEGACY.serialize(MiniMessage.miniMessage().deserialize(raw)) + "\u00a7r ";
    }

    /** args: pares chave, valor */
    public String get(CommandSender to, String key, Object... args) {
        if (key.equals("prefix")) return prefix();
        String lang = to instanceof Player p ? plugin.store.language(p) : plugin.getConfig().getString("default-language", "pt");
        String s = langs.getOrDefault(lang, langs.get("pt")).getString(key); // consulta também o ficheiro do jar
        if (s == null) s = key;
        for (int i = 0; i + 1 < args.length; i += 2) s = s.replace("{" + args[i] + "}", String.valueOf(args[i + 1]));
        return color(s);
    }

    public void send(CommandSender to, String key, Object... args) {
        to.sendMessage(get(to, "prefix") + get(to, key, args));
    }
}
