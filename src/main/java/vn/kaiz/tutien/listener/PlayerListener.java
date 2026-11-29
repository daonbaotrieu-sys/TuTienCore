package vn.kaiz.tutien.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;
import vn.kaiz.tutien.race.RaceData;

import java.util.Random;

public class PlayerListener implements Listener {

    private final TuTienCore plugin;
    private final Random rng = new Random();

    public PlayerListener(TuTienCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getPlayerDataManager().loadPlayer(player.getUniqueId(), player.getName());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.getCultivationManager().cleanup(player.getUniqueId());
        plugin.getSkillManager().clearCooldowns(player.getUniqueId());
        plugin.getPlayerDataManager().unloadPlayer(player.getUniqueId());
    }

    /**
     * Handles:
     * - Race passive: lifesteal, dodge, thorns, damage bonus
     * - Element passive: damage bonus/reduction, counter multiplier
     * - Race passive: low-hp defense for Long Toc
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        // We only care when a player attacks or is attacked
        Player attacker = null, victim = null;

        if (event.getDamager() instanceof Player p) attacker = p;
        if (event.getEntity() instanceof Player p) victim = p;

        if (attacker != null) handleAttackerPassives(event, attacker);
        if (victim != null) handleVictimPassives(event, victim, attacker);
    }

    private void handleAttackerPassives(EntityDamageByEntityEvent event, Player attacker) {
        PlayerData pd = plugin.getPlayerDataManager().getData(attacker);
        if (pd == null) return;

        double dmg = event.getDamage();

        // Race damage bonus
        if (pd.getRaceId() != null) {
            RaceData race = plugin.getRaceManager().getById(pd.getRaceId());
            if (race != null) {
                // General damage bonus passive
                if (race.getDamageBonusPassive() > 0) {
                    dmg *= (1 + race.getDamageBonusPassive());
                }
                // Kiếm Tộc: guaranteed crit every 5th hit is tracked externally (skip for brevity; add hit counter map if needed)
            }
        }

        // Element damage bonus
        if (pd.getElementId() != null) {
            var elem = plugin.getElementManager().getById(pd.getElementId());
            if (elem != null && elem.getDamageBonus() > 0) {
                dmg *= (1 + elem.getDamageBonus());
            }
            // Counter multiplier
            if (event.getEntity() instanceof Player victimPlayer) {
                PlayerData vPd = plugin.getPlayerDataManager().getData(victimPlayer);
                if (vPd != null && vPd.getElementId() != null) {
                    double counter = plugin.getElementManager()
                            .getCounterMultiplier(pd.getElementId(), vPd.getElementId());
                    dmg *= counter;
                }
            }
            // Hỏa ignite chance
            if (elem.getIgniteChance() > 0 && rng.nextDouble() < elem.getIgniteChance()
                    && event.getEntity() instanceof org.bukkit.entity.LivingEntity le) {
                le.setFireTicks(elem.getIgniteDuration());
            }
        }

        event.setDamage(dmg);

        // Lifesteal (delayed to after damage is applied)
        if (pd.getRaceId() != null) {
            RaceData race = plugin.getRaceManager().getById(pd.getRaceId());
            if (race != null && race.getLifesteal() > 0) {
                final double healAmt = event.getDamage() * race.getLifesteal();
                new BukkitRunnable() {
                    @Override public void run() {
                        if (!attacker.isOnline()) return;
                        double max = attacker.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                        attacker.setHealth(Math.min(max, attacker.getHealth() + healAmt));
                    }
                }.runTaskLater(plugin, 1L);
            }
        }
    }

    private void handleVictimPassives(EntityDamageByEntityEvent event, Player victim, Player attacker) {
        PlayerData pd = plugin.getPlayerDataManager().getData(victim);
        if (pd == null) return;

        double dmg = event.getDamage();

        // Knockback immunity (Thổ Tộc / Thổ element)
        boolean kbImmune = false;
        if (pd.getElementId() != null) {
            var elem = plugin.getElementManager().getById(pd.getElementId());
            if (elem != null && elem.isKnockbackImmune()) kbImmune = true;
        }
        // shortcut: KB immunity via zero-velocity next tick
        if (kbImmune) {
            new BukkitRunnable() {
                @Override public void run() {
                    if (victim.isOnline()) victim.setVelocity(victim.getVelocity().setX(0).setZ(0));
                }
            }.runTaskLater(plugin, 1L);
        }

        // Race damage reduction
        if (pd.getRaceId() != null) {
            RaceData race = plugin.getRaceManager().getById(pd.getRaceId());
            if (race != null) {
                // General reduction
                if (race.getDamageReduction() > 0) dmg *= (1 - race.getDamageReduction());
                // Long Toc low-hp defense
                double maxHp = victim.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                if (victim.getHealth() / maxHp < 0.30 && race.getPassiveId().equals("LONG_TOC_PASSIVE")) {
                    dmg *= (1 - 0.10);
                }
                // Thorns
                if (attacker != null && race.getThornsChance() > 0 && rng.nextDouble() < race.getThornsChance()) {
                    final double thornsDmg = dmg * 0.5;
                    final Player att = attacker;
                    new BukkitRunnable() {
                        @Override public void run() { att.damage(thornsDmg, victim); }
                    }.runTaskLater(plugin, 1L);
                }
                // Dodge (Hồ Tộc)
                if (race.getDodgeChance() > 0 && rng.nextDouble() < race.getDodgeChance()) {
                    event.setCancelled(true);
                    // Heal on dodge
                    if (race.getDodgeHeal() > 0) {
                        double max = victim.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                        victim.setHealth(Math.min(max, victim.getHealth() + max * race.getDodgeHeal()));
                    }
                    return;
                }
            }
        }

        // Element damage reduction
        if (pd.getElementId() != null) {
            var elem = plugin.getElementManager().getById(pd.getElementId());
            if (elem != null && elem.getDamageReduction() > 0) dmg *= (1 - elem.getDamageReduction());
        }

        // Realm defense bonus (percentage)
        var realm = plugin.getRealmManager().getById(pd.getRealmId());
        if (realm != null && realm.getDefenseBonus() > 0) {
            dmg *= (1 - Math.min(0.90, realm.getDefenseBonus())); // cap at 90%
        }

        event.setDamage(Math.max(0, dmg));
    }
}
