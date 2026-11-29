package vn.kaiz.tutien.skill;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import vn.kaiz.tutien.manager.MessageManager;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.weapon.WeaponSkill;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Executes the mechanical effects of weapon skills.
 * All damage dealt here triggers EntityDamageByEntityEvent which allows
 * protection plugins and event cancellation to still work.
 */
public class SkillExecutor {

    private final TuTienCore plugin;

    public SkillExecutor(TuTienCore plugin) {
        this.plugin = plugin;
    }

    public void execute(Player caster, WeaponSkill skill) {
        switch (skill.getId()) {
            case "KIEM_KHI_CHUNG_THIEN"  -> fireBeam(caster, skill, false);
            case "HOA_TRAM"               -> fireArc(caster, skill);
            case "LOI_DINH_LIEN_KICH"    -> chainLightning(caster, skill);
            case "THUY_NGUYET_TRAM"      -> fireWave(caster, skill);
            case "DIA_CHAN_HONG_BA"       -> groundSmash(caster, skill);
            case "LONG_SONG_TRAM"         -> fireBeamDouble(caster, skill);
            case "SONG_LONG_TRIEU_HOAN"  -> auraTask(caster, skill);
            case "THIEN_TIEN_VU"          -> rainArrows(caster, skill);
            case "MA_HON_PHAN_THAN"       -> spawnShadows(caster, skill);
            case "VAN_MA_QUY_THE"         -> drainArea(caster, skill);
            case "TIEN_PHAP_AP_CHE"       -> gravityPull(caster, skill);
            case "THIEN_DIA_NHAT_KIEM"   -> fireBeam(caster, skill, true);
            case "KIET_THE_CHEM"          -> burstExplosion(caster, skill);
            default -> plugin.getLogger().warning("Unknown skill ID: " + skill.getId());
        }
    }

    // ── Mechanics ─────────────────────────────────────────────────────────────

    /** Narrow forward projectile, optionally piercing. */
    private void fireBeam(Player caster, WeaponSkill skill, boolean piercing) {
        Location start = caster.getEyeLocation();
        Vector dir = start.getDirection().normalize();
        double range = skill.getRange();
        double damage = skill.getDamage();

        playEffects(caster.getLocation(), skill);

        // Step along the beam
        new org.bukkit.scheduler.BukkitRunnable() {
            double dist = 0;
            final List<Entity> hit = new ArrayList<>();
            @Override public void run() {
                if (dist >= range) { cancel(); return; }
                Location pos = start.clone().add(dir.clone().multiply(dist));
                // Particles every 0.5 blocks
                if (dist % 0.5 < 0.3 && plugin.getConfigManager().isParticlesEnabled()) {
                    pos.getWorld().spawnParticle(skill.getParticle(), pos, 3, 0.1, 0.1, 0.1, 0);
                }
                // Check nearby entities
                for (Entity e : pos.getWorld().getNearbyEntities(pos, 0.8, 0.8, 0.8)) {
                    if (e == caster || hit.contains(e)) continue;
                    if (!(e instanceof LivingEntity le)) continue;
                    hit.add(e);
                    applyDamage(caster, le, damage);
                    if (skill.getBurnDuration() > 0) le.setFireTicks(skill.getBurnDuration());
                    if (skill.getSlowDuration() > 0)
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                                skill.getSlowDuration(), skill.getSlowAmplifier()));
                    if (!piercing) { cancel(); return; }
                }
                dist += 0.5;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Wide arc slash (Hỏa Trảm style). */
    private void fireArc(Player caster, WeaponSkill skill) {
        Location loc = caster.getLocation();
        Vector forward = loc.getDirection().clone().setY(0).normalize();
        double range = skill.getRange() > 0 ? skill.getRange() : 8.0;
        double halfAngle = skill.getSpreadAngle() > 0 ? skill.getSpreadAngle() : 45.0;

        playEffects(loc, skill);

        for (Entity e : loc.getWorld().getNearbyEntities(loc, range, 3, range)) {
            if (e == caster || !(e instanceof LivingEntity le)) continue;
            Vector toEntity = e.getLocation().toVector().subtract(loc.toVector()).setY(0);
            if (toEntity.lengthSquared() == 0) continue;
            double angle = Math.toDegrees(forward.angle(toEntity.normalize()));
            if (angle <= halfAngle) {
                applyDamage(caster, le, skill.getDamage());
                if (skill.getBurnDuration() > 0) le.setFireTicks(skill.getBurnDuration());
                spawnParticles(e.getLocation(), skill, 10);
            }
        }
    }

    /** Chain lightning — jumps between nearest targets. */
    private void chainLightning(Player caster, WeaponSkill skill) {
        playEffects(caster.getLocation(), skill);
        List<LivingEntity> chain = new ArrayList<>();
        chain.add(null); // placeholder for caster-position

        // Find nearest target first
        LivingEntity first = null;
        double closest = skill.getRange() * skill.getRange();
        for (Entity e : caster.getNearbyEntities(skill.getRange(), skill.getRange(), skill.getRange())) {
            if (!(e instanceof LivingEntity le) || e == caster) continue;
            double d = e.getLocation().distanceSquared(caster.getLocation());
            if (d < closest) { closest = d; first = le; }
        }
        if (first == null) return;
        chain.add(first);

        // Build chain
        for (int i = 1; i < skill.getChainTargets(); i++) {
            LivingEntity prev = chain.get(chain.size() - 1);
            LivingEntity next = null;
            double minD = skill.getRange() > 0 ? skill.getRange() * skill.getRange() : 64;
            for (Entity e : prev.getNearbyEntities(skill.getRange(), skill.getRange(), skill.getRange())) {
                if (!(e instanceof LivingEntity le) || chain.contains(le) || le == caster) continue;
                double d = e.getLocation().distanceSquared(prev.getLocation());
                if (d < minD) { minD = d; next = le; }
            }
            if (next == null) break;
            chain.add(next);
        }

        double dmg = skill.getDamage();
        for (int i = 1; i < chain.size(); i++) {
            LivingEntity target = chain.get(i);
            int delay = (i - 1) * 5; // 5 tick gap between jumps
            final double thisDmg = dmg;
            new org.bukkit.scheduler.BukkitRunnable() {
                @Override public void run() {
                    if (!target.isValid()) return;
                    target.getWorld().strikeLightningEffect(target.getLocation());
                    applyDamage(caster, target, thisDmg);
                    if (skill.getStunDuration() > 0)
                        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                                skill.getStunDuration(), 10));
                }
            }.runTaskLater(plugin, delay);
            dmg *= 0.7; // falloff
        }
    }

    /** Horizontal wave (Thủy Nguyệt). */
    private void fireWave(Player caster, WeaponSkill skill) {
        Location start = caster.getLocation().add(0, 1, 0);
        Vector dir = start.getDirection().clone().setY(0).normalize();
        double halfWidth = skill.getRadius() > 0 ? skill.getRadius() / 2.0 : 3.0;
        double range = skill.getRange();

        playEffects(caster.getLocation(), skill);

        new org.bukkit.scheduler.BukkitRunnable() {
            double dist = 0;
            final List<Entity> hit = new ArrayList<>();
            @Override public void run() {
                if (dist >= range) { cancel(); return; }
                Location pos = start.clone().add(dir.clone().multiply(dist));
                spawnParticles(pos, skill, 5);
                // Check a swath
                for (Entity e : pos.getWorld().getNearbyEntities(pos, halfWidth, 2, halfWidth)) {
                    if (e == caster || hit.contains(e) || !(e instanceof LivingEntity le)) continue;
                    hit.add(e);
                    applyDamage(caster, le, skill.getDamage());
                    if (skill.getSlowDuration() > 0)
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                                skill.getSlowDuration(), skill.getSlowAmplifier()));
                }
                dist += 1.0;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Ground smash AoE (Địa Chấn). */
    private void groundSmash(Player caster, WeaponSkill skill) {
        Location loc = caster.getLocation();
        double radius = skill.getRadius() > 0 ? skill.getRadius() : 7.0;
        playEffects(loc, skill);

        // Ring of particles
        if (plugin.getConfigManager().isParticlesEnabled()) {
            for (double angle = 0; angle < 360; angle += 10) {
                double rad = Math.toRadians(angle);
                Location p = loc.clone().add(Math.cos(rad) * radius, 0.1, Math.sin(rad) * radius);
                loc.getWorld().spawnParticle(skill.getParticle(), p, 5, 0, 0, 0, 0,
                        new org.bukkit.block.data.BlockData[]{
                                Material.DIRT.createBlockData()});
            }
        }

        for (Entity e : loc.getWorld().getNearbyEntities(loc, radius, 3, radius)) {
            if (e == caster || !(e instanceof LivingEntity le)) continue;
            applyDamage(caster, le, skill.getDamage());
            Vector kb = e.getLocation().toVector().subtract(loc.toVector()).setY(0.5).normalize()
                    .multiply(skill.getKnockback() > 0 ? skill.getKnockback() : 2.5);
            e.setVelocity(kb);
            if (skill.getStunDuration() > 0)
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                        skill.getStunDuration(), 5));
        }
    }

    /** Two beams at an angle. */
    private void fireBeamDouble(Player caster, WeaponSkill skill) {
        double spread = skill.getSpreadAngle() > 0 ? skill.getSpreadAngle() : 20.0;
        Location eye = caster.getEyeLocation();
        Vector dir = eye.getDirection();
        Vector left  = dir.clone().rotateAroundY(Math.toRadians(spread / 2));
        Vector right = dir.clone().rotateAroundY(Math.toRadians(-spread / 2));

        // Fire two beams via a minimal adapter
        WeaponSkill fake1 = new WeaponSkill.Builder(skill.getId(), skill.getName())
                .damage(skill.getDamage()).range(skill.getRange())
                .particle(skill.getParticle(), skill.getParticleCount()).sound(skill.getSound())
                .build();
        // redirect caster eye-loc direction
        Location eyeL = eye.clone(); eyeL.setDirection(left);
        Location eyeR = eye.clone(); eyeR.setDirection(right);

        playEffects(caster.getLocation(), skill);
        fireBeamFromLoc(caster, eyeL, skill);
        fireBeamFromLoc(caster, eyeR, skill);
    }

    private void fireBeamFromLoc(Player caster, Location start, WeaponSkill skill) {
        Vector dir = start.getDirection().normalize();
        new org.bukkit.scheduler.BukkitRunnable() {
            double dist = 0;
            final List<Entity> hit = new ArrayList<>();
            @Override public void run() {
                if (dist >= skill.getRange()) { cancel(); return; }
                Location pos = start.clone().add(dir.clone().multiply(dist));
                spawnParticles(pos, skill, 2);
                for (Entity e : pos.getWorld().getNearbyEntities(pos, 0.8, 0.8, 0.8)) {
                    if (e == caster || hit.contains(e) || !(e instanceof LivingEntity le)) continue;
                    hit.add(e);
                    applyDamage(caster, le, skill.getDamage());
                }
                dist += 0.5;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Rotating aura that damages nearby enemies. */
    private void auraTask(Player caster, WeaponSkill skill) {
        int duration = skill.getBurnDuration() > 0 ? skill.getBurnDuration() : 100;
        playEffects(caster.getLocation(), skill);

        new org.bukkit.scheduler.BukkitRunnable() {
            int ticks = 0;
            @Override public void run() {
                if (ticks >= duration || !caster.isOnline()) { cancel(); return; }
                Location loc = caster.getLocation();
                double radius = skill.getRadius() > 0 ? skill.getRadius() : 4.0;
                // Particle ring
                if (ticks % 4 == 0 && plugin.getConfigManager().isParticlesEnabled()) {
                    for (double a = 0; a < 360; a += 30) {
                        double rad = Math.toRadians(a + ticks * 5);
                        loc.getWorld().spawnParticle(skill.getParticle(),
                                loc.clone().add(Math.cos(rad) * radius, 1, Math.sin(rad) * radius),
                                1, 0, 0, 0, 0);
                    }
                }
                if (ticks % 10 == 0) {
                    for (Entity e : loc.getWorld().getNearbyEntities(loc, radius, radius, radius)) {
                        if (e == caster || !(e instanceof LivingEntity le)) continue;
                        applyDamage(caster, le, skill.getDamage());
                    }
                }
                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Rain arrows from above. */
    private void rainArrows(Player caster, WeaponSkill skill) {
        int count = skill.getProjectileCount() > 0 ? skill.getProjectileCount() : 7;
        Location target = caster.getTargetBlockExact(30) != null
                ? caster.getTargetBlockExact(30).getLocation().add(0.5, 1, 0.5)
                : caster.getLocation().add(caster.getLocation().getDirection().multiply(10));

        playEffects(caster.getLocation(), skill);

        double spread = skill.getSpreadAngle() > 0 ? skill.getSpreadAngle() : 4.0;
        for (int i = 0; i < count; i++) {
            double offsetX = (Math.random() - 0.5) * spread;
            double offsetZ = (Math.random() - 0.5) * spread;
            Location from = target.clone().add(offsetX, 15, offsetZ);
            new org.bukkit.scheduler.BukkitRunnable() {
                @Override public void run() {
                    Arrow arrow = from.getWorld().spawnArrow(from, new Vector(0, -1, 0), 2.0f, 0f);
                    arrow.setShooter(caster);
                    arrow.setDamage(skill.getDamage());
                }
            }.runTaskLater(plugin, i * 2L);
        }
    }

    /** Spawn armorstand "shadows" that attack nearby mobs. */
    private void spawnShadows(Player caster, WeaponSkill skill) {
        int count = skill.getChainTargets() > 0 ? skill.getChainTargets() : 3;
        int duration = skill.getSlowDuration() > 0 ? skill.getSlowDuration() : 200;
        playEffects(caster.getLocation(), skill);

        for (int i = 0; i < count; i++) {
            double angle = (360.0 / count) * i;
            double rad = Math.toRadians(angle);
            Location shadowLoc = caster.getLocation().clone()
                    .add(Math.cos(rad) * 2, 0, Math.sin(rad) * 2);
            shadowLoc.setYaw(caster.getLocation().getYaw());

            // Using phantom as a visual stand-in for "shadow"
            Phantom shadow = (Phantom) caster.getWorld().spawnEntity(shadowLoc, EntityType.PHANTOM);
            shadow.setSize(0);
            shadow.setCustomName(MessageManager.color("&8Ảnh Phân Thân"));
            shadow.setCustomNameVisible(true);
            shadow.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, duration + 20, 0, false, false));

            new org.bukkit.scheduler.BukkitRunnable() {
                int ticks = 0;
                @Override public void run() {
                    if (ticks >= duration || !shadow.isValid() || !caster.isOnline()) {
                        shadow.remove(); cancel(); return;
                    }
                    if (ticks % 10 == 0) {
                        // Attack nearby enemies
                        shadow.getNearbyEntities(5, 5, 5).stream()
                                .filter(e -> e instanceof LivingEntity le && le != caster && !(e instanceof Phantom))
                                .limit(1)
                                .forEach(e -> applyDamage(caster, (LivingEntity) e, skill.getDamage()));
                        spawnParticles(shadow.getLocation(), skill, 5);
                    }
                    ticks++;
                }
            }.runTaskTimer(plugin, 0L, 1L);
        }
    }

    /** Drain health from all entities in radius. */
    private void drainArea(Player caster, WeaponSkill skill) {
        double radius = skill.getRadius() > 0 ? skill.getRadius() : 10.0;
        double totalHeal = 0;
        playEffects(caster.getLocation(), skill);

        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof LivingEntity le) || e == caster) continue;
            applyDamage(caster, le, skill.getDamage());
            totalHeal += skill.getDamage() * (skill.getDamageMultiplier() > 0 ? skill.getDamageMultiplier() : 0.5);
            spawnParticles(e.getLocation(), skill, 10);
        }
        // Heal caster
        double maxHp = caster.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).getValue();
        caster.setHealth(Math.min(maxHp, caster.getHealth() + totalHeal));
    }

    /** Pull nearby entities to caster. */
    private void gravityPull(Player caster, WeaponSkill skill) {
        double radius = skill.getRadius() > 0 ? skill.getRadius() : 6.0;
        playEffects(caster.getLocation(), skill);

        int duration = skill.getStunDuration() > 0 ? skill.getStunDuration() : 60;

        new org.bukkit.scheduler.BukkitRunnable() {
            int ticks = 0;
            @Override public void run() {
                if (ticks >= duration) { cancel(); return; }
                Location center = caster.getLocation();
                for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
                    if (!(e instanceof LivingEntity le) || e == caster) continue;
                    Vector pull = center.toVector().subtract(e.getLocation().toVector())
                            .normalize().multiply(0.3);
                    e.setVelocity(pull);
                }
                spawnParticles(center, skill, 3);
                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 1L);

        // Burst at end
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override public void run() {
                if (!caster.isOnline()) return;
                for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
                    if (!(e instanceof LivingEntity le) || e == caster) continue;
                    applyDamage(caster, le, skill.getDamage());
                }
            }
        }.runTaskLater(plugin, duration);
    }

    /** Massive AoE burst at cost of HP. */
    private void burstExplosion(Player caster, WeaponSkill skill) {
        // Cost HP
        double costFraction = skill.getCostHpPercent() > 0 ? skill.getCostHpPercent() : 0.20;
        double cost = caster.getHealth() * costFraction;
        double afterCost = caster.getHealth() - cost;
        if (afterCost < 0.5) afterCost = 0.5; // don't kill caster
        caster.setHealth(afterCost);

        playEffects(caster.getLocation(), skill);
        Location loc = caster.getLocation();
        double radius = skill.getRadius() > 0 ? skill.getRadius() : 10.0;

        for (Entity e : loc.getWorld().getNearbyEntities(loc, radius, radius, radius)) {
            if (!(e instanceof LivingEntity le) || e == caster) continue;
            applyDamage(caster, le, skill.getDamage());
        }

        // Visual explosion
        if (plugin.getConfigManager().isParticlesEnabled()) {
            loc.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, loc, 3);
            for (double r = 1; r <= radius; r += 1.5) {
                for (double a = 0; a < 360; a += 20) {
                    double rad = Math.toRadians(a);
                    loc.getWorld().spawnParticle(Particle.FLAME,
                            loc.clone().add(Math.cos(rad) * r, 0.5, Math.sin(rad) * r),
                            2, 0.1, 0.1, 0.1, 0);
                }
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void applyDamage(Player caster, LivingEntity target, double damage) {
        target.damage(damage, caster);
    }

    private void playEffects(Location loc, WeaponSkill skill) {
        if (plugin.getConfigManager().isSoundsEnabled()) {
            loc.getWorld().playSound(loc, skill.getSound(), 1.0f, 1.0f);
        }
        spawnParticles(loc, skill, skill.getParticleCount());
    }

    private void spawnParticles(Location loc, WeaponSkill skill, int count) {
        if (plugin.getConfigManager().isParticlesEnabled()) {
            try {
                loc.getWorld().spawnParticle(skill.getParticle(), loc, count, 0.3, 0.3, 0.3, 0.05);
            } catch (Exception ignored) {
                // Some particles need extra data — silently skip
            }
        }
    }
}
