package vn.kaiz.tutien.manager;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;
import vn.kaiz.tutien.realm.RealmData;
import vn.kaiz.tutien.realm.RealmData.Tier;

import java.io.File;
import java.util.*;

public class RealmManager {

    private static final String MODIFIER_NAME = "tutiencore_realm_bonus";
    private final TuTienCore plugin;
    private final Map<String, RealmData> realms = new LinkedHashMap<>();
    private final List<RealmData> ordered = new ArrayList<>();

    public RealmManager(TuTienCore plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        realms.clear();
        ordered.clear();
        File file = new File(plugin.getDataFolder(), "realms.yml");
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = cfg.getConfigurationSection("realms");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            ConfigurationSection s = section.getConfigurationSection(id);
            if (s == null) continue;

            Tier tier = Tier.valueOf(s.getString("tier", "MORTAL"));
            int order = s.getInt("order", 0);
            long cultivationMax = s.getLong("cultivation-max", 10000);

            ConfigurationSection attr = s.getConfigurationSection("attributes");
            double hp  = attr != null ? attr.getDouble("max-health") : 0;
            double dmg = attr != null ? attr.getDouble("attack-damage") : 0;
            double def = attr != null ? attr.getDouble("defense") : 0;
            double spd = attr != null ? attr.getDouble("movement-speed") : 0;

            ConfigurationSection bt = s.getConfigurationSection("breakthrough");
            long cultivationNeeded = bt != null ? bt.getLong("cultivation-needed", cultivationMax) : cultivationMax;
            boolean reqTrib  = bt != null && bt.getBoolean("requires-tribulation", false);
            String realmTitle = bt != null ? bt.getString("realm-title", id) : id;

            ConfigurationSection trib = s.getConfigurationSection("tribulation");
            boolean tribEnabled  = trib != null && trib.getBoolean("enabled", false);
            int tribWaves        = trib != null ? trib.getInt("waves", 9) : 9;
            double tribBase      = trib != null ? trib.getDouble("base-damage", 15.0) : 15.0;
            double tribMult      = trib != null ? trib.getDouble("damage-multiplier-per-wave", 1.3) : 1.3;
            int tribDelay        = trib != null ? trib.getInt("wave-delay-seconds", 30) : 30;
            int tribLightning    = trib != null ? trib.getInt("lightning-bolts-per-wave", 3) : 3;
            long tribReward      = trib != null ? trib.getLong("success-reward-cultivation", 5000000) : 5000000;
            String tribPenalty   = trib != null ? trib.getString("fail-penalty", "NONE") : "NONE";

            RealmData realm = new RealmData(id,
                    MessageManager.color(s.getString("display-name", id)), tier, order,
                    s.getString("description", ""),
                    s.getLong("cultivation-required", 0), cultivationMax,
                    hp, dmg, def, spd,
                    cultivationNeeded, reqTrib, MessageManager.color(realmTitle),
                    tribEnabled, tribWaves, tribBase, tribMult, tribDelay, tribLightning, tribReward, tribPenalty);

            realms.put(id, realm);
        }

        ordered.addAll(realms.values());
        ordered.sort(Comparator.comparingInt(RealmData::getOrder));
    }

    // ── Thuộc tính ────────────────────────────────────────────────────────────

    public void applyRealmAttributes(Player player, PlayerData data) {
        RealmData realm = getById(data.getRealmId());
        if (realm == null) return;
        removeRealmModifiers(player);
        applyModifier(player, Attribute.MAX_HEALTH,     realm.getMaxHealthBonus(),     AttributeModifier.Operation.ADD_NUMBER);
        applyModifier(player, Attribute.ATTACK_DAMAGE,  realm.getAttackDamageBonus(),  AttributeModifier.Operation.ADD_NUMBER);
        applyModifier(player, Attribute.MOVEMENT_SPEED, realm.getMovementSpeedBonus(), AttributeModifier.Operation.ADD_NUMBER);
    }

    @SuppressWarnings("deprecation")
    private void applyModifier(Player player, Attribute attr, double value, AttributeModifier.Operation op) {
        if (value == 0) return;
        var attribute = player.getAttribute(attr);
        if (attribute == null) return;
        attribute.getModifiers().stream()
                .filter(m -> MODIFIER_NAME.equals(m.getName()))
                .forEach(attribute::removeModifier);
        attribute.addModifier(new AttributeModifier(MODIFIER_NAME, value, op));
    }

    private void removeRealmModifiers(Player player) {
        for (Attribute attr : new Attribute[]{Attribute.MAX_HEALTH, Attribute.ATTACK_DAMAGE, Attribute.MOVEMENT_SPEED}) {
            var attribute = player.getAttribute(attr);
            if (attribute == null) continue;
            attribute.getModifiers().stream()
                    .filter(m -> MODIFIER_NAME.equals(m.getName()))
                    .toList().forEach(attribute::removeModifier);
        }
    }

    // ── Đột phá ───────────────────────────────────────────────────────────────

    /**
     * Kiểm tra điều kiện đột phá.
     * @return null nếu hợp lệ, message key nếu thất bại.
     */
    public String canBreakthrough(PlayerData data) {
        RealmData current = getById(data.getRealmId());
        if (current == null) return "realm.no-next-realm";
        if (getNext(current) == null) return "realm.no-next-realm";

        long cooldownMs = plugin.getConfigManager().getBreakthroughCooldown() * 1000L;
        if (System.currentTimeMillis() - data.getLastBreakthroughTime() < cooldownMs)
            return "realm.breakthrough-cooldown";

        if (data.getCultivation() < current.getCultivationNeeded())
            return "realm.breakthrough-failed-cultivation";

        if (current.isRequiresTribulation() && !data.isAscended())
            return "realm.breakthrough-failed-realm";

        return null;
    }

    /**
     * Bắt đầu thử thách Thiên Lôi Đột Phá (gọi từ lệnh/GUI của người chơi).
     * Nếu cảnh giới yêu cầu thiên kiếp (Độ Kiếp) thì hoàn thành ngay.
     */
    public void doBreakthrough(Player player, PlayerData data) {
        RealmData current = getById(data.getRealmId());
        if (current == null) return;

        // Độ Kiếp đã qua thiên kiếp → hoàn thành trực tiếp
        if (current.isRequiresTribulation() && data.isAscended()) {
            completeBreakthrough(player, data);
            return;
        }

        // Các cảnh giới khác → trải qua thử thách Thiên Lôi
        plugin.getBreakthroughTrialManager().startTrial(player, data, current);
    }

    /**
     * Hoàn tất đột phá (áp dụng cảnh giới mới).
     * Gọi bởi BreakthroughTrialManager (sau khi vượt thử thách)
     * hoặc TribulationManager (sau khi vượt Thiên Kiếp Độ Kiếp).
     */
    public void completeBreakthrough(Player player, PlayerData data) {
        RealmData current = getById(data.getRealmId());
        if (current == null) return;
        RealmData next = getNext(current);
        if (next == null) return;

        data.setRealmId(next.getId());
        data.setCultivation(0);
        data.setCultivationMax(next.getCultivationMax());
        data.setLastBreakthroughTime(System.currentTimeMillis());
        data.setAscended(false); // Reset cho cảnh giới mới

        applyRealmAttributes(player, data);

        plugin.getMessageManager().sendList(player, "realm.breakthrough-success",
                Map.of("realm", next.getDisplayName()));
        player.getWorld().getPlayers().forEach(p ->
                plugin.getMessageManager().send(p, "realm.broadcast-breakthrough",
                        Map.of("player", player.getName(), "realm", next.getDisplayName())));
    }

    // ── Truy vấn ─────────────────────────────────────────────────────────────

    public RealmData getById(String id) { return id != null ? realms.get(id) : null; }

    public RealmData getNext(RealmData current) {
        boolean found = false;
        for (RealmData r : ordered) {
            if (found) return r;
            if (r.getId().equals(current.getId())) found = true;
        }
        return null;
    }

    public List<RealmData> getAllOrdered() { return Collections.unmodifiableList(ordered); }
    public Collection<RealmData> getAll() { return Collections.unmodifiableCollection(realms.values()); }

    public long getRemainingCooldownSeconds(PlayerData data) {
        long cooldownMs = plugin.getConfigManager().getBreakthroughCooldown() * 1000L;
        long elapsed = System.currentTimeMillis() - data.getLastBreakthroughTime();
        return Math.max(0, (cooldownMs - elapsed) / 1000);
    }
}
