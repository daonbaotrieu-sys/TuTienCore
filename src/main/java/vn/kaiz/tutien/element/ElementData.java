package vn.kaiz.tutien.element;

import org.bukkit.Particle;
import org.bukkit.Sound;
import java.util.List;

public class ElementData {

    private final String id;
    private final String displayName;
    private final String color;
    private final Particle particle;
    private final Sound sound;
    private final List<String> description;

    // Passive attribute
    private final String attributeName;
    private final double damageReduction;
    private final double damageBonus;
    private final double defenseBonus;
    private final double speedBonus;
    private final double critChanceBonus;
    private final double regenPercent;
    private final int regenInterval;
    private final double igniteChance;
    private final int igniteDuration;
    private final boolean knockbackImmune;

    // Active skill
    private final String skillId;
    private final String skillName;
    private final int cooldown;
    private final double damage;
    private final double range;
    private final double radius;
    private final String activation;
    private final int slowDuration;
    private final int slowAmplifier;
    private final int burnDuration;
    private final int boltCount;
    private final int boltDelay;
    private final double knockbackStrength;
    private final int stunDuration;
    private final double coneAngle;

    public ElementData(String id, String displayName, String color, Particle particle, Sound sound,
                       List<String> description, String attributeName,
                       double damageReduction, double damageBonus, double defenseBonus,
                       double speedBonus, double critChanceBonus, double regenPercent, int regenInterval,
                       double igniteChance, int igniteDuration, boolean knockbackImmune,
                       String skillId, String skillName, int cooldown, double damage,
                       double range, double radius, String activation,
                       int slowDuration, int slowAmplifier, int burnDuration,
                       int boltCount, int boltDelay, double knockbackStrength,
                       int stunDuration, double coneAngle) {
        this.id = id;
        this.displayName = displayName;
        this.color = color;
        this.particle = particle;
        this.sound = sound;
        this.description = description;
        this.attributeName = attributeName;
        this.damageReduction = damageReduction;
        this.damageBonus = damageBonus;
        this.defenseBonus = defenseBonus;
        this.speedBonus = speedBonus;
        this.critChanceBonus = critChanceBonus;
        this.regenPercent = regenPercent;
        this.regenInterval = regenInterval;
        this.igniteChance = igniteChance;
        this.igniteDuration = igniteDuration;
        this.knockbackImmune = knockbackImmune;
        this.skillId = skillId;
        this.skillName = skillName;
        this.cooldown = cooldown;
        this.damage = damage;
        this.range = range;
        this.radius = radius;
        this.activation = activation;
        this.slowDuration = slowDuration;
        this.slowAmplifier = slowAmplifier;
        this.burnDuration = burnDuration;
        this.boltCount = boltCount;
        this.boltDelay = boltDelay;
        this.knockbackStrength = knockbackStrength;
        this.stunDuration = stunDuration;
        this.coneAngle = coneAngle;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public String getColor() { return color; }
    public Particle getParticle() { return particle; }
    public Sound getSound() { return sound; }
    public List<String> getDescription() { return description; }
    public String getAttributeName() { return attributeName; }
    public double getDamageReduction() { return damageReduction; }
    public double getDamageBonus() { return damageBonus; }
    public double getDefenseBonus() { return defenseBonus; }
    public double getSpeedBonus() { return speedBonus; }
    public double getCritChanceBonus() { return critChanceBonus; }
    public double getRegenPercent() { return regenPercent; }
    public int getRegenInterval() { return regenInterval; }
    public double getIgniteChance() { return igniteChance; }
    public int getIgniteDuration() { return igniteDuration; }
    public boolean isKnockbackImmune() { return knockbackImmune; }
    public String getSkillId() { return skillId; }
    public String getSkillName() { return skillName; }
    public int getCooldown() { return cooldown; }
    public double getDamage() { return damage; }
    public double getRange() { return range; }
    public double getRadius() { return radius; }
    public String getActivation() { return activation; }
    public int getSlowDuration() { return slowDuration; }
    public int getSlowAmplifier() { return slowAmplifier; }
    public int getBurnDuration() { return burnDuration; }
    public int getBoltCount() { return boltCount; }
    public int getBoltDelay() { return boltDelay; }
    public double getKnockbackStrength() { return knockbackStrength; }
    public int getStunDuration() { return stunDuration; }
    public double getConeAngle() { return coneAngle; }
}
