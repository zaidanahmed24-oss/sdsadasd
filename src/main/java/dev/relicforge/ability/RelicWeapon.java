package dev.relicforge.ability;

import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/**
 * Base class for a legendary weapon. Each ability method returns {@code true}
 * if it actually fired (so its cooldown should start) and {@code false} if it
 * fizzled, for example because there was no target in sight.
 */
public abstract class RelicWeapon {

    protected final RelicforgePlugin plugin;

    protected RelicWeapon(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    public abstract RelicType type();

    /** Right-click. */
    public abstract boolean ability1(Player player);

    /** Sneak + right-click. */
    public abstract boolean ability2(Player player);

    /** Called when the holder lands a melee hit with this weapon (not ability damage). */
    public void onHit(Player attacker, LivingEntity target, EntityDamageByEntityEvent event) { }

    /** Called when the holder takes damage while this weapon is in their main hand. */
    public void onOwnerDamaged(Player owner, EntityDamageEvent event) { }

    /** Called every 10 ticks while this weapon is in the player's main hand. */
    public void onHeldTick(Player player) { }

    /** Optional extra text for the action bar, such as a charge counter. */
    public String hudExtra(Player player) { return null; }

    /** Called when a player leaves, to drop any per-player state. */
    public void forget(Player player) { }

    protected long ticksToMs(int ticks) {
        return ticks * 50L;
    }
}
