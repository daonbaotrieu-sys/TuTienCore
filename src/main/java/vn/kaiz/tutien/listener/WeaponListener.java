package vn.kaiz.tutien.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.weapon.WeaponData;
import vn.kaiz.tutien.weapon.WeaponSkill;

public class WeaponListener implements Listener {

    private final TuTienCore plugin;

    public WeaponListener(TuTienCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        // Anti-double-fire: only process MAIN_HAND
        if (event.getHand() != EquipmentSlot.HAND) return;

        Action action = event.getAction();
        boolean isRight = action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;
        boolean isShiftRight = isRight && event.getPlayer().isSneaking();

        if (!isRight) return;

        ItemStack item = event.getItem();
        if (item == null) return;

        WeaponData weapon = plugin.getWeaponManager().getWeapon(item);
        if (weapon == null) return;

        // Determine activation string
        String activation = isShiftRight ? "SHIFT_RIGHT_CLICK" : "RIGHT_CLICK";

        WeaponSkill skill = weapon.getSkillByActivation(activation);
        if (skill == null) return;

        event.setCancelled(true); // prevent block placement / other default behaviour
        plugin.getSkillManager().tryActivate(event.getPlayer(), skill);
    }
}
