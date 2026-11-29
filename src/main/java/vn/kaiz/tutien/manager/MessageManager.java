package vn.kaiz.tutien.manager;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import vn.kaiz.tutien.TuTienCore;

import java.io.File;
import java.util.List;
import java.util.Map;

public class MessageManager {

    private final TuTienCore plugin;
    private FileConfiguration messages;
    private String prefix;

    public MessageManager(TuTienCore plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        messages = YamlConfiguration.loadConfiguration(file);
        prefix = color(messages.getString("prefix", "&8[&b&lTuTiên&8] &r"));
    }

    // ── Core send ─────────────────────────────────────────────────────────────

    public void send(CommandSender sender, String path, Map<String, String> placeholders) {
        String raw = messages.getString(path);
        if (raw == null) {
            plugin.getLogger().warning("Missing message key: " + path);
            return;
        }
        sender.sendMessage(prefix + replace(raw, placeholders));
    }

    public void send(CommandSender sender, String path) {
        send(sender, path, Map.of());
    }

    public void sendList(CommandSender sender, String path, Map<String, String> placeholders) {
        List<String> lines = messages.getStringList(path);
        for (String line : lines) {
            sender.sendMessage(replace(color(line), placeholders));
        }
    }

    // ── Convenience shortcuts ─────────────────────────────────────────────────

    public void sendRaw(CommandSender sender, String message) {
        sender.sendMessage(prefix + color(message));
    }

    public String get(String path) {
        return color(messages.getString(path, "&c[MSG NOT FOUND: " + path + "]"));
    }

    public String get(String path, Map<String, String> placeholders) {
        return replace(get(path), placeholders);
    }

    // ── Utilities ─────────────────────────────────────────────────────────────

    public static String color(String text) {
        if (text == null) return "";
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    private String replace(String text, Map<String, String> map) {
        String result = color(text);
        for (var entry : map.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }

    public String getPrefix() { return prefix; }
}
