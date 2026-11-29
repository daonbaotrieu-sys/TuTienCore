package vn.kaiz.tutien.manager;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory cache of all online PlayerData.
 * Data is loaded async on join and removed on quit (after a final async save).
 */
public class PlayerDataManager {

    private final TuTienCore plugin;
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();

    public PlayerDataManager(TuTienCore plugin) {
        this.plugin = plugin;
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    public void loadPlayer(UUID uuid, String name) {
        plugin.getDatabaseManager().loadAsync(uuid, name).thenAccept(data -> {
            cache.put(uuid, data);
            // Apply realm attributes on main thread
            Bukkit.getScheduler().runTask(plugin, () -> {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null) {
                    plugin.getRealmManager().applyRealmAttributes(player, data);
                    plugin.getMessageManager().send(player, "player.data-loaded");
                }
            });
        });
    }

    public void unloadPlayer(UUID uuid) {
        PlayerData data = cache.remove(uuid);
        if (data != null) {
            data.setCultivating(false);
            plugin.getDatabaseManager().saveAsync(data);
        }
    }

    // ── Access ────────────────────────────────────────────────────────────────

    /** Returns null if player data not loaded yet. */
    public PlayerData getData(UUID uuid) {
        return cache.get(uuid);
    }

    public PlayerData getData(Player player) {
        return getData(player.getUniqueId());
    }

    public boolean isLoaded(UUID uuid) {
        return cache.containsKey(uuid);
    }

    // ── Persistence ───────────────────────────────────────────────────────────

    /** Called by auto-save task (async thread). */
    public void saveAll() {
        for (PlayerData data : cache.values()) {
            plugin.getDatabaseManager().saveSync(data);
        }
    }

    public Collection<PlayerData> getAllLoaded() {
        return cache.values();
    }
}
