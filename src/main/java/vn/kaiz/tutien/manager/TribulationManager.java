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
    private final Map<UUID, BukkitTask> activeTasks = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> waveTracker   = new ConcurrentHashMap<>();

    public TribulationManager(TuTienCore plugin) {
        this.plugin = plugin;
    }

    public void cancelAll() {
        activeTasks.values().forEach(BukkitTask::cancel);
        activeTasks.clear();
        waveTracker.clear();
    }

    public boolean startTribulation(Player player) {
        UUID uuid = player.getUniqueId();
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return false;

        if (activeTasks.containsKey(uuid)) {
            plugin.getMessageManager().send(player, "tribulation.already-active");
            return false;
        }

        RealmData realm = plugin.getRealmManager().getById(pd.getRealmId());
        if (realm == null || !realm.isTribulationEnabled()) {
            plugin.getMessageManager().send(player, "tribulation.not-ready");
            return false;
        }

        if (!pd.isCultivationFull()) {
            plugin.getMessageManager().send(player, "tribulation.not-ready");
            return false;
        }

        pd.setInTribulation(true);
        waveTracker.put(uuid, 0);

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
            if (!player.isOnline()) { fail(uuid, pd, realm, "Ngoại tuyến"); return; }

            int wave = waveIndex + 1;
            waveTracker.put(uuid, wave);

            plugin.getMessageManager().send(player, "tribulation.wave-start",
                    Map.of("wave", String.valueOf(wave), "total", String.valueOf(realm.getTribulationWaves())));

            double damage = realm.getTribulationBaseDamage()
                    * Math.pow(realm.getTribulationDamageMultiplier(), wave - 1);

            int bolts = realm.getTribulationLightningPerWave();
            for (int b = 0; b < bolts; b++) {
                double ox = (Math.random() - 0.5) * 4;
                double oz = (Math.random() - 0.5) * 4;
                Location strikeAt = player.getLocation().clone().add(ox, 0, oz);
                Bukkit.getScheduler().runTaskLater(plugin,
                        () -> { if (player.isOnline()) player.getWorld().strikeLightning(strikeAt); },
                        (long) b * 10);
            }

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) return;
                player.damage(damage);

                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!player.isOnline() || player.isDead()) {
                        fail(uuid, pd, realm, "Tử vong");
                        return;
                    }
                    plugin.getMessageManager().send(player, "tribulation.wave-complete",
                            Map.of("wave", String.valueOf(wave)));

                    if (wave >= realm.getTribulationWaves()) {
                        success(player, pd, realm);
                    } else {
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

        pd.addCultivation(realm.getTribulationSuccessReward());

        player.getWorld().strikeLightningEffect(player.getLocation());
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);

        plugin.getMessageManager().sendList(player, "tribulation.success", Map.of());
        player.getWorld().getPlayers().forEach(p ->
                plugin.getMessageManager().send(p, "tribulation.broadcast-success",
                        Map.of("player", player.getName())));

        // Gọi completeBreakthrough thay vì doBreakthrough để tránh kích hoạt thêm thử thách
        plugin.getRealmManager().completeBreakthrough(player, pd);
    }

    private void fail(UUID uuid, PlayerData pd, RealmData realm, String reason) {
        activeTasks.remove(uuid);
        waveTracker.remove(uuid);
        pd.setInTribulation(false);

        Player player = org.bukkit.Bukkit.getPlayer(uuid);
        if (player == null) return;

        switch (realm.getTribulationFailPenalty()) {
            case "CULTIVATION_LOSS" -> {
                long penalty = pd.getCultivation() / 2;
                pd.setCultivation(pd.getCultivation() - penalty);
            }
            case "DEATH" -> player.setHealth(0);
        }

        plugin.getMessageManager().send(player, "tribulation.failed",
                Map.of("penalty", reason));
    }

    public boolean isInTribulation(UUID uuid) { return activeTasks.containsKey(uuid); }
    public int getCurrentWave(UUID uuid) { return waveTracker.getOrDefault(uuid, 0); }
}
