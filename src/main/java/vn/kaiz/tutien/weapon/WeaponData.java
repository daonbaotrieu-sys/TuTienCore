package vn.kaiz.tutien.weapon;

import org.bukkit.Material;
import java.util.List;

public class WeaponData {

    private final String id;
    private final String displayName;
    private final Material material;
    private final String rarity;
    private final List<String> lore;
    private final double baseDamage;
    private final double attackDamageBonus;
    private final double attackSpeedBonus;
    private final String realmRequired;
    private final List<WeaponSkill> skills;

    public WeaponData(String id, String displayName, Material material, String rarity,
                      List<String> lore, double baseDamage, double attackDamageBonus,
                      double attackSpeedBonus, String realmRequired, List<WeaponSkill> skills) {
        this.id = id;
        this.displayName = displayName;
        this.material = material;
        this.rarity = rarity;
        this.lore = lore;
        this.baseDamage = baseDamage;
        this.attackDamageBonus = attackDamageBonus;
        this.attackSpeedBonus = attackSpeedBonus;
        this.realmRequired = realmRequired;
        this.skills = skills;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public Material getMaterial() { return material; }
    public String getRarity() { return rarity; }
    public List<String> getLore() { return lore; }
    public double getBaseDamage() { return baseDamage; }
    public double getAttackDamageBonus() { return attackDamageBonus; }
    public double getAttackSpeedBonus() { return attackSpeedBonus; }
    public String getRealmRequired() { return realmRequired; }
    public List<WeaponSkill> getSkills() { return skills; }

    /** Convenience: get first skill, or null. */
    public WeaponSkill getPrimarySkill() {
        return skills.isEmpty() ? null : skills.get(0);
    }

    /** Get skill by activation. */
    public WeaponSkill getSkillByActivation(String activation) {
        for (WeaponSkill s : skills) {
            if (s.getActivation().equalsIgnoreCase(activation)) return s;
        }
        return null;
    }
}
