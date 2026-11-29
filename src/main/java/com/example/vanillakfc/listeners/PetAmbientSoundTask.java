package com.example.vanillakfc.listeners;

import net.minecraft.world.entity.Mob;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HappyGhast;
import org.bukkit.entity.Tameable;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Tamed pets (dogs, cats, parrots, horses and the rest of the tameable mobs)
 * and every happy ghast make their ambient sounds - barks, meows, purrs,
 * whines, neighs, coos - a quarter as often as vanilla. Hurt and death sounds
 * are untouched.
 *
 * <p>There's no API event for a mob's ambient sound, so this works on vanilla's
 * timer for it, a public field on the mob ({@code ambientSoundTime}). Each tick
 * vanilla rolls {@code random(1000) < timer} and then adds 1; a hit plays the
 * sound and sets the timer to minus the mob's interval (120 ticks for most
 * pets, 400 for horses, six times as long for a happy ghast being ridden).
 * So the timer has to pass 0 before a sound is possible, and the chance then
 * grows by 0.1% a tick.
 *
 * <p>This keeps its own copy of that timer for each pet, running at a quarter
 * speed, and before the pets tick it writes the timer value that gives a
 * quarter of the chance vanilla would have at that slowed-down time. That
 * stretches vanilla's whole timing pattern to four times as long, rather than
 * just adding a fixed gap after each sound, so pets still sound off at
 * irregular moments - only less often. (A simulation of both, 20,000 sounds
 * each, put the average gap at 160 vs 640 ticks for a dog or cat, and 440 vs
 * 1759 for a horse.)
 *
 * <p>Whether the pet ticked or made a sound is read back off the field the next
 * tick: one more than was written means it ticked quietly, the same value
 * means it didn't tick at all (out of simulation range, or held back by
 * Paper's activation range), and anything else means vanilla reset the timer,
 * which it does after an ambient sound and after the hurt sound. Values
 * written before the timer passes 0 are a fixed sentinel far below any real
 * reset value, so the three can't be confused.
 *
 * <p>The timer isn't saved with the mob, so nothing outlasts a restart; on
 * disable each pet's timer is set back to the vanilla value for where it had
 * got to, so the sentinel never leaves a pet silent.
 *
 * <p>Server internals, compiled against the server jar (see
 * build.gradle.kts), so this needs revisiting when Paper is updated.
 */
public final class PetAmbientSoundTask {

    /** How many times longer pets go between ambient sounds. */
    private static final int SLOWDOWN = 4;

    private static final int NO_CHANCE = -1_000_000;
    private static final long REFRESH_INTERVAL_TICKS = 20L;

    private static final class State {
        // Ticks of vanilla's timer since its last reset, on the slowed clock
        // (so SLOWDOWN of these make one vanilla tick).
        double slowTicks;
        int written;
    }

    private record Pet(Entity entity, Mob mob) {
    }

    private final Plugin plugin;
    private final Map<UUID, State> states = new HashMap<>();
    private List<Pet> pets = List.of();
    private BukkitTask task;
    private long ticks;

    public PetAmbientSoundTask(Plugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        refresh();
        // Scheduler tasks run at the start of the server tick, before any
        // entity ticks, so each written value is what the pet rolls against.
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Pet pet : pets) {
            restore(pet);
        }
        states.clear();
        pets = List.of();
    }

    private void tick() {
        if (++ticks % REFRESH_INTERVAL_TICKS == 0) {
            refresh();
        }
        for (Pet pet : pets) {
            if (pet.entity().isValid()) {
                update(pet);
            }
        }
    }

    /** Re-reads which mobs count, dropping the state of any that no longer do. */
    private void refresh() {
        List<Pet> found = new ArrayList<>();
        Map<UUID, Pet> byId = new HashMap<>();
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntitiesByClasses(Tameable.class, HappyGhast.class)) {
                if (!isPet(entity)) continue;
                if (!(((CraftEntity) entity).getHandle() instanceof Mob mob)) continue;
                Pet pet = new Pet(entity, mob);
                found.add(pet);
                byId.put(entity.getUniqueId(), pet);
            }
        }
        // Still loaded but no longer a pet (untamed by another plugin, say):
        // hand the timer back to vanilla.
        for (Pet old : pets) {
            if (!byId.containsKey(old.entity().getUniqueId()) && old.entity().isValid()) {
                restore(old);
            }
        }
        states.keySet().retainAll(byId.keySet());
        pets = found;
    }

    private static boolean isPet(Entity entity) {
        if (entity instanceof HappyGhast) return true;
        return entity instanceof Tameable tameable && tameable.isTamed();
    }

    private void update(Pet pet) {
        Mob mob = pet.mob();
        int interval = mob.getAmbientSoundInterval();
        int observed = mob.ambientSoundTime;
        State state = states.get(pet.entity().getUniqueId());

        if (state == null) {
            // First sight: carry on from where vanilla's timer had got to.
            state = new State();
            state.slowTicks = Math.max(0, (double) (observed + interval) * SLOWDOWN);
            states.put(pet.entity().getUniqueId(), state);
        } else if (observed == state.written + 1) {
            state.slowTicks++;
        } else if (observed != state.written) {
            // Vanilla reset the timer: a sound, or the hurt sound.
            state.slowTicks = 0;
        }

        state.written = valueFor(state.slowTicks, interval);
        mob.ambientSoundTime = state.written;
    }

    /**
     * The timer value giving a 1/{@link #SLOWDOWN} share of vanilla's chance at
     * {@code slowTicks / SLOWDOWN} ticks since a reset. Vanilla's chance is
     * {@code timer/1000}; the share needed is rarely a whole number, so it's
     * rounded up or down at random, keeping the average exact.
     */
    private static int valueFor(double slowTicks, int interval) {
        double vanillaTimer = Math.min(-interval + slowTicks / SLOWDOWN, 1000.0);
        if (vanillaTimer <= 0) return NO_CHANCE;
        double share = vanillaTimer / SLOWDOWN;
        int whole = (int) Math.floor(share);
        if (ThreadLocalRandom.current().nextDouble() < share - whole) whole++;
        return whole > 0 ? whole : NO_CHANCE;
    }

    /** Sets the pet's timer back to the vanilla value for how far along it is. */
    private void restore(Pet pet) {
        State state = states.get(pet.entity().getUniqueId());
        if (state == null) return;
        Mob mob = pet.mob();
        mob.ambientSoundTime = (int) Math.round(-mob.getAmbientSoundInterval() + state.slowTicks / SLOWDOWN);
    }
}
