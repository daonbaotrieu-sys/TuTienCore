package vn.kaiz.tutien.manager;

import org.bukkit.entity.Player;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.skill.SkillExecutor;
import vn.kaiz.tutien.weapon.WeaponSkill;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Owns cooldown state and delegates execution to SkillExecutor.
 * Key format: "uuid:skillId"
 */
public class SkillManager {

    private final TuTienCore plugin;
    private final SkillExecutor executor;
    // Maps "uuid:skillId" -> System.currentTimeMillis() when last used
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();

    public SkillManager(TuTienCore plugin) {
        this.plugin = plugin;
        this.executor = new SkillExecutor(plugin);
    }

    public void reload() {
        // cooldowns intentionally not cleared on reload — keep runtime state
    }

    // ── Cooldown ──────────────────────────────────────────────────────────────

    private String key(UUID uuid, String skillId) { return uuid + ":" + skillId; }

    public boolean isOnCooldown(UUID uuid, WeaponSkill skill) {
        Long last = cooldowns.get(key(uuid, skill.getId()));
        if (last == null) return false;
        return System.currentTimeMillis() - last < skill.getCooldownSeconds() * 1000L;
    }

    public long getRemainingSeconds(UUID uuid, WeaponSkill skill) {
        Long last = cooldowns.get(key(uuid, skill.getId()));
        if (last == null) return 0;
        long elapsed = System.currentTimeMillis() - last;
        long remaining = skill.getCooldownSeconds() * 1000L - elapsed;
        return Math.max(0, remaining / 1000);
    }

    private void setCooldown(UUID uuid, WeaponSkill skill) {
        cooldowns.put(key(uuid, skill.getId()), System.currentTimeMillis());
    }

    public void clearCooldowns(UUID uuid) {
        cooldowns.keySet().removeIf(k -> k.startsWith(uuid.toString()));
    }

    // ── Activation ────────────────────────────────────────────────────────────

    /**
     * Try to activate a weapon skill.
     * @return false if blocked (cooldown, world, etc.)
     */
    public boolean tryActivate(Player player, WeaponSkill skill) {
        // World check
        if (plugin.getConfigManager().getDisabledSkillWorlds()
                .contains(player.getWorld().getName())) {
            plugin.getMessageManager().send(player, "skill.disabled-world");
            return false;
        }

        // Realm check
        var pd = plugin.getPlayerDataManager().getData(player);
        if (pd != null) {
            var weapon = getWeaponForSkill(skill);
            if (weapon != null) {
                var required = plugin.getRealmManager().getById(weapon.getRealmRequired());
                var current  = plugin.getRealmManager().getById(pd.getRealmId());
                if (required != null && current != null && current.getOrder() < required.getOrder()) {
                    plugin.getMessageManager().send(player, "skill.realm-required",
                            Map.of("realm", required.getDisplayName()));
                    return false;
                }
            }
        }

        // Cooldown check
        if (isOnCooldown(player.getUniqueId(), skill)) {
            plugin.getMessageManager().send(player, "skill.cooldown",
                    Map.of("time", String.valueOf(getRemainingSeconds(player.getUniqueId(), skill))));
            return false;
        }

        // Execute + stamp cooldown
        setCooldown(player.getUniqueId(), skill);
        executor.execute(player, skill);
        return true;
    }

    private vn.kaiz.tutien.weapon.WeaponData getWeaponForSkill(WeaponSkill skill) {
        for (var wd : plugin.getWeaponManager().getAllWeapons()) {
            for (var s : wd.getSkills()) {
                if (s.getId().equals(skill.getId())) return wd;
            }
        }
        return null;
    }
}
