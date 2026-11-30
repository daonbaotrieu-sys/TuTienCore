package vn.kaiz.tutien.race;

import org.bukkit.Material;
import java.util.List;
import java.util.Map;

public class RaceData {

    private final String id;
    private final String displayName;
    private final String color;
    private final Material icon;
    private final List<String> description;

    // Thuộc tính cơ bản
    private final double maxHealth;
    private final double attackDamage;
    private final double defense;
    private final double movementSpeed;
    private final double critChance;
    private final double critDamage;
    private final double manaRegen;
    private final double cooldownReduction;

    // Nội tại (passive)
    private final String passiveId;
    private final String passiveName;
    private final String passiveDescription;
    private final double cultivationBonus;
    private final double damageBonusPassive;
    private final double dodgeChance;
    private final double dodgeHeal;
    private final double lifesteal;
    private final double elementSkillBonus;
    private final double buffBonus;
    private final double regenPercent;
    private final int    regenInterval;
    private final double damageReduction;
    private final double thornsChance;

    // Kỹ năng chủ động - lưu toàn bộ params dưới dạng Map
    private final Map<String, Object> activeSkillParams;

    public RaceData(String id, String displayName, String color, Material icon,
                    List<String> description,
                    double maxHealth, double attackDamage, double defense, double movementSpeed,
                    double critChance, double critDamage, double manaRegen, double cooldownReduction,
                    String passiveId, String passiveName, String passiveDescription,
                    double cultivationBonus, double damageBonusPassive, double dodgeChance,
                    double dodgeHeal, double lifesteal, double elementSkillBonus,
                    double buffBonus, double regenPercent, int regenInterval,
                    double damageReduction, double thornsChance,
                    Map<String, Object> activeSkillParams) {
        this.id = id;
        this.displayName = displayName;
        this.color = color;
        this.icon = icon;
        this.description = description;
        this.maxHealth = maxHealth;
        this.attackDamage = attackDamage;
        this.defense = defense;
        this.movementSpeed = movementSpeed;
        this.critChance = critChance;
        this.critDamage = critDamage;
        this.manaRegen = manaRegen;
        this.cooldownReduction = cooldownReduction;
        this.passiveId = passiveId;
        this.passiveName = passiveName;
        this.passiveDescription = passiveDescription;
        this.cultivationBonus = cultivationBonus;
        this.damageBonusPassive = damageBonusPassive;
        this.dodgeChance = dodgeChance;
        this.dodgeHeal = dodgeHeal;
        this.lifesteal = lifesteal;
        this.elementSkillBonus = elementSkillBonus;
        this.buffBonus = buffBonus;
        this.regenPercent = regenPercent;
        this.regenInterval = regenInterval;
        this.damageReduction = damageReduction;
        this.thornsChance = thornsChance;
        this.activeSkillParams = activeSkillParams != null ? activeSkillParams : Map.of();
    }

    // ── Active skill helper ───────────────────────────────────────────────────

    private double getDouble(String key, double def) {
        Object v = activeSkillParams.get(key);
        return v instanceof Number n ? n.doubleValue() : def;
    }

    private int getInt(String key, int def) {
        Object v = activeSkillParams.get(key);
        return v instanceof Number n ? n.intValue() : def;
    }

    public double getActiveParam(String key, double def) { return getDouble(key, def); }

    public String  getActiveSkillId()       { return (String) activeSkillParams.getOrDefault("id", null); }
    public String  getActiveSkillName()     { return (String) activeSkillParams.getOrDefault("name", "???"); }
    public String  getActiveSkillDesc()     { return (String) activeSkillParams.getOrDefault("description", ""); }
    public int     getActiveSkillCooldown() { return getInt("cooldown", 30); }

    // ── Getters ───────────────────────────────────────────────────────────────

    public String  getId()               { return id; }
    public String  getDisplayName()      { return displayName; }
    public String  getColor()            { return color; }
    public Material getIcon()            { return icon; }
    public List<String> getDescription() { return description; }
    public double  getMaxHealth()        { return maxHealth; }
    public double  getAttackDamage()     { return attackDamage; }
    public double  getDefense()          { return defense; }
    public double  getMovementSpeed()    { return movementSpeed; }
    public double  getCritChance()       { return critChance; }
    public double  getCritDamage()       { return critDamage; }
    public double  getManaRegen()        { return manaRegen; }
    public double  getCooldownReduction(){ return cooldownReduction; }
    public String  getPassiveId()        { return passiveId; }
    public String  getPassiveName()      { return passiveName; }
    public String  getPassiveDescription(){ return passiveDescription; }
    public double  getCultivationBonus() { return cultivationBonus; }
    public double  getDamageBonusPassive(){ return damageBonusPassive; }
    public double  getDodgeChance()      { return dodgeChance; }
    public double  getDodgeHeal()        { return dodgeHeal; }
    public double  getLifesteal()        { return lifesteal; }
    public double  getElementSkillBonus(){ return elementSkillBonus; }
    public double  getBuffBonus()        { return buffBonus; }
    public double  getRegenPercent()     { return regenPercent; }
    public int     getRegenInterval()    { return regenInterval; }
    public double  getDamageReduction()  { return damageReduction; }
    public double  getThornsChance()     { return thornsChance; }
}
