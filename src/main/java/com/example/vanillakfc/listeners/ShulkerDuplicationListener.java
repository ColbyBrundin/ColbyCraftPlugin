package com.example.vanillakfc.listeners;

import io.papermc.paper.event.entity.ShulkerDuplicateEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * Shulkers never duplicate.
 *
 * <p>In vanilla, a shulker hit by a shulker bullet teleports and may leave a
 * copy of itself behind (likelier the fewer shulkers are nearby). That's the
 * only way a shulker duplicates, and Paper fires this event just before the
 * copy is added to the world, so cancelling it here stops every duplication.
 * The hit shulker still teleports away as normal.
 */
public final class ShulkerDuplicationListener implements Listener {

    @EventHandler(ignoreCancelled = true)
    public void onDuplicate(ShulkerDuplicateEvent event) {
        event.setCancelled(true);
    }
}
