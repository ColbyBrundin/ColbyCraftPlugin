package com.example.vanillakfc.listeners;

import io.papermc.paper.math.Position;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Light;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A player holding a torch in either hand gives off the same light as the
 * torch does placed: 14 for a torch or copper torch, 10 for a soul torch.
 * (Half strength until 2026-11-05.)
 *
 * <p>The light is a light block at the player's head (their feet while
 * swimming or crawling), sent to nearby players' clients only and never placed
 * in the world. The client works out lighting for itself, so a fake light
 * block lights the area on screen like a real one, but the server's world
 * never changes: there's nothing to clean up after a crash, and mob spawning
 * is unaffected.
 *
 * <p>Only air is lit. A torch held underwater, or with the player's head and
 * feet both in something like tall grass, gives no light, rather than
 * replacing what's there on clients' screens.
 *
 * <p>Each tick works out every light that should exist and gives each nearby
 * player the difference from what they were last sent. That one pass covers
 * moving, swapping hands, the torch running out, and two players lighting the
 * same block (it gets the brighter of the two). Everything shown is re-sent
 * once a second, because anything else that resends that block or chunk to a
 * client, such as the chunk reloading as a player walks away and back,
 * replaces the fake block with the real one.
 */
public final class HeldTorchLightListener implements Listener {

    private static final Map<Material, Integer> HELD_LIGHT = Map.of(
            Material.TORCH, 14,
            Material.COPPER_TORCH, 14,
            Material.SOUL_TORCH, 10
    );

    // Light 14 only reaches 14 blocks, but a lit patch is visible from much
    // further than that.
    private static final double VIEW_RANGE = 48.0;
    private static final double VIEW_RANGE_SQUARED = VIEW_RANGE * VIEW_RANGE;
    private static final long RESEND_INTERVAL_TICKS = 20L;

    private record Pos(int x, int y, int z) {
    }

    // What one player's client has been sent.
    private static final class Viewer {
        UUID worldId;
        Map<Pos, Integer> shown = new HashMap<>();
    }

    private final Plugin plugin;
    private final Map<UUID, Viewer> viewers = new HashMap<>();
    private final Map<Integer, BlockData> lightData = new HashMap<>();
    private BukkitTask task;
    private long ticks;

    public HeldTorchLightListener(Plugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    /** Puts the real blocks back on every client, so no light is left behind on a reload. */
    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            update(player, Map.of(), false);
        }
        viewers.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        viewers.remove(event.getPlayer().getUniqueId());
    }

    private void tick() {
        ticks++;
        boolean resend = ticks % RESEND_INTERVAL_TICKS == 0;

        Map<UUID, Map<Pos, Integer>> lightsByWorld = new HashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            int level = heldLightLevel(player);
            if (level <= 0) continue;
            Block block = lightBlock(player);
            if (block == null) continue;
            lightsByWorld.computeIfAbsent(player.getWorld().getUID(), id -> new HashMap<>())
                    .merge(new Pos(block.getX(), block.getY(), block.getZ()), level, Math::max);
        }

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            update(viewer, lightsByWorld.getOrDefault(viewer.getWorld().getUID(), Map.of()), resend);
        }
    }

    private static int heldLightLevel(Player player) {
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR) return 0;
        PlayerInventory inventory = player.getInventory();
        return Math.max(
                HELD_LIGHT.getOrDefault(inventory.getItemInMainHand().getType(), 0),
                HELD_LIGHT.getOrDefault(inventory.getItemInOffHand().getType(), 0));
    }

    // The head block, or the feet block when the head is somewhere that can't
    // be lit. The eye's block is the head block standing or sneaking, and the
    // feet block swimming or crawling, when the head is level with the feet.
    private static Block lightBlock(Player player) {
        Block eye = player.getEyeLocation().getBlock();
        if (eye.getType().isAir()) return eye;
        Block feet = player.getLocation().getBlock();
        if (feet.getType().isAir()) return feet;
        return null;
    }

    /** Sends the viewer the change from what their client has to {@code lights}, within range. */
    private void update(Player viewer, Map<Pos, Integer> lights, boolean resend) {
        World world = viewer.getWorld();
        Viewer state = viewers.computeIfAbsent(viewer.getUniqueId(), id -> new Viewer());
        if (!world.getUID().equals(state.worldId)) {
            // A new world sends fresh chunks, so the old lights are already gone.
            state.worldId = world.getUID();
            state.shown.clear();
        }

        Location at = viewer.getLocation();
        Map<Pos, Integer> wanted = new HashMap<>();
        for (Map.Entry<Pos, Integer> light : lights.entrySet()) {
            Pos pos = light.getKey();
            double dx = pos.x() + 0.5 - at.getX();
            double dy = pos.y() + 0.5 - at.getY();
            double dz = pos.z() + 0.5 - at.getZ();
            if (dx * dx + dy * dy + dz * dz <= VIEW_RANGE_SQUARED) {
                wanted.put(pos, light.getValue());
            }
        }
        if (wanted.isEmpty() && state.shown.isEmpty()) return;

        Map<Position, BlockData> changes = new HashMap<>();
        for (Pos pos : state.shown.keySet()) {
            if (wanted.containsKey(pos)) continue;
            // Not loading a chunk just to read it: the client won't have it
            // loaded either.
            if (!world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)) continue;
            changes.put(Position.block(pos.x(), pos.y(), pos.z()),
                    world.getBlockAt(pos.x(), pos.y(), pos.z()).getBlockData());
        }
        for (Map.Entry<Pos, Integer> light : wanted.entrySet()) {
            Pos pos = light.getKey();
            Integer before = state.shown.get(pos);
            if (resend || before == null || !before.equals(light.getValue())) {
                changes.put(Position.block(pos.x(), pos.y(), pos.z()), lightData(light.getValue()));
            }
        }
        state.shown = wanted;

        // One packet for the old spot and the new, so the light moves without
        // a dark frame in between.
        if (!changes.isEmpty()) {
            viewer.sendMultiBlockChange(changes);
        }
    }

    private BlockData lightData(int level) {
        return lightData.computeIfAbsent(level, l -> Material.LIGHT.createBlockData(data -> ((Light) data).setLevel(l)));
    }
}
