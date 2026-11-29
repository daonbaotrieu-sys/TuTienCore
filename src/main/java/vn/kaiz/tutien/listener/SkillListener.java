package vn.kaiz.tutien.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.manager.WeaponManager;

public class SkillListener implements Listener {

    private final TuTienCore plugin;

    public SkillListener(TuTienCore plugin) {
        this.plugin = plugin;
    }

    /**
     * Element skill activation: Sneak + Right-click with an EMPTY main hand
     * (or any hand that isn't a TuTien weapon).
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;

        Action action = event.getAction();
        boolean isRight = action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;
        if (!isRight || !event.getPlayer().isSneaking()) return;

        // If holding a TuTien weapon, WeaponListener handles it
        var item = event.getItem();
        if (item != null && plugin.getWeaponManager().getWeaponId(item) != null) return;

        event.setCancelled(true);
        plugin.getElementManager().tryElementSkill(event.getPlayer());
    }
}
