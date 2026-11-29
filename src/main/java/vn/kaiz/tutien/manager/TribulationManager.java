package vn.kaiz.tutien.manager;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;
import vn.kaiz.tutien.realm.RealmData;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TribulationManager {

    private final TuTienCore plugin;
    // uuid -> active task (the inter-wave scheduler)
    private final Map<UUID, BukkitTask> activeTasks = new ConcurrentHashMap<>();
    // uuid -> current wave
    private final Map<UUID, Integer> waveTracker = new ConcurrentHashMap<>();

    public TribulationManager(TuTienCore plugin) {
        this.plugin = plugin;
    }

    public void cancelAll() {
        activeTasks.values().forEach(BukkitTask::cancel);
        activeTasks.clear();
        waveTracker.clear();
    }

    // ── Start ─────────────────────────────────────────────────────────────────

    public boolean startTribulation(Player player) {
        UUID uuid = player.getUniqueId();
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return false;

        if (activeTasks.containsKey(uuid)) {
            plugin.getMessageManager().send(player, "tribulation.already-active");
            return false;
        }

        // Check realm is DO_KIEP
        RealmData realm = plugin.getRealmManager().getById(pd.getRealmId());
        if (realm == null || !realm.isTribulationEnabled()) {
            plugin.getMessageManager().send(player, "tribulation.not-ready");
            return false;
        }

        // Check cultivation full
        if (!pd.isCultivationFull()) {
            plugin.getMessageManager().send(player, "tribulation.not-ready");
            return false;
        }

        pd.setInTribulation(true);
        waveTracker.put(uuid, 0);

        // Announce
        plugin.getMessageManager().sendList(player, "tribulation.start",
                Map.of("waves", String.valueOf(realm.getTribulationWaves())));
        player.getWorld().getPlayers().forEach(p ->
                plugin.getMessageManager().send(p, "tribulation.broadcast",
                        Map.of("player", player.getName())));

        scheduleNextWave(player, pd, realm, 0);
        return true;
    }

    private void scheduleNextWave(Player player, PlayerData pd, RealmData realm, int waveIndex) {
        UUID uuid = player.getUniqueId();
        long delayTicks = waveIndex == 0 ? 60L : realm.getTribulationWaveDelay() * 20L;

        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                fail(uuid, pd, realm, "Offline");
                return;
            }

            int wave = waveIndex + 1;
            waveTracker.put(uuid, wave);

            plugin.getMessageManager().send(player, "tribulation.wave-start",
                    Map.of("wave", String.valueOf(wave), "total", String.valueOf(realm.getTribulationWaves())));

            // Calculate this wave's damage
            double damage = realm.getTribulationBaseDamage()
                    * Math.pow(realm.getTribulationDamageMultiplier(), wave - 1);

            // Strike lightning and deal damage
            int bolts = realm.getTribulationLightningPerWave();
            for (int b = 0; b < bolts; b++) {
                double offsetX = (Math.random() - 0.5) * 4;
                double offsetZ = (Math.random() - 0.5) * 4;
                Location strikeAt = player.getLocation().clone().add(offsetX, 0, offsetZ);

                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!player.isOnline()) return;
                    player.getWorld().strikeLightning(strikeAt);
                }, (long) b * 10);
            }

            // Apply damage after lightning visual
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) return;

                // Player can mitigate with armor — deal as actual damage
                player.damage(damage);

                // Check if player survived
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!player.isOnline() || player.isDead()) {
                        fail(uuid, pd, realm, "Tử vong");
                        return;
                    }

                    plugin.getMessageManager().send(player, "tribulation.wave-complete",
                            Map.of("wave", String.valueOf(wave)));

                    if (wave >= realm.getTribulationWaves()) {
                        // All waves done — success
                        success(player, pd, realm);
                    } else {
                        // Schedule next wave
                        scheduleNextWave(player, pd, realm, wave);
                    }
                }, 20L);
            }, (long) bolts * 10 + 10);

        }, delayTicks);

        activeTasks.put(uuid, task);
    }

    private void success(Player player, PlayerData pd, RealmData realm) {
        UUID uuid = player.getUniqueId();
        activeTasks.remove(uuid);
        waveTracker.remove(uuid);
        pd.setInTribulation(false);
        pd.setAscended(true);

        // Reward cultivation
        pd.addCultivation(realm.getTribulationSuccessReward());

        // Effects
        player.getWorld().strikeLightningEffect(player.getLocation());
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);

        plugin.getMessageManager().sendList(player, "tribulation.success", Map.of());
        player.getWorld().getPlayers().forEach(p ->
                plugin.getMessageManager().send(p, "tribulation.broadcast-success",
                        Map.of("player", player.getName())));

        // Now allow breakthrough to immortal tier — trigger it
        plugin.getRealmManager().doBreakthrough(player, pd);
    }

    private void fail(UUID uuid, PlayerData pd, RealmData realm, String reason) {
        activeTasks.remove(uuid);
        waveTracker.remove(uuid);
        pd.setInTribulation(false);

        // Apply penalty
        Player player = Bukkit.getPlayer(uuid);
        if (player == null) return;

        switch (realm.getTribulationFailPenalty()) {
            case "CULTIVATION_LOSS" -> {
                long penalty = pd.getCultivation() / 2;
                pd.setCultivation(pd.getCultivation() - penalty);
            }
            case "DEATH" -> player.setHealth(0);
            default -> {} // NONE
        }

        plugin.getMessageManager().send(player, "tribulation.failed",
                Map.of("penalty", reason));
    }

    public boolean isInTribulation(UUID uuid) { return activeTasks.containsKey(uuid); }

    public int getCurrentWave(UUID uuid) { return waveTracker.getOrDefault(uuid, 0); }
}
