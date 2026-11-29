package vn.kaiz.tutien.manager;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.weapon.WeaponData;
import vn.kaiz.tutien.weapon.WeaponSkill;

import java.io.File;
import java.util.*;

public class WeaponManager {

    public static final String PDC_KEY = "weapon_id";

    private final TuTienCore plugin;
    private final NamespacedKey weaponKey;
    private final Map<String, WeaponData> weapons = new LinkedHashMap<>();

    public WeaponManager(TuTienCore plugin) {
        this.plugin = plugin;
        this.weaponKey = new NamespacedKey(plugin, PDC_KEY);
        reload();
    }

    public void reload() {
        weapons.clear();
        File file = new File(plugin.getDataFolder(), "weapons.yml");
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = cfg.getConfigurationSection("weapons");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            ConfigurationSection s = section.getConfigurationSection(id);
            if (s == null) continue;
            try {
                WeaponData wd = parseWeapon(id, s);
                weapons.put(id, wd);
            } catch (Exception e) {
                plugin.getLogger().warning("Lỗi load vũ khí '" + id + "': " + e.getMessage());
            }
        }
        plugin.getLogger().info("Đã load " + weapons.size() + " vũ khí.");
    }

    private WeaponData parseWeapon(String id, ConfigurationSection s) {
        String displayName = MessageManager.color(s.getString("display-name", id));
        Material mat = Material.getMaterial(s.getString("material", "IRON_SWORD").toUpperCase());
        if (mat == null) mat = Material.IRON_SWORD;
        String rarity = s.getString("rarity", "PHAM_PHAM");
        List<String> rawLore = s.getStringList("lore");
        List<String> lore = rawLore.stream().map(MessageManager::color).toList();
        double baseDamage = s.getDouble("base-damage", 5.0);

        ConfigurationSection attr = s.getConfigurationSection("attributes");
        double atkDmg = attr != null ? attr.getDouble("attack-damage", 0) : 0;
        double atkSpd = attr != null ? attr.getDouble("attack-speed", 0) : 0;

        String realmRequired = s.getString("realm-required", "LUYEN_KHI");

        // Parse skills — either "skill:" (single) or "skills:" (list)
        List<WeaponSkill> skills = new ArrayList<>();
        if (s.isConfigurationSection("skill")) {
            skills.add(parseSkill(s.getConfigurationSection("skill")));
        }
        if (s.isList("skills")) {
            for (var skillSection : s.getMapList("skills")) {
                // convert map to ConfigurationSection-like via temp config
                // simpler: re-read as list of ConfigurationSections
            }
            // Handle as list of ConfigurationSections
            List<?> rawSkills = s.getList("skills");
            if (rawSkills != null) {
                for (int i = 0; i < rawSkills.size(); i++) {
                    ConfigurationSection ss = s.getConfigurationSection("skills." + i);
                    if (ss != null) skills.add(parseSkill(ss));
                }
            }
        }

        return new WeaponData(id, displayName, mat, rarity, lore, baseDamage, atkDmg, atkSpd, realmRequired, skills);
    }

    private WeaponSkill parseSkill(ConfigurationSection s) {
        if (s == null) throw new IllegalArgumentException("Null skill section");
        String id = s.getString("id", "unknown");
        String name = MessageManager.color(s.getString("name", id));
        int cooldown = s.getInt("cooldown", 10);
        String activation = s.getString("activation", "RIGHT_CLICK");
        double damage = s.getDouble("damage", 10.0);
        double range = s.getDouble("range", 10.0);
        double radius = s.getDouble("radius", 0.0);

        Particle particle = parseParticle(s.getString("particle", "CRIT"));
        int particleCount = s.getInt("particle-count", 20);
        Sound sound = parseSound(s.getString("sound", "ENTITY_PLAYER_ATTACK_SWEEP"));

        WeaponSkill.Builder b = new WeaponSkill.Builder(id, name)
                .cooldown(cooldown)
                .activation(activation)
                .damage(damage)
                .range(range)
                .radius(radius)
                .particle(particle, particleCount)
                .sound(sound);

        // Optional fields
        if (s.contains("chain-targets")) b.chain(s.getInt("chain-targets", 1));
        if (s.contains("damage-multiplier")) b.damageMultiplier(s.getDouble("damage-multiplier", 1.0));
        if (s.contains("burn-duration")) b.burn(s.getInt("burn-duration", 0));
        if (s.contains("slow-duration")) b.slow(s.getInt("slow-duration", 0), s.getInt("slow-amplifier", 0));
        if (s.contains("stun-duration")) b.stun(s.getInt("stun-duration", 0));
        if (s.contains("knockback")) b.knockback(s.getDouble("knockback", 0));
        if (s.contains("piercing")) b.piercing(s.getBoolean("piercing", false));
        if (s.contains("projectile-count")) b.projectiles(s.getInt("projectile-count", 1), s.getDouble("spread-angle", 0));
        if (s.contains("cost-hp-percent")) b.costHp(s.getDouble("cost-hp-percent", 0));

        return b.build();
    }

    private Particle parseParticle(String name) {
        try { return Particle.valueOf(name.toUpperCase()); }
        catch (Exception e) { return Particle.CRIT; }
    }

    private Sound parseSound(String name) {
        try { return Sound.valueOf(name.toUpperCase()); }
        catch (Exception e) { return Sound.ENTITY_PLAYER_ATTACK_SWEEP; }
    }

    // ── Item building ─────────────────────────────────────────────────────────

    /**
     * Creates an ItemStack with the weapon's PDC tag stamped in.
     * Lore placeholders {damage}, {cooldown}, {realm_required} are resolved here.
     */
    public ItemStack buildItem(WeaponData wd) {
        ItemStack item = new ItemStack(wd.getMaterial());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        meta.setDisplayName(wd.getDisplayName());

        WeaponSkill primary = wd.getPrimarySkill();
        int cooldown = primary != null ? primary.getCooldownSeconds() : 0;
        double damage = wd.getBaseDamage() + wd.getAttackDamageBonus();

        // Resolve lore placeholders
        String realmName = plugin.getRealmManager().getById(wd.getRealmRequired()) != null
                ? plugin.getRealmManager().getById(wd.getRealmRequired()).getDisplayName()
                : wd.getRealmRequired();

        List<String> resolvedLore = wd.getLore().stream()
                .map(l -> l.replace("{damage}", String.format("%.1f", damage))
                           .replace("{cooldown}", String.valueOf(cooldown))
                           .replace("{realm_required}", realmName))
                .toList();
        meta.setLore(resolvedLore);

        // PDC stamp — only way to identify this as a TuTien weapon
        meta.getPersistentDataContainer().set(weaponKey, PersistentDataType.STRING, wd.getId());

        item.setItemMeta(meta);
        return item;
    }

    // ── Identification ────────────────────────────────────────────────────────

    /** Returns the weapon ID stored in the item's PDC, or null if not a TuTien weapon. */
    public String getWeaponId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(weaponKey, PersistentDataType.STRING);
    }

    public WeaponData getWeapon(ItemStack item) {
        String id = getWeaponId(item);
        return id != null ? weapons.get(id) : null;
    }

    public WeaponData getById(String id) { return weapons.get(id); }

    public Collection<WeaponData> getAllWeapons() {
        return Collections.unmodifiableCollection(weapons.values());
    }

    public NamespacedKey getWeaponKey() { return weaponKey; }
}
