package vn.kaiz.tutien.manager;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runs the tu-luyen meditation loop.
 * Each player who is cultivating gets a repeating task that adds tu vi
 * and enforces an anti-farm rate limit (tu vi per minute cap).
 */
public class CultivationManager {

    private final TuTienCore plugin;
    // uuid -> active task
    private final Map<UUID, BukkitTask> tasks = new ConcurrentHashMap<>();
    // uuid -> amount gained this minute (resets every 60s)
    private final Map<UUID, Long> minuteGain = new ConcurrentHashMap<>();
    // uuid -> bossbar
    private final Map<UUID, BossBar> bossBars = new ConcurrentHashMap<>();

    public CultivationManager(TuTienCore plugin) {
        this.plugin = plugin;
        // Reset per-minute counters every 60 seconds
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin,
                minuteGain::clear, 1200L, 1200L);
    }

    // ── Start / Stop ──────────────────────────────────────────────────────────

    public void startCultivation(Player player) {
        UUID uuid = player.getUniqueId();
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return;

        if (tasks.containsKey(uuid)) {
            plugin.getMessageManager().send(player, "cultivation.started");
            return; // already running
        }

        pd.setCultivating(true);
        showBossBar(player, pd);

        int tickInterval = plugin.getConfigManager().getCultivationTickInterval();
        long gainPerTick = plugin.getConfigManager().getBaseGainPerTick();

        // Apply race cultivation bonus
        double bonus = getRaceBonus(pd);

        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline()) { stopCultivation(uuid); return; }
            PlayerData data = plugin.getPlayerDataManager().getData(uuid);
            if (data == null || !data.isCultivating()) { stopCultivation(uuid); return; }

            if (data.isCultivationFull()) {
                plugin.getMessageManager().send(player, "cultivation.full");
                stopCultivation(uuid);
                return;
            }

            // Anti-farm throttle
            long limit = plugin.getConfigManager().getAutoFarmLimit();
            long gained = minuteGain.getOrDefault(uuid, 0L);
            if (gained >= limit) {
                plugin.getMessageManager().send(player, "cultivation.limit-reached");
                stopCultivation(uuid);
                return;
            }

            long toAdd = (long) (gainPerTick * (1 + bonus));
            long actual = data.addCultivation(toAdd);
            minuteGain.merge(uuid, actual, Long::sum);

            if (actual > 0) {
                updateBossBar(uuid, data);
            }
        }, 0L, tickInterval);

        tasks.put(uuid, task);
        plugin.getMessageManager().send(player, "cultivation.started");
    }

    public void stopCultivation(UUID uuid) {
        BukkitTask task = tasks.remove(uuid);
        if (task != null) task.cancel();

        PlayerData pd = plugin.getPlayerDataManager().getData(uuid);
        if (pd != null) pd.setCultivating(false);

        removeBossBar(uuid);

        Player player = Bukkit.getPlayer(uuid);
        if (player != null) plugin.getMessageManager().send(player, "cultivation.stopped");
    }

    public void stopCultivation(Player player) { stopCultivation(player.getUniqueId()); }

    public boolean isCultivating(UUID uuid) { return tasks.containsKey(uuid); }

    /** Add cultivation directly (admin command / reward). */
    public void addCultivation(Player player, long amount) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return;
        long actual = pd.addCultivation(amount);
        if (actual > 0) {
            plugin.getMessageManager().send(player, "cultivation.gained",
                    Map.of("amount", String.valueOf(actual)));
            updateBossBar(player.getUniqueId(), pd);
        }
    }

    // ── BossBar ───────────────────────────────────────────────────────────────

    private void showBossBar(Player player, PlayerData pd) {
        BossBar bar = Bukkit.createBossBar(buildBarTitle(pd), BarColor.BLUE, BarStyle.SEGMENTED_10);
        bar.setProgress(getProgress(pd));
        bar.addPlayer(player);
        bossBars.put(player.getUniqueId(), bar);
    }

    private void updateBossBar(UUID uuid, PlayerData pd) {
        BossBar bar = bossBars.get(uuid);
        if (bar == null) return;
        bar.setTitle(buildBarTitle(pd));
        bar.setProgress(getProgress(pd));
    }

    private void removeBossBar(UUID uuid) {
        BossBar bar = bossBars.remove(uuid);
        if (bar != null) bar.removeAll();
    }

    private String buildBarTitle(PlayerData pd) {
        var realm = plugin.getRealmManager().getById(pd.getRealmId());
        String realmName = realm != null ? realm.getDisplayName() : pd.getRealmId();
        return MessageManager.color(realmName + " §7| §bTu Vi: §f" + pd.getCultivation() + "§7/§f" + pd.getCultivationMax());
    }

    private double getProgress(PlayerData pd) {
        if (pd.getCultivationMax() <= 0) return 1.0;
        return Math.min(1.0, (double) pd.getCultivation() / pd.getCultivationMax());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private double getRaceBonus(PlayerData pd) {
        if (pd.getRaceId() == null) return 0;
        var race = plugin.getRaceManager().getById(pd.getRaceId());
        return race != null ? race.getCultivationBonus() : 0;
    }

    public void cleanup(UUID uuid) {
        BukkitTask task = tasks.remove(uuid);
        if (task != null) task.cancel();
        removeBossBar(uuid);
    }
}
