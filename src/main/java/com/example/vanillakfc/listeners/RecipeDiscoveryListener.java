package com.example.vanillakfc.listeners;

import com.example.vanillakfc.items.CustomItems;
import com.example.vanillakfc.recipes.CustomRecipes;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRecipeDiscoverEvent;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmithingRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.SmithingTrimRecipe;
import org.bukkit.inventory.StonecuttingRecipe;
import org.bukkit.inventory.TransmuteRecipe;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Unlocks every recipe on the server - vanilla's, the bundled datapack's and
 * this plugin's - in the recipe book as soon as a player is holding one of
 * each thing it's made from.
 *
 * <p>Vanilla unlocks a recipe through an advancement generated for it, and
 * that advancement watches for one hand-picked item that isn't always an
 * ingredient: a Rail unlocks on picking up a Minecart, a Powered Rail on a
 * Rail, so a player with iron and sticks still doesn't see Rails until they've
 * made a minecart. Recipes under this plugin's own namespace (the chainmail
 * set, the block-based gear, the Warden Helmet) have no advancement at all.
 * This adds a second, uniform rule on top: hold every ingredient and the
 * recipe shows up. Vanilla's own unlocks still happen as well, so anything
 * vanilla would show earlier still shows at the same moment.
 *
 * <p>Presence of each distinct ingredient is enough - deliberately not
 * quantity. Requiring the full count (eight cobblestone for a furnace, say)
 * would hide recipes from players who plainly have the materials to hand.
 *
 * <p>Special recipes with no fixed ingredients (fireworks, map cloning,
 * banner copying and the like) can't be judged this way and are left to
 * vanilla - they never appear in the book anyway.
 *
 * <p>Tracked per player rather than globally, since discovery is individual
 * progress - it lives in each player's own save data.
 */
public final class RecipeDiscoveryListener implements Listener {

    private final Plugin plugin;

    // Every recipe this can unlock, with the distinct ingredients it needs.
    private final Map<NamespacedKey, List<RecipeChoice>> index = new LinkedHashMap<>();
    private final Map<UUID, Set<NamespacedKey>> undiscovered = new HashMap<>();
    private final Set<UUID> sweepScheduled = new HashSet<>();

    public RecipeDiscoveryListener(Plugin plugin) {
        this.plugin = plugin;
    }

    // Seeds anyone already online, so a /reload or a mid-session enable
    // doesn't leave existing players waiting until their next login.
    public void start() {
        rebuildIndex();
        for (Player player : Bukkit.getOnlinePlayers()) {
            track(player);
        }
    }

    public void stop() {
        index.clear();
        undiscovered.clear();
        sweepScheduled.clear();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        track(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        undiscovered.remove(playerId);
        sweepScheduled.remove(playerId);
    }

    // /minecraft:reload re-reads every datapack recipe, so the set this
    // works from has to be rebuilt to match.
    @EventHandler
    public void onResourcesReloaded(ServerResourcesReloadedEvent event) {
        start();
    }

    // This fires once per changed slot, so a single craft, shift-click or
    // chest transfer can produce a burst of them. Collapse the whole burst
    // into one sweep next tick rather than rescanning the inventory once
    // per individual slot.
    @EventHandler
    public void onSlotChange(PlayerInventorySlotChangeEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();

        Set<NamespacedKey> remaining = undiscovered.get(playerId);
        if (remaining == null || remaining.isEmpty() || !sweepScheduled.add(playerId)) {
            return;
        }

        Bukkit.getScheduler().runTask(plugin, () -> {
            sweepScheduled.remove(playerId);
            if (player.isOnline()) {
                sweep(player);
            }
        });
    }

    // Crafting a recipe normally unlocks it. For a hidden alternate that
    // would quietly add the very duplicate book entry the consolidation
    // exists to prevent, so the unlock is refused - the recipe stays fully
    // craftable, it just never surfaces in the book.
    @EventHandler(ignoreCancelled = true)
    public void onRecipeDiscover(PlayerRecipeDiscoverEvent event) {
        if (CustomRecipes.getHiddenAlternates().contains(event.getRecipe())) {
            event.setCancelled(true);
        }
    }

    private void rebuildIndex() {
        index.clear();
        Set<NamespacedKey> hidden = CustomRecipes.getHiddenAlternates();
        Map<NamespacedKey, List<RecipeChoice>> ours = CustomRecipes.getRegisteredRecipes();

        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe recipe = it.next();
            if (!(recipe instanceof Keyed keyed)) {
                continue;
            }
            NamespacedKey key = keyed.getKey();
            if (hidden.contains(key)) {
                continue;
            }
            // The plugin's own recipes keep the ingredient list recorded when
            // they were built: the copy the server hands back here can lose a
            // custom matcher (the Warden Heart's, for one).
            List<RecipeChoice> ingredients = ours.containsKey(key) ? ours.get(key) : ingredientsOf(recipe);
            if (!ingredients.isEmpty()) {
                index.put(key, ingredients);
            }
        }
    }

    private static List<RecipeChoice> ingredientsOf(Recipe recipe) {
        List<RecipeChoice> choices = new ArrayList<>();
        if (recipe instanceof ShapedRecipe shaped) {
            addAll(choices, shaped.getChoiceMap().values());
        } else if (recipe instanceof ShapelessRecipe shapeless) {
            addAll(choices, shapeless.getChoiceList());
        } else if (recipe instanceof TransmuteRecipe transmute) {
            add(choices, transmute.getInput());
            add(choices, transmute.getMaterial());
        } else if (recipe instanceof CookingRecipe<?> cooking) {
            add(choices, cooking.getInputChoice());
        } else if (recipe instanceof StonecuttingRecipe cutting) {
            add(choices, cutting.getInputChoice());
        } else if (recipe instanceof SmithingRecipe smithing) {
            if (smithing instanceof SmithingTransformRecipe transform) {
                add(choices, transform.getTemplate());
            } else if (smithing instanceof SmithingTrimRecipe trim) {
                add(choices, trim.getTemplate());
            }
            add(choices, smithing.getBase());
            add(choices, smithing.getAddition());
        }
        return choices;
    }

    private static void addAll(List<RecipeChoice> choices, Collection<RecipeChoice> toAdd) {
        for (RecipeChoice choice : toAdd) {
            add(choices, choice);
        }
    }

    // Blank grid cells come back as null and an absent smithing template as
    // the empty choice - neither is something to hold.
    private static void add(List<RecipeChoice> choices, RecipeChoice choice) {
        if (choice != null && !choice.equals(RecipeChoice.empty()) && !choices.contains(choice)) {
            choices.add(choice);
        }
    }

    private void track(Player player) {
        Set<NamespacedKey> hidden = CustomRecipes.getHiddenAlternates();

        // Anyone who played on a build that registered every arrangement as
        // its own visible entry still carries those in their book; clear them
        // so the duplicates actually disappear rather than lingering forever
        // on existing players.
        List<NamespacedKey> staleAlternates = new ArrayList<>();
        for (NamespacedKey key : hidden) {
            if (player.hasDiscoveredRecipe(key)) {
                staleAlternates.add(key);
            }
        }
        if (!staleAlternates.isEmpty()) {
            player.undiscoverRecipes(staleAlternates);
        }

        Set<NamespacedKey> remaining = new HashSet<>(index.keySet());
        remaining.removeAll(player.getDiscoveredRecipes());
        undiscovered.put(player.getUniqueId(), remaining);
        sweep(player);
    }

    private void sweep(Player player) {
        Set<NamespacedKey> remaining = undiscovered.get(player.getUniqueId());
        if (remaining == null || remaining.isEmpty()) {
            return;
        }

        // Custom items are vanilla items underneath (the Heart is a Nether
        // Star, the Helmet a Netherite Helmet) but can't stand in for them in
        // any recipe, so they only count towards the recipes built to take
        // them. Everything else is boiled down once per sweep: the set of
        // item types held, for the plain by-type ingredients that make up
        // nearly every recipe, and one copy of each distinct stack for the
        // rest.
        Set<Material> plainTypes = EnumSet.noneOf(Material.class);
        Set<ItemStack> plainStacks = new HashSet<>();
        Set<ItemStack> allStacks = new HashSet<>();
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            ItemStack one = stack.asOne();
            allStacks.add(one);
            if (!CustomItems.isCustom(stack)) {
                plainTypes.add(stack.getType());
                plainStacks.add(one);
            }
        }
        if (allStacks.isEmpty()) {
            return;
        }

        List<NamespacedKey> unlocked = new ArrayList<>();
        for (Iterator<NamespacedKey> it = remaining.iterator(); it.hasNext(); ) {
            NamespacedKey key = it.next();
            List<RecipeChoice> ingredients = index.get(key);
            if (ingredients == null) {
                it.remove();
                continue;
            }
            boolean customOk = CustomRecipes.acceptsCustomItems(key);
            if (holdsAll(ingredients, customOk ? null : plainTypes, customOk ? allStacks : plainStacks)) {
                unlocked.add(key);
                it.remove();
            }
        }

        if (!unlocked.isEmpty()) {
            player.discoverRecipes(unlocked);
        }
    }

    // types is null when custom items count, which rules out the by-type
    // shortcut - a Warden Heart and a Nether Star share one.
    private static boolean holdsAll(List<RecipeChoice> ingredients, Set<Material> types, Set<ItemStack> stacks) {
        for (RecipeChoice ingredient : ingredients) {
            if (!holds(ingredient, types, stacks)) {
                return false;
            }
        }
        return true;
    }

    private static boolean holds(RecipeChoice ingredient, Set<Material> types, Set<ItemStack> stacks) {
        if (types != null && ingredient instanceof RecipeChoice.MaterialChoice byType) {
            for (Material material : byType.getChoices()) {
                if (types.contains(material)) {
                    return true;
                }
            }
            return false;
        }
        for (ItemStack stack : stacks) {
            if (ingredient.test(stack)) {
                return true;
            }
        }
        return false;
    }
}
