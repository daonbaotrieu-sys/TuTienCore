package vn.kaiz.tutien.manager;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;
import vn.kaiz.tutien.realm.RealmData;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Quản lý thử thách Thiên Lôi khi đột phá cảnh giới.
 * Cảnh giới càng cao → sét càng nhiều, sát thương càng lớn.
 * Vượt qua → đột phá thành công. Thất bại → toàn bộ tu vi tiêu tán.
 */
public class BreakthroughTrialManager {

    private final TuTienCore plugin;
    private final Map<UUID, BukkitTask> activeTasks = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> strikeTracker = new ConcurrentHashMap<>();

    public BreakthroughTrialManager(TuTienCore plugin) {
        this.plugin = plugin;
    }

    public boolean isInTrial(UUID uuid) {
        return activeTasks.containsKey(uuid);
    }

    public void cancelAll() {
        activeTasks.values().forEach(BukkitTask::cancel);
        activeTasks.clear();
        strikeTracker.clear();
    }

    /**
     * Bắt đầu thử thách Thiên Lôi Đột Phá.
     * Số sét = min(order, 7), sát thương mỗi sét = order * 2.5
     */
    public boolean startTrial(Player player, PlayerData pd, RealmData currentRealm) {
        UUID uuid = player.getUniqueId();
        if (activeTasks.containsKey(uuid)) return false;

        int totalStrikes = Math.min(currentRealm.getOrder(), 7);
        double damagePerStrike = currentRealm.getOrder() * 2.5;

        // Thông báo bắt đầu
        plugin.getMessageManager().sendList(player, "breakthrough.start",
                Map.of("strikes", String.valueOf(totalStrikes)));

        // Âm thanh uy nghiêm
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.8f, 0.5f);

        // Đóng băng nhân vật
        freezePlayer(player, totalStrikes * 60 + 80);

        strikeTracker.put(uuid, 0);
        scheduleNextStrike(player, pd, currentRealm, 0, totalStrikes, damagePerStrike, 40L);
        return true;
    }

    private void scheduleNextStrike(Player player, PlayerData pd, RealmData current,
                                    int strikeIndex, int totalStrikes, double dmg, long delayTicks) {
        UUID uuid = player.getUniqueId();

        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                fail(uuid, pd, null);
                return;
            }

            int strikeNum = strikeIndex + 1;
            strikeTracker.put(uuid, strikeNum);

            plugin.getMessageManager().send(player, "breakthrough.strike",
                    Map.of("current", String.valueOf(strikeNum), "total", String.valueOf(totalStrikes)));

            // Tạo sét đánh vào người chơi (ngẫu nhiên nhỏ quanh người chơi)
            Location loc = player.getLocation();
            int spread = current.getOrder() <= 3 ? 2 : 4;
            double ox = (Math.random() - 0.5) * spread;
            double oz = (Math.random() - 0.5) * spread;
            player.getWorld().strikeLightning(loc.clone().add(ox, 0, oz));

            // Gây sát thương sau hiệu ứng sét (10 ticks)
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) return;
                player.damage(dmg);

                // Kiểm tra sống sót sau 1 giây
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!player.isOnline() || player.isDead()) {
                        fail(uuid, pd, player);
                        return;
                    }
                    if (strikeNum >= totalStrikes) {
                        success(player, pd);
                    } else {
                        // Đợt tiếp theo sau 2 giây
                        scheduleNextStrike(player, pd, current, strikeNum, totalStrikes, dmg, 40L);
                    }
                }, 20L);
            }, 10L);

        }, delayTicks);

        activeTasks.put(uuid, task);
    }

    private void success(Player player, PlayerData pd) {
        UUID uuid = player.getUniqueId();
        activeTasks.remove(uuid);
        strikeTracker.remove(uuid);
        unfreezePlayer(player);

        plugin.getMessageManager().sendList(player, "breakthrough.success", Map.of());
        player.getWorld().strikeLightningEffect(player.getLocation());
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);

        // Thực hiện đột phá thực sự
        plugin.getRealmManager().completeBreakthrough(player, pd);
    }

    private void fail(UUID uuid, PlayerData pd, Player player) {
        activeTasks.remove(uuid);
        strikeTracker.remove(uuid);
        if (player != null && player.isOnline()) {
            unfreezePlayer(player);
            plugin.getMessageManager().sendList(player, "breakthrough.fail", Map.of());
            player.playSound(player.getLocation(), Sound.ENTITY_WITHER_DEATH, 1f, 0.7f);
        }
        // Toàn bộ tu vi tiêu tán
        pd.setCultivation(0);
    }

    private void freezePlayer(Player player, int ticks) {
        player.setWalkSpeed(0f);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 10, false, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 1, false, false, false));
    }

    private void unfreezePlayer(Player player) {
        player.setWalkSpeed(0.2f);
        player.removePotionEffect(PotionEffectType.SLOWNESS);
    }
}
