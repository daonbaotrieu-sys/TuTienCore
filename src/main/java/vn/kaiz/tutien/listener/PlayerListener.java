package vn.kaiz.tutien.listener;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;
import vn.kaiz.tutien.race.RaceData;
import vn.kaiz.tutien.skill.RaceSkillExecutor;

import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerListener implements Listener {

    private final TuTienCore plugin;
    private final Random rng = new Random();

    // Kiếm Tộc: đếm số đòn đánh để kích hoạt bảo kích
    private final Map<UUID, Integer> knifeHits = new ConcurrentHashMap<>();

    public PlayerListener(TuTienCore plugin) {
        this.plugin = plugin;

        // Thiên Tộc: hồi máu thụ động mỗi regenInterval ticks
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                PlayerData pd = plugin.getPlayerDataManager().getData(p);
                if (pd == null || pd.getRaceId() == null) continue;

                RaceData race = plugin.getRaceManager().getById(pd.getRaceId());
                if (race == null || race.getRegenPercent() <= 0) continue;

                int interval = race.getRegenInterval(); // ticks, mặc định 100
                // Chạy mỗi 20 ticks, nên chỉ hồi khi đúng interval
                // Dùng scheduler riêng per-player để đơn giản
                double maxHp = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                double heal  = maxHp * race.getRegenPercent();
                p.setHealth(Math.min(maxHp, p.getHealth() + heal));
            }
        }, 100L, 100L); // Chạy mỗi 5 giây, race tự cấu hình regenPercent
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getPlayerDataManager().loadPlayer(player.getUniqueId(), player.getName());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.getCultivationManager().cleanup(player.getUniqueId());
        plugin.getSkillManager().clearCooldowns(player.getUniqueId());
        plugin.getRaceSkillExecutor().clearCooldowns(player.getUniqueId());
        knifeHits.remove(player.getUniqueId());
        plugin.getPlayerDataManager().unloadPlayer(player.getUniqueId());
    }

    /**
     * Phím F (đổi tay) + Sneak → kích hoạt kỹ năng huyết mạch.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!player.isSneaking()) return;
        event.setCancelled(true);
        plugin.getRaceSkillExecutor().tryActivate(player);
    }

    /**
     * Xử lý chiến đấu:
     * - Kiếm Tộc: bảo kích mỗi đòn thứ 5
     * - Ma Tộc: lifesteal
     * - Thạch Tộc: khiên hấp thụ sát thương
     * - Long Tộc: giảm sát thương khi HP thấp
     * - Hồ Tộc: né tránh
     * - Thorns
     * - Element damage/reduction/counter
     * - Realm defense
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Player attacker = null, victim = null;
        if (event.getDamager() instanceof Player p) attacker = p;
        if (event.getEntity()  instanceof Player p) victim   = p;

        if (attacker != null) handleAttackerPassives(event, attacker);
        if (victim   != null) handleVictimPassives(event, victim, attacker);
    }

    // ── Người tấn công ────────────────────────────────────────────────────────

    private void handleAttackerPassives(EntityDamageByEntityEvent event, Player attacker) {
        PlayerData pd = plugin.getPlayerDataManager().getData(attacker);
        if (pd == null) return;

        double dmg = event.getDamage();

        // Huyết mạch
        if (pd.getRaceId() != null) {
            RaceData race = plugin.getRaceManager().getById(pd.getRaceId());
            if (race != null) {
                // Thưởng sát thương chung
                if (race.getDamageBonusPassive() > 0) dmg *= (1 + race.getDamageBonusPassive());

                // Kiếm Tộc: bảo kích mỗi đòn thứ 5
                if ("KIEM_TOC".equals(pd.getRaceId())) {
                    int hits = knifeHits.merge(attacker.getUniqueId(), 1, Integer::sum);
                    if (hits >= 5) {
                        knifeHits.put(attacker.getUniqueId(), 0);
                        double critMult = race.getCritDamage() > 0 ? race.getCritDamage() : 2.0;
                        dmg *= critMult;
                        attacker.getWorld().spawnParticle(
                                org.bukkit.Particle.ENCHANTED_HIT,
                                event.getEntity().getLocation().add(0, 1, 0),
                                20, 0.3, 0.3, 0.3, 0.1);
                    }
                }
            }
        }

        // Nguyên tố: thưởng sát thương & khắc chế
        if (pd.getElementId() != null) {
            var elem = plugin.getElementManager().getById(pd.getElementId());
            if (elem != null) {
                if (elem.getDamageBonus() > 0) dmg *= (1 + elem.getDamageBonus());

                if (event.getEntity() instanceof Player victimPlayer) {
                    PlayerData vPd = plugin.getPlayerDataManager().getData(victimPlayer);
                    if (vPd != null && vPd.getElementId() != null) {
                        double counter = plugin.getElementManager()
                                .getCounterMultiplier(pd.getElementId(), vPd.getElementId());
                        dmg *= counter;
                    }
                }

                // Hỏa: có cơ hội đốt cháy
                if (elem.getIgniteChance() > 0 && rng.nextDouble() < elem.getIgniteChance()
                        && event.getEntity() instanceof org.bukkit.entity.LivingEntity le) {
                    le.setFireTicks(elem.getIgniteDuration());
                }
            }
        }

        event.setDamage(dmg);

        // Lifesteal (delayed 1 tick để lấy sát thương thực)
        if (pd.getRaceId() != null) {
            RaceData race = plugin.getRaceManager().getById(pd.getRaceId());
            if (race != null && race.getLifesteal() > 0) {
                final double healAmt = event.getDamage() * race.getLifesteal();
                new BukkitRunnable() {
                    @Override public void run() {
                        if (!attacker.isOnline()) return;
                        double max = attacker.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                        attacker.setHealth(Math.min(max, attacker.getHealth() + healAmt));
                    }
                }.runTaskLater(plugin, 1L);
            }
        }
    }

    // ── Người bị đánh ────────────────────────────────────────────────────────

    private void handleVictimPassives(EntityDamageByEntityEvent event, Player victim, Player attacker) {
        PlayerData pd = plugin.getPlayerDataManager().getData(victim);
        if (pd == null) return;

        double dmg = event.getDamage();

        // Thạch Tộc: khiên hấp thụ 50% sát thương
        RaceSkillExecutor rse = plugin.getRaceSkillExecutor();
        if (rse.hasShield(victim.getUniqueId())) {
            dmg = rse.absorbDamage(victim.getUniqueId(), dmg, 0.5);
            victim.getWorld().spawnParticle(org.bukkit.Particle.BLOCK,
                    victim.getLocation().add(0, 1, 0), 10, 0.3, 0.3, 0.3,
                    org.bukkit.Material.STONE.createBlockData());
        }

        // Miễn nhiễm knockback (Thổ element)
        if (pd.getElementId() != null) {
            var elem = plugin.getElementManager().getById(pd.getElementId());
            if (elem != null && elem.isKnockbackImmune()) {
                new BukkitRunnable() {
                    @Override public void run() {
                        if (victim.isOnline())
                            victim.setVelocity(victim.getVelocity().setX(0).setZ(0));
                    }
                }.runTaskLater(plugin, 1L);
            }
        }

        // Huyết mạch: giảm sát thương, Long Tộc phòng thủ khi HP thấp, Thorns, Hồ Tộc né tránh
        if (pd.getRaceId() != null) {
            RaceData race = plugin.getRaceManager().getById(pd.getRaceId());
            if (race != null) {
                // Giảm sát thương chung
                if (race.getDamageReduction() > 0) dmg *= (1 - race.getDamageReduction());

                // Long Tộc: phòng thủ +10% khi HP < 30%
                double maxHp = victim.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                if (victim.getHealth() / maxHp < 0.30 && "LONG_TOC".equals(pd.getRaceId())) {
                    dmg *= 0.90;
                }

                // Thorns
                if (attacker != null && race.getThornsChance() > 0
                        && rng.nextDouble() < race.getThornsChance()) {
                    final double thornsDmg = dmg * 0.5;
                    final Player att = attacker;
                    new BukkitRunnable() {
                        @Override public void run() { att.damage(thornsDmg, victim); }
                    }.runTaskLater(plugin, 1L);
                }

                // Hồ Tộc: né tránh
                if (race.getDodgeChance() > 0 && rng.nextDouble() < race.getDodgeChance()) {
                    event.setCancelled(true);
                    if (race.getDodgeHeal() > 0) {
                        double heal = maxHp * race.getDodgeHeal();
                        victim.setHealth(Math.min(maxHp, victim.getHealth() + heal));
                    }
                    victim.getWorld().spawnParticle(org.bukkit.Particle.POOF,
                            victim.getLocation().add(0, 1, 0), 10, 0.3, 0.3, 0.3, 0.05);
                    return;
                }
            }
        }

        // Nguyên tố: giảm sát thương
        if (pd.getElementId() != null) {
            var elem = plugin.getElementManager().getById(pd.getElementId());
            if (elem != null && elem.getDamageReduction() > 0)
                dmg *= (1 - elem.getDamageReduction());
        }

        // Cảnh giới: giảm sát thương (defense bonus)
        var realm = plugin.getRealmManager().getById(pd.getRealmId());
        if (realm != null && realm.getDefenseBonus() > 0) {
            dmg *= (1 - Math.min(0.90, realm.getDefenseBonus()));
        }

        event.setDamage(Math.max(0, dmg));
    }
}
