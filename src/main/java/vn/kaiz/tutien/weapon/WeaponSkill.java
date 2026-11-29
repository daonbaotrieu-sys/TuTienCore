package vn.kaiz.tutien.weapon;

import org.bukkit.Particle;
import org.bukkit.Sound;

public class WeaponSkill {

    private final String id;
    private final String name;
    private final int cooldownSeconds;
    private final String activation;  // RIGHT_CLICK, SHIFT_RIGHT_CLICK
    private final double damage;
    private final double range;
    private final double radius;
    private final Particle particle;
    private final int particleCount;
    private final Sound sound;
    // Extra fields used by specific skills
    private final int chainTargets;
    private final double damageMultiplier;
    private final int burnDuration;
    private final int slowDuration;
    private final int slowAmplifier;
    private final int stunDuration;
    private final double knockback;
    private final boolean piercing;
    private final int projectileCount;
    private final double spreadAngle;
    private final double costHpPercent;

    private WeaponSkill(Builder b) {
        this.id = b.id;
        this.name = b.name;
        this.cooldownSeconds = b.cooldownSeconds;
        this.activation = b.activation;
        this.damage = b.damage;
        this.range = b.range;
        this.radius = b.radius;
        this.particle = b.particle;
        this.particleCount = b.particleCount;
        this.sound = b.sound;
        this.chainTargets = b.chainTargets;
        this.damageMultiplier = b.damageMultiplier;
        this.burnDuration = b.burnDuration;
        this.slowDuration = b.slowDuration;
        this.slowAmplifier = b.slowAmplifier;
        this.stunDuration = b.stunDuration;
        this.knockback = b.knockback;
        this.piercing = b.piercing;
        this.projectileCount = b.projectileCount;
        this.spreadAngle = b.spreadAngle;
        this.costHpPercent = b.costHpPercent;
    }

    // Getters
    public String getId() { return id; }
    public String getName() { return name; }
    public int getCooldownSeconds() { return cooldownSeconds; }
    public String getActivation() { return activation; }
    public double getDamage() { return damage; }
    public double getRange() { return range; }
    public double getRadius() { return radius; }
    public Particle getParticle() { return particle; }
    public int getParticleCount() { return particleCount; }
    public Sound getSound() { return sound; }
    public int getChainTargets() { return chainTargets; }
    public double getDamageMultiplier() { return damageMultiplier; }
    public int getBurnDuration() { return burnDuration; }
    public int getSlowDuration() { return slowDuration; }
    public int getSlowAmplifier() { return slowAmplifier; }
    public int getStunDuration() { return stunDuration; }
    public double getKnockback() { return knockback; }
    public boolean isPiercing() { return piercing; }
    public int getProjectileCount() { return projectileCount; }
    public double getSpreadAngle() { return spreadAngle; }
    public double getCostHpPercent() { return costHpPercent; }

    // Builder
    public static class Builder {
        private String id, name, activation = "RIGHT_CLICK";
        private int cooldownSeconds = 10, particleCount = 20, chainTargets = 1;
        private int burnDuration, slowDuration, slowAmplifier, stunDuration;
        private int projectileCount = 1;
        private double damage, range = 10, radius, knockback, damageMultiplier = 1.0;
        private double spreadAngle, costHpPercent;
        private boolean piercing;
        private Particle particle = Particle.CRIT;
        private Sound sound = Sound.ENTITY_PLAYER_ATTACK_SWEEP;

        public Builder(String id, String name) { this.id = id; this.name = name; }
        public Builder cooldown(int v) { cooldownSeconds = v; return this; }
        public Builder activation(String v) { activation = v; return this; }
        public Builder damage(double v) { damage = v; return this; }
        public Builder range(double v) { range = v; return this; }
        public Builder radius(double v) { radius = v; return this; }
        public Builder particle(Particle v, int count) { particle = v; particleCount = count; return this; }
        public Builder sound(Sound v) { sound = v; return this; }
        public Builder chain(int targets) { chainTargets = targets; return this; }
        public Builder damageMultiplier(double v) { damageMultiplier = v; return this; }
        public Builder burn(int ticks) { burnDuration = ticks; return this; }
        public Builder slow(int ticks, int amp) { slowDuration = ticks; slowAmplifier = amp; return this; }
        public Builder stun(int ticks) { stunDuration = ticks; return this; }
        public Builder knockback(double v) { knockback = v; return this; }
        public Builder piercing(boolean v) { piercing = v; return this; }
        public Builder projectiles(int count, double spread) { projectileCount = count; spreadAngle = spread; return this; }
        public Builder costHp(double percent) { costHpPercent = percent; return this; }
        public WeaponSkill build() { return new WeaponSkill(this); }
    }
}
