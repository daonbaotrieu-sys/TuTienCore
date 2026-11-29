package vn.kaiz.tutien.player;

import java.util.UUID;

/**
 * Holds all persistent data for one player.
 * Loaded async on join, written back async on quit/auto-save.
 */
public class PlayerData {

    private final UUID uuid;
    private String name;

    // Core progression
    private String realmId;       // e.g. "LUYEN_KHI"
    private long cultivation;     // current tu vi
    private long cultivationMax;  // current realm cap
    private boolean ascended;     // has passed tribulation into Immortal tier

    // Identity choices
    private String raceId;        // e.g. "NHAN_TOC"
    private String elementId;     // e.g. "HOA"

    // Flags
    private boolean cultivating;              // actively meditating
    private long lastCultivationTime;         // ms - for anti-farm throttle
    private long lastBreakthroughTime;        // ms - breakthrough cooldown
    private boolean inTribulation;

    public PlayerData(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
        this.realmId = "LUYEN_KHI";
        this.cultivation = 0L;
        this.cultivationMax = 10000L;
        this.ascended = false;
        this.raceId = null;
        this.elementId = null;
        this.cultivating = false;
        this.lastCultivationTime = 0L;
        this.lastBreakthroughTime = 0L;
        this.inTribulation = false;
    }

    // ── Getters / Setters ─────────────────────────────────────────────────────

    public UUID getUuid() { return uuid; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRealmId() { return realmId; }
    public void setRealmId(String realmId) { this.realmId = realmId; }

    public long getCultivation() { return cultivation; }
    public void setCultivation(long cultivation) { this.cultivation = Math.max(0, cultivation); }

    public long getCultivationMax() { return cultivationMax; }
    public void setCultivationMax(long cultivationMax) { this.cultivationMax = cultivationMax; }

    public boolean isAscended() { return ascended; }
    public void setAscended(boolean ascended) { this.ascended = ascended; }

    public String getRaceId() { return raceId; }
    public void setRaceId(String raceId) { this.raceId = raceId; }

    public String getElementId() { return elementId; }
    public void setElementId(String elementId) { this.elementId = elementId; }

    public boolean isCultivating() { return cultivating; }
    public void setCultivating(boolean cultivating) { this.cultivating = cultivating; }

    public long getLastCultivationTime() { return lastCultivationTime; }
    public void setLastCultivationTime(long t) { this.lastCultivationTime = t; }

    public long getLastBreakthroughTime() { return lastBreakthroughTime; }
    public void setLastBreakthroughTime(long t) { this.lastBreakthroughTime = t; }

    public boolean isInTribulation() { return inTribulation; }
    public void setInTribulation(boolean inTribulation) { this.inTribulation = inTribulation; }

    /** Add cultivation, capped at max. Returns actual amount added. */
    public long addCultivation(long amount) {
        long before = this.cultivation;
        this.cultivation = Math.min(this.cultivation + amount, this.cultivationMax);
        return this.cultivation - before;
    }

    public boolean isCultivationFull() {
        return this.cultivation >= this.cultivationMax;
    }
}
