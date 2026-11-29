package vn.kaiz.tutien.realm;

public class RealmData {

    public enum Tier { MORTAL, MIDDLE, UPPER, IMMORTAL }

    private final String id;
    private final String displayName;
    private final Tier tier;
    private final int order;
    private final String description;
    private final long cultivationRequired;
    private final long cultivationMax;

    // Attribute bonuses
    private final double maxHealthBonus;
    private final double attackDamageBonus;
    private final double defenseBonus;
    private final double movementSpeedBonus;

    // Breakthrough
    private final long cultivationNeeded;
    private final boolean requiresTribulation;
    private final String realmTitle;

    // Tribulation (only for DO_KIEP)
    private final boolean tribulationEnabled;
    private final int tribulationWaves;
    private final double tribulationBaseDamage;
    private final double tribulationDamageMultiplier;
    private final int tribulationWaveDelay;
    private final int tribulationLightningPerWave;
    private final long tribulationSuccessReward;
    private final String tribulationFailPenalty;

    public RealmData(String id, String displayName, Tier tier, int order, String description,
                     long cultivationRequired, long cultivationMax,
                     double maxHealthBonus, double attackDamageBonus, double defenseBonus, double movementSpeedBonus,
                     long cultivationNeeded, boolean requiresTribulation, String realmTitle,
                     boolean tribulationEnabled, int tribulationWaves, double tribulationBaseDamage,
                     double tribulationDamageMultiplier, int tribulationWaveDelay, int tribulationLightningPerWave,
                     long tribulationSuccessReward, String tribulationFailPenalty) {
        this.id = id;
        this.displayName = displayName;
        this.tier = tier;
        this.order = order;
        this.description = description;
        this.cultivationRequired = cultivationRequired;
        this.cultivationMax = cultivationMax;
        this.maxHealthBonus = maxHealthBonus;
        this.attackDamageBonus = attackDamageBonus;
        this.defenseBonus = defenseBonus;
        this.movementSpeedBonus = movementSpeedBonus;
        this.cultivationNeeded = cultivationNeeded;
        this.requiresTribulation = requiresTribulation;
        this.realmTitle = realmTitle;
        this.tribulationEnabled = tribulationEnabled;
        this.tribulationWaves = tribulationWaves;
        this.tribulationBaseDamage = tribulationBaseDamage;
        this.tribulationDamageMultiplier = tribulationDamageMultiplier;
        this.tribulationWaveDelay = tribulationWaveDelay;
        this.tribulationLightningPerWave = tribulationLightningPerWave;
        this.tribulationSuccessReward = tribulationSuccessReward;
        this.tribulationFailPenalty = tribulationFailPenalty;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public Tier getTier() { return tier; }
    public int getOrder() { return order; }
    public String getDescription() { return description; }
    public long getCultivationRequired() { return cultivationRequired; }
    public long getCultivationMax() { return cultivationMax; }
    public double getMaxHealthBonus() { return maxHealthBonus; }
    public double getAttackDamageBonus() { return attackDamageBonus; }
    public double getDefenseBonus() { return defenseBonus; }
    public double getMovementSpeedBonus() { return movementSpeedBonus; }
    public long getCultivationNeeded() { return cultivationNeeded; }
    public boolean isRequiresTribulation() { return requiresTribulation; }
    public String getRealmTitle() { return realmTitle; }
    public boolean isTribulationEnabled() { return tribulationEnabled; }
    public int getTribulationWaves() { return tribulationWaves; }
    public double getTribulationBaseDamage() { return tribulationBaseDamage; }
    public double getTribulationDamageMultiplier() { return tribulationDamageMultiplier; }
    public int getTribulationWaveDelay() { return tribulationWaveDelay; }
    public int getTribulationLightningPerWave() { return tribulationLightningPerWave; }
    public long getTribulationSuccessReward() { return tribulationSuccessReward; }
    public String getTribulationFailPenalty() { return tribulationFailPenalty; }
}
