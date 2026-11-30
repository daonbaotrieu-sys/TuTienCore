package vn.kaiz.tutien.skill;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;
import vn.kaiz.tutien.race.RaceData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Thực thi kỹ năng chủ động của từng huyết mạch.
 * Kích hoạt: Sneak + Phím F (đổi tay).
 */
public class RaceSkillExecutor {

    private final TuTienCore plugin;
    // Key: "uuid:raceId" -> thời điểm sử dụng lần cuối (ms)
    private final Map<String, Long> cooldowns = new HashMap<>();
    // Thạch Tộc: uuid -> lượng hấp thụ còn lại
    private final Map<UUID, Double> thachShield = new HashMap<>();

    public RaceSkillExecutor(TuTienCore plugin) {
        this.plugin = plugin;
    }

    // ── Cooldown ──────────────────────────────────────────────────────────────

    private String cdKey(UUID uuid, String raceId) { return uuid + ":" + raceId; }

    public boolean isOnCooldown(UUID uuid, String raceId, int cooldownSeconds) {
        Long last = cooldowns.get(cdKey(uuid, raceId));
        if (last == null) return false;
        return System.currentTimeMillis() - last < (long) cooldownSeconds * 1000;
    }

    public long getRemainingSeconds(UUID uuid, String raceId, int cooldownSeconds) {
        Long last = cooldowns.get(cdKey(uuid, raceId));
        if (last == null) return 0;
        return Math.max(0, (cooldownSeconds * 1000L - (System.currentTimeMillis() - last)) / 1000);
    }

    public void clearCooldowns(UUID uuid) {
        cooldowns.keySet().removeIf(k -> k.startsWith(uuid.toString()));
    }

    // ── Activation ────────────────────────────────────────────────────────────

    public void tryActivate(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null || pd.getRaceId() == null) {
            plugin.getMessageManager().send(player, "race-skill.no-race");
            return;
        }

        RaceData race = plugin.getRaceManager().getById(pd.getRaceId());
        if (race == null || race.getActiveSkillId() == null) return;

        String raceId = pd.getRaceId();
        int cooldown = race.getActiveSkillCooldown();

        if (isOnCooldown(player.getUniqueId(), raceId, cooldown)) {
            long rem = getRemainingSeconds(player.getUniqueId(), raceId, cooldown);
            plugin.getMessageManager().send(player, "race-skill.cooldown", Map.of("time", String.valueOf(rem)));
            return;
        }

        cooldowns.put(cdKey(player.getUniqueId(), raceId), System.currentTimeMillis());
        plugin.getMessageManager().send(player, "race-skill.activated",
                Map.of("skill", race.getActiveSkillName()));

        switch (raceId) {
            case "LONG_TOC"  -> activateLongHong(player, race);
            case "HO_TOC"    -> activateHoBlink(player, race);
            case "MA_TOC"    -> activateMaDomain(player, race);
            case "LINH_TOC"  -> activateLinhAbsorb(player, pd, race);
            case "KIEM_TOC"  -> activateKiemFlurry(player, race);
            case "THACH_TOC" -> activateThachShield(player, race);
            case "THIEN_TOC" -> activateThienBlessing(player, race);
        }
    }

    // ── Long Tộc: Long Hống ───────────────────────────────────────────────────
    // Rít lên tiếng rống rồng, làm chậm và đẩy lùi kẻ thù quanh 8 block.
    private void activateLongHong(Player player, RaceData race) {
        double radius = race.getActiveParam("radius", 8.0);
        int slowTicks = (int) (race.getActiveParam("slow-duration", 3) * 20);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 0.7f);
        player.getWorld().spawnParticle(Particle.DRAGON_BREATH,
                player.getLocation().add(0, 1, 0), 60, 1.0, 0.5, 1.0, 0.1);

        for (Entity e : player.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof LivingEntity le) || e == player) continue;
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slowTicks, 2, false, true, true));
            // Đẩy lùi
            Vector away = le.getLocation().toVector()
                    .subtract(player.getLocation().toVector()).normalize().multiply(1.8).setY(0.4);
            le.setVelocity(away);
        }
    }

    // ── Hồ Tộc: Linh Hồ Trốn Thoát ─────────────────────────────────────────
    // Dịch chuyển tức thời về phía nhìn 8 block + tàng hình 1.5 giây.
    private void activateHoBlink(Player player, RaceData race) {
        double distance = race.getActiveParam("distance", 8.0);
        int invisTicks = (int) race.getActiveParam("invisibility-duration", 30);

        // Tìm điểm đích an toàn
        Location safe = player.getLocation().clone();
        for (int i = 1; i <= (int) distance; i++) {
            Location check = player.getLocation().clone().add(
                    player.getLocation().getDirection().normalize().multiply(i));
            if (check.getBlock().isPassable() && check.clone().add(0, 1, 0).getBlock().isPassable()) {
                safe = check.add(0, 0.1, 0);
            } else break;
        }

        player.getWorld().spawnParticle(Particle.POOF, player.getLocation(), 20, 0.3, 0.3, 0.3, 0.05);
        safe.setYaw(player.getLocation().getYaw());
        safe.setPitch(player.getLocation().getPitch());
        player.teleport(safe);
        player.getWorld().spawnParticle(Particle.POOF, safe, 20, 0.3, 0.3, 0.3, 0.05);
        player.getWorld().playSound(safe, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.5f);

        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,
                invisTicks, 0, false, false, false));
    }

    // ── Ma Tộc: Ma Vực ───────────────────────────────────────────────────────
    // Tạo vùng ma khí bán kính 6 block trong 5 giây, gây sát thương và làm chậm.
    private void activateMaDomain(Player player, RaceData race) {
        double radius = race.getActiveParam("radius", 6.0);
        int durationTicks = (int) race.getActiveParam("duration", 100);
        double dmgPerTick = race.getActiveParam("damage-per-tick", 1.0);
        int slowAmp = (int) race.getActiveParam("slow-amplifier", 1);
        Location center = player.getLocation().clone();

        player.getWorld().playSound(center, Sound.ENTITY_WITHER_AMBIENT, 1f, 0.5f);
        player.getWorld().spawnParticle(Particle.SOUL, center.add(0, 0.5, 0), 40, radius * 0.5, 0.5, radius * 0.5, 0.05);

        new BukkitRunnable() {
            int elapsed = 0;
            @Override public void run() {
                if (elapsed >= durationTicks || !player.isOnline()) { cancel(); return; }
                // Hiệu ứng vòng Ma Vực
                for (double angle = 0; angle < 2 * Math.PI; angle += Math.PI / 10) {
                    double x = center.getX() + radius * Math.cos(angle);
                    double z = center.getZ() + radius * Math.sin(angle);
                    center.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME,
                            new Location(center.getWorld(), x, center.getY() + 0.3, z), 1, 0, 0, 0, 0);
                }
                // Gây sát thương & làm chậm mỗi 10 ticks
                if (elapsed % 10 == 0) {
                    for (Entity e : player.getNearbyEntities(radius, radius, radius)) {
                        if (!(e instanceof LivingEntity le) || e == player) continue;
                        le.damage(dmgPerTick, player);
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 15, slowAmp, false, true, false));
                    }
                }
                elapsed++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ── Linh Tộc: Hấp Thu Linh Khí ──────────────────────────────────────────
    // Hấp thu linh khí xung quanh, nhận tu vi và hồi phục máu.
    private void activateLinhAbsorb(Player player, PlayerData pd, RaceData race) {
        long cultGain = (long) race.getActiveParam("cultivation-gain", 500);
        double healPct = race.getActiveParam("heal-percent", 0.20);

        plugin.getCultivationManager().addCultivation(player, cultGain);

        double maxHp = player.getAttribute(Attribute.MAX_HEALTH).getValue();
        player.setHealth(Math.min(maxHp, player.getHealth() + maxHp * healPct));

        player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING,
                player.getLocation().add(0, 1, 0), 60, 0.5, 1.0, 0.5, 0.1);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);
    }

    // ── Kiếm Tộc: Vạn Kiếm Quy Tông ─────────────────────────────────────────
    // Tung ra nhiều kiếm khí, mỗi kiếm khí gây sát thương nhân theo hệ số.
    private void activateKiemFlurry(Player player, RaceData race) {
        int count = (int) race.getActiveParam("projectile-count", 5);
        double dmgMult = race.getActiveParam("damage-multiplier", 1.5);
        double baseDmg = player.getAttribute(Attribute.ATTACK_DAMAGE) != null
                ? player.getAttribute(Attribute.ATTACK_DAMAGE).getValue() : 2.0;
        final double arrowDmg = baseDmg * dmgMult;

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 1.5f);
        player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 1, 0), 20, 0.3, 0.3, 0.3, 0.1);

        for (int i = 0; i < count; i++) {
            final int idx = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) return;
                Vector spread = player.getLocation().getDirection()
                        .add(new Vector((Math.random() - 0.5) * 0.08,
                                (Math.random() - 0.5) * 0.08,
                                (Math.random() - 0.5) * 0.08));
                Arrow arrow = player.getWorld().spawnArrow(
                        player.getEyeLocation(), spread, 1.8f, 1f);
                arrow.setShooter(player);
                arrow.setDamage(arrowDmg);
                arrow.setPickupStatus(Arrow.PickupStatus.DISALLOWED);
                arrow.setCritical(true);
            }, (long) idx * 4L);
        }
    }

    // ── Thạch Tộc: Thạch Trận Phòng Thủ ─────────────────────────────────────
    // Tạo khiên đá hấp thụ sát thương nhận vào trong thời gian nhất định.
    private void activateThachShield(Player player, RaceData race) {
        UUID uuid = player.getUniqueId();
        double maxAbsorb = race.getActiveParam("max-absorb", 100.0);
        int durationTicks = (int) race.getActiveParam("duration", 160);

        thachShield.put(uuid, maxAbsorb);

        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, durationTicks, 1,
                false, true, true));
        player.getWorld().spawnParticle(Particle.BLOCK,
                player.getLocation().add(0, 1, 0), 80, 0.5, 1.0, 0.5, Material.STONE.createBlockData());
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_STONE_PLACE, 1f, 0.5f);

        // Tự hết sau thời gian
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            thachShield.remove(uuid);
            if (player.isOnline()) player.removePotionEffect(PotionEffectType.RESISTANCE);
        }, durationTicks);
    }

    // ── Thiên Tộc: Thiên Phước Hộ Thể ───────────────────────────────────────
    // Nhận tốc độ, sức mạnh và hồi phục trong thời gian nhất định.
    private void activateThienBlessing(Player player, RaceData race) {
        int durationTicks = (int) race.getActiveParam("duration", 200);
        int speedAmp = (int) race.getActiveParam("speed-amplifier", 1);
        int strAmp   = (int) race.getActiveParam("strength-amplifier", 0);
        double healPct = race.getActiveParam("heal-percent", 0.15);

        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, durationTicks,
                speedAmp, false, true, true));
        if (strAmp >= 0) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, durationTicks,
                    strAmp, false, true, true));
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, durationTicks,
                1, false, true, true));

        double maxHp = player.getAttribute(Attribute.MAX_HEALTH).getValue();
        player.setHealth(Math.min(maxHp, player.getHealth() + maxHp * healPct));

        player.getWorld().spawnParticle(Particle.END_ROD,
                player.getLocation().add(0, 1, 0), 60, 0.5, 1.0, 0.5, 0.05);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.5f);
    }

    // ── Thạch Tộc shield state ────────────────────────────────────────────────

    public boolean hasShield(UUID uuid) {
        Double val = thachShield.get(uuid);
        return val != null && val > 0;
    }

    public double getShieldRemaining(UUID uuid) {
        return thachShield.getOrDefault(uuid, 0.0);
    }

    /** Hấp thụ một lượng sát thương vào khiên. Trả về sát thương còn lại sau khiên. */
    public double absorbDamage(UUID uuid, double damage, double absorbPercent) {
        if (!hasShield(uuid)) return damage;
        double toAbsorb = damage * absorbPercent;
        double current  = thachShield.get(uuid);
        double absorbed = Math.min(toAbsorb, current);
        thachShield.put(uuid, current - absorbed);
        if (thachShield.get(uuid) <= 0) thachShield.remove(uuid);
        return damage - absorbed;
    }
}
