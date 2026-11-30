package vn.kaiz.tutien.manager;

import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;
import vn.kaiz.tutien.race.RaceData;

import java.io.File;
import java.util.*;

public class RaceManager {

    private static final String MODIFIER_NAME = "tutiencore_race_bonus";
    private final TuTienCore plugin;
    private final Map<String, RaceData> races = new LinkedHashMap<>();

    public RaceManager(TuTienCore plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        races.clear();
        File file = new File(plugin.getDataFolder(), "races.yml");
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = cfg.getConfigurationSection("races");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            ConfigurationSection s = section.getConfigurationSection(id);
            if (s == null) continue;
            try {
                races.put(id, parseRace(id, s));
            } catch (Exception e) {
                plugin.getLogger().warning("Lỗi tải huyết mạch '" + id + "': " + e.getMessage());
            }
        }
        plugin.getLogger().info("Đã tải " + races.size() + " huyết mạch.");
    }

    private RaceData parseRace(String id, ConfigurationSection s) {
        String displayName = MessageManager.color(s.getString("display-name", id));
        String color = s.getString("color", "WHITE");
        Material icon = parseMaterial(s.getString("icon", "STONE"));
        List<String> desc = s.getStringList("description").stream()
                .map(MessageManager::color).toList();

        ConfigurationSection attr = s.getConfigurationSection("attributes");
        double hp    = attr != null ? attr.getDouble("max-health") : 0;
        double atk   = attr != null ? attr.getDouble("attack-damage") : 0;
        double def   = attr != null ? attr.getDouble("defense") : 0;
        double spd   = attr != null ? attr.getDouble("movement-speed") : 0;
        double crit  = attr != null ? attr.getDouble("crit-chance") : 0;
        double critD = attr != null ? attr.getDouble("crit-damage") : 0;
        double mana  = attr != null ? attr.getDouble("mana-regen") : 1;
        double cdr   = attr != null ? attr.getDouble("cooldown-reduction") : 0;

        ConfigurationSection pas = s.getConfigurationSection("passive");
        String passiveId   = pas != null ? pas.getString("id", "") : "";
        String passiveName = pas != null ? MessageManager.color(pas.getString("name", "")) : "";
        String passiveDesc = pas != null ? MessageManager.color(pas.getString("description", "")) : "";
        double cultBonus   = pas != null ? pas.getDouble("cultivation-bonus") : 0;
        double dmgBonus    = pas != null ? pas.getDouble("damage-bonus") : 0;
        double dodge       = pas != null ? pas.getDouble("dodge-chance") : 0;
        double dodgeHeal   = pas != null ? pas.getDouble("dodge-heal") : 0;
        double lifesteal   = pas != null ? pas.getDouble("lifesteal") : 0;
        double elemBonus   = pas != null ? pas.getDouble("element-skill-bonus") : 0;
        double buffBonus   = pas != null ? pas.getDouble("buff-bonus") : 0;
        double regenPct    = pas != null ? pas.getDouble("regen-percent") : 0;
        int regenInterval  = pas != null ? pas.getInt("regen-interval", 100) : 100;
        double dmgReduc    = pas != null ? pas.getDouble("damage-reduction") : 0;
        double thorns      = pas != null ? pas.getDouble("thorns-chance") : 0;

        // Tải toàn bộ tham số kỹ năng chủ động vào Map
        Map<String, Object> activeParams = new HashMap<>();
        ConfigurationSection act = s.getConfigurationSection("active-skill");
        if (act != null) {
            for (String key : act.getKeys(false)) {
                activeParams.put(key, act.get(key));
            }
        }

        return new RaceData(id, displayName, color, icon, desc,
                hp, atk, def, spd, crit, critD, mana, cdr,
                passiveId, passiveName, passiveDesc,
                cultBonus, dmgBonus, dodge, dodgeHeal, lifesteal, elemBonus,
                buffBonus, regenPct, regenInterval, dmgReduc, thorns,
                activeParams);
    }

    // ── Áp dụng thuộc tính ───────────────────────────────────────────────────

    public void applyRaceAttributes(Player player, PlayerData data) {
        removeRaceModifiers(player);
        if (data.getRaceId() == null) return;
        RaceData race = getById(data.getRaceId());
        if (race == null) return;
        addModifier(player, Attribute.MAX_HEALTH,     race.getMaxHealth(),     AttributeModifier.Operation.ADD_NUMBER);
        addModifier(player, Attribute.ATTACK_DAMAGE,  race.getAttackDamage(),  AttributeModifier.Operation.ADD_NUMBER);
        addModifier(player, Attribute.MOVEMENT_SPEED, race.getMovementSpeed(), AttributeModifier.Operation.ADD_NUMBER);
    }

    @SuppressWarnings("deprecation")
    private void addModifier(Player player, Attribute attr, double value, AttributeModifier.Operation op) {
        if (value == 0) return;
        var attribute = player.getAttribute(attr);
        if (attribute == null) return;
        attribute.getModifiers().stream()
                .filter(m -> MODIFIER_NAME.equals(m.getName()))
                .toList().forEach(attribute::removeModifier);
        attribute.addModifier(new AttributeModifier(MODIFIER_NAME, value, op));
    }

    private void removeRaceModifiers(Player player) {
        for (Attribute attr : new Attribute[]{Attribute.MAX_HEALTH, Attribute.ATTACK_DAMAGE, Attribute.MOVEMENT_SPEED}) {
            var attribute = player.getAttribute(attr);
            if (attribute == null) continue;
            attribute.getModifiers().stream()
                    .filter(m -> MODIFIER_NAME.equals(m.getName()))
                    .toList().forEach(attribute::removeModifier);
        }
    }

    // ── Truy vấn ─────────────────────────────────────────────────────────────

    public RaceData getById(String id) { return id != null ? races.get(id) : null; }
    public Collection<RaceData> getAll() { return Collections.unmodifiableCollection(races.values()); }

    private Material parseMaterial(String name) {
        try { return Material.valueOf(name.toUpperCase()); }
        catch (Exception e) { return Material.STONE; }
    }
}
