package vn.kaiz.tutien.manager;

import org.bukkit.configuration.file.FileConfiguration;
import vn.kaiz.tutien.TuTienCore;

import java.util.List;

public class ConfigManager {

    private final TuTienCore plugin;
    private FileConfiguration config;

    public ConfigManager(TuTienCore plugin) {
        this.plugin = plugin;
        this.config = plugin.getConfig();
    }

    public void reload() {
        plugin.reloadConfig();
        this.config = plugin.getConfig();
    }

    public int getAutoSaveInterval() {
        return config.getInt("auto-save-interval", 300);
    }

    public int getCultivationTickInterval() {
        return config.getInt("cultivation.tick-interval", 20);
    }

    public long getBaseGainPerTick() {
        return config.getLong("cultivation.base-gain-per-tick", 1);
    }

    public long getAutoFarmLimit() {
        return config.getLong("cultivation.auto-farm-limit", 60);
    }

    public int getBreakthroughCooldown() {
        return config.getInt("cultivation.breakthrough-cooldown", 300);
    }

    public boolean isParticlesEnabled() {
        return config.getBoolean("effects.particles", true);
    }

    public boolean isSoundsEnabled() {
        return config.getBoolean("effects.sounds", true);
    }

    public boolean isSkillDamageToPlayers() {
        return config.getBoolean("pvp.skill-damage-to-players", true);
    }

    public boolean isSkillDamageToMobs() {
        return config.getBoolean("pvp.skill-damage-to-mobs", true);
    }

    public List<String> getDisabledSkillWorlds() {
        return config.getStringList("pvp.disabled-worlds");
    }

    public boolean isElementCounterEnabled() {
        return config.getBoolean("elements.counter-system", true);
    }

    public String getPrefix() {
        return config.getString("prefix", "&8[&b&lTuTiên&8] &r");
    }
}
