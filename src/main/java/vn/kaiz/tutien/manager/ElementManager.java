package vn.kaiz.tutien.manager;

import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.element.ElementData;
import vn.kaiz.tutien.player.PlayerData;

import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ElementManager {

    private static final String COUNTER_MODIFIER = "tutiencore_element_counter";
    private final TuTienCore plugin;
    private final Map<String, ElementData> elements = new LinkedHashMap<>();
    // Counter chart loaded from config: counterOf[A] = B means A counters B
    private final Map<String, String> counterChart = new HashMap<>();
    private double counterBonus = 0.20;
    private double counterReduction = 0.15;
    // uuid -> last use time (ms) for element skill cooldown
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public ElementManager(TuTienCore plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        elements.clear();
        counterChart.clear();
        File file = new File(plugin.getDataFolder(), "elements.yml");
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        // Counter chart
        ConfigurationSection cc = cfg.getConfigurationSection("counter-chart");
        if (cc != null) cc.getKeys(false).forEach(k -> counterChart.put(k, cc.getString(k)));
        counterBonus     = cfg.getDouble("counter-bonus", 0.20);
        counterReduction = cfg.getDouble("counter-reduction", 0.15);

        ConfigurationSection section = cfg.getConfigurationSection("elements");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            ConfigurationSection s = section.getConfigurationSection(id);
            if (s == null) continue;
            try {
                elements.put(id, parseElement(id, s));
            } catch (Exception e) {
                plugin.getLogger().warning("Lỗi load nguyên tố '" + id + "': " + e.getMessage());
            }
        }
        plugin.getLogger().info("Đã load " + elements.size() + " nguyên tố.");
    }

    private ElementData parseElement(String id, ConfigurationSection s) {
        String displayName = MessageManager.color(s.getString("display-name", id));
        String color = s.getString("color", "WHITE");
        Particle particle = parseParticle(s.getString("particle", "CRIT"));
        Sound sound = parseSound(s.getString("sound", "BLOCK_STONE_BREAK"));
        List<String> desc = s.getStringList("description").stream().map(MessageManager::color).toList();

        ConfigurationSection attr = s.getConfigurationSection("attribute");
        String attrName = attr != null ? attr.getString("name", "") : "";
        double dmgReduc   = attr != null ? attr.getDouble("damage-reduction") : 0;
        double dmgBonus   = attr != null ? attr.getDouble("damage-bonus") : 0;
        double defBonus   = attr != null ? attr.getDouble("defense-bonus") : 0;
        double spdBonus   = attr != null ? attr.getDouble("speed-bonus") : 0;
        double critBonus  = attr != null ? attr.getDouble("crit-chance-bonus") : 0;
        double regenPct   = attr != null ? attr.getDouble("regen-percent") : 0;
        int regenInterval = attr != null ? attr.getInt("regen-interval", 200) : 200;
        double igniteChance = attr != null ? attr.getDouble("ignite-chance") : 0;
        int igniteDuration  = attr != null ? attr.getInt("ignite-duration") : 0;
        boolean kbImmune  = attr != null && attr.getBoolean("knockback-immune", false);

        ConfigurationSection sk = s.getConfigurationSection("skill");
        String skillId   = sk != null ? sk.getString("id", "") : "";
        String skillName = sk != null ? MessageManager.color(sk.getString("name", "")) : "";
        int cooldown     = sk != null ? sk.getInt("cooldown", 20) : 20;
        double damage    = sk != null ? sk.getDouble("damage", 10) : 10;
        double range     = sk != null ? sk.getDouble("range", 15) : 15;
        double radius    = sk != null ? sk.getDouble("radius", 0) : 0;
        String activation = sk != null ? sk.getString("activation", "RIGHT_CLICK") : "RIGHT_CLICK";
        int slowDur      = sk != null ? sk.getInt("slow-duration") : 0;
        int slowAmp      = sk != null ? sk.getInt("slow-amplifier") : 0;
        int burnDur      = sk != null ? sk.getInt("burn-duration") : 0;
        int boltCount    = sk != null ? sk.getInt("bolt-count") : 0;
        int boltDelay    = sk != null ? sk.getInt("bolt-delay") : 0;
        double kbStr     = sk != null ? sk.getDouble("knockback-strength") : 0;
        int stunDur      = sk != null ? sk.getInt("stun-duration") : 0;
        double coneAngle = sk != null ? sk.getDouble("cone-angle") : 0;

        return new ElementData(id, displayName, color, particle, sound, desc, attrName,
                dmgReduc, dmgBonus, defBonus, spdBonus, critBonus, regenPct, regenInterval,
                igniteChance, igniteDuration, kbImmune,
                skillId, skillName, cooldown, damage, range, radius, activation,
                slowDur, slowAmp, burnDur, boltCount, boltDelay, kbStr, stunDur, coneAngle);
    }

    // ── Skill activation ──────────────────────────────────────────────────────

    public boolean tryElementSkill(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null || pd.getElementId() == null) return false;

        ElementData elem = getById(pd.getElementId());
        if (elem == null) return false;

        // Cooldown
        UUID uuid = player.getUniqueId();
        Long last = cooldowns.get(uuid);
        if (last != null && System.currentTimeMillis() - last < elem.getCooldown() * 1000L) {
            long rem = (elem.getCooldown() * 1000L - (System.currentTimeMillis() - last)) / 1000;
            plugin.getMessageManager().send(player, "skill.cooldown", Map.of("time", String.valueOf(rem)));
            return false;
        }

        // World check
        if (plugin.getConfigManager().getDisabledSkillWorlds().contains(player.getWorld().getName())) {
            plugin.getMessageManager().send(player, "skill.disabled-world");
            return false;
        }

        cooldowns.put(uuid, System.currentTimeMillis());
        executeElementSkill(player, elem, pd);
        return true;
    }

    private void executeElementSkill(Player player, ElementData elem, PlayerData pd) {
        Location loc = player.getLocation();
        double dmg = calculateDamage(elem, pd);

        if (plugin.getConfigManager().isSoundsEnabled())
            loc.getWorld().playSound(loc, elem.getSound(), 1f, 1f);

        switch (elem.getId()) {
            case "THUY" -> executeThuyLong(player, elem, dmg);
            case "HOA"  -> executeHoaLong(player, elem, dmg);
            case "THO"  -> executeDiaChan(player, elem, dmg);
            case "SET"  -> executeLoiDinh(player, elem, dmg);
        }
    }

    private double calculateDamage(ElementData elem, PlayerData pd) {
        var realm = plugin.getRealmManager().getById(pd.getRealmId());
        int order = realm != null ? realm.getOrder() : 1;
        // base + (realm_order * multiplier) — simple linear scaling
        return elem.getDamage() + (order * 1.5);
    }

    private void executeThuyLong(Player player, ElementData elem, double dmg) {
        Location start = player.getEyeLocation();
        Vector dir = start.getDirection().normalize();
        List<Entity> hit = new ArrayList<>();

        new org.bukkit.scheduler.BukkitRunnable() {
            double dist = 0;
            @Override public void run() {
                if (dist >= elem.getRange()) { cancel(); return; }
                Location pos = start.clone().add(dir.clone().multiply(dist));
                if (plugin.getConfigManager().isParticlesEnabled())
                    pos.getWorld().spawnParticle(elem.getParticle(), pos, 5, 0.3, 0.3, 0.3, 0);
                for (Entity e : pos.getWorld().getNearbyEntities(pos, 1.5, 1.5, 1.5)) {
                    if (e == player || hit.contains(e) || !(e instanceof LivingEntity le)) continue;
                    hit.add(e);
                    le.damage(dmg, player);
                    if (elem.getSlowDuration() > 0)
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                                elem.getSlowDuration(), elem.getSlowAmplifier()));
                }
                dist += 0.7;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void executeHoaLong(Player player, ElementData elem, double dmg) {
        Location loc = player.getLocation();
        Vector forward = loc.getDirection().clone().setY(0).normalize();
        double halfAngle = elem.getConeAngle() > 0 ? elem.getConeAngle() : 45.0;

        for (Entity e : loc.getWorld().getNearbyEntities(loc, elem.getRange(), 3, elem.getRange())) {
            if (e == player || !(e instanceof LivingEntity le)) continue;
            Vector toTarget = e.getLocation().toVector().subtract(loc.toVector()).setY(0);
            if (toTarget.lengthSquared() == 0) continue;
            if (Math.toDegrees(forward.angle(toTarget.normalize())) <= halfAngle) {
                le.damage(dmg, player);
                if (elem.getBurnDuration() > 0) le.setFireTicks(elem.getBurnDuration());
                if (plugin.getConfigManager().isParticlesEnabled())
                    e.getWorld().spawnParticle(elem.getParticle(), e.getLocation().add(0, 1, 0), 10, 0.3, 0.3, 0.3, 0.1);
            }
        }
    }

    private void executeDiaChan(Player player, ElementData elem, double dmg) {
        Location loc = player.getLocation();
        double radius = elem.getRadius() > 0 ? elem.getRadius() : 8.0;

        if (plugin.getConfigManager().isParticlesEnabled()) {
            for (double a = 0; a < 360; a += 15) {
                double rad = Math.toRadians(a);
                loc.getWorld().spawnParticle(elem.getParticle(),
                        loc.clone().add(Math.cos(rad) * radius, 0.1, Math.sin(rad) * radius),
                        3, 0, 0, 0, 0);
            }
        }

        for (Entity e : loc.getWorld().getNearbyEntities(loc, radius, 3, radius)) {
            if (e == player || !(e instanceof LivingEntity le)) continue;
            le.damage(dmg, player);
            Vector kb = e.getLocation().toVector().subtract(loc.toVector())
                    .setY(0.5).normalize().multiply(elem.getKnockbackStrength() > 0 ? elem.getKnockbackStrength() : 2.5);
            e.setVelocity(kb);
            if (elem.getStunDuration() > 0)
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, elem.getStunDuration(), 5));
        }
    }

    private void executeLoiDinh(Player player, ElementData elem, double dmg) {
        // Find nearest target
        LivingEntity target = player.getNearbyEntities(elem.getRange(), elem.getRange(), elem.getRange())
                .stream()
                .filter(e -> e instanceof LivingEntity && e != player)
                .map(e -> (LivingEntity) e)
                .min(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(player.getLocation())))
                .orElse(null);

        if (target == null) return;

        int bolts = elem.getBoltCount() > 0 ? elem.getBoltCount() : 3;
        int delay = elem.getBoltDelay() > 0 ? elem.getBoltDelay() : 10;

        for (int i = 0; i < bolts; i++) {
            final LivingEntity t = target;
            new org.bukkit.scheduler.BukkitRunnable() {
                @Override public void run() {
                    if (!t.isValid()) return;
                    t.getWorld().strikeLightningEffect(t.getLocation());
                    t.damage(dmg, player);
                    if (elem.getStunDuration() > 0)
                        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                                elem.getStunDuration(), 5));
                }
            }.runTaskLater(plugin, (long) i * delay);
        }
    }

    // ── Counter system ────────────────────────────────────────────────────────

    /**
     * Returns damage multiplier when attackerElement attacks defenderElement.
     * 1.0 = no change.
     */
    public double getCounterMultiplier(String attackerElement, String defenderElement) {
        if (!plugin.getConfigManager().isElementCounterEnabled()) return 1.0;
        if (attackerElement == null || defenderElement == null) return 1.0;
        String counters = counterChart.get(attackerElement);
        if (defenderElement.equals(counters)) return 1.0 + counterBonus;
        // Check if defender counters attacker
        String defCounters = counterChart.get(defenderElement);
        if (attackerElement.equals(defCounters)) return 1.0 - counterReduction;
        return 1.0;
    }

    // ── Queries ───────────────────────────────────────────────────────────────

    public ElementData getById(String id) { return id != null ? elements.get(id) : null; }
    public Collection<ElementData> getAll() { return Collections.unmodifiableCollection(elements.values()); }

    private Particle parseParticle(String name) {
        try { return Particle.valueOf(name.toUpperCase()); } catch (Exception e) { return Particle.CRIT; }
    }

    private Sound parseSound(String name) {
        try { return Sound.valueOf(name.toUpperCase()); } catch (Exception e) { return Sound.BLOCK_STONE_BREAK; }
    }
}
