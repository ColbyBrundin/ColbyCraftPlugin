package com.example.vanillakfc.listeners;

import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Vanilla Fortune on ore-type blocks (coal, copper, diamond, emerald, gold,
 * iron, lapis, nether gold, nether quartz, amethyst clusters) picks a
 * multiplier of 1..level+1 via {@code minecraft:ore_drops}, roughly uniform
 * after clamping a negative roll to zero. This replaces that with an
 * explicit probability table per level. Blocks using a different bonus
 * formula (redstone, glowstone, etc.) are untouched here; the crops among
 * them are handled separately by {@link CropFortuneListener}, which takes
 * Fortune off them entirely.
 *
 * <p>Lapis Ore is a special case: unlike the other ores here (which vanilla
 * already drops as a flat 1 without Fortune), vanilla gives it a randomized
 * 4-9 base with no Fortune at all. That base is flattened to 1 here too, so
 * it behaves like every other ore in this list - Fortune is what scales the
 * count, not the base roll.
 */
public final class FortuneLootListener implements Listener {

    private static final Set<Material> FORTUNE_ORE_DROPS = EnumSet.of(
            Material.AMETHYST_CLUSTER,
            Material.COAL_ORE, Material.DEEPSLATE_COAL_ORE,
            Material.COPPER_ORE, Material.DEEPSLATE_COPPER_ORE,
            Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE,
            Material.EMERALD_ORE, Material.DEEPSLATE_EMERALD_ORE,
            Material.GOLD_ORE, Material.DEEPSLATE_GOLD_ORE,
            Material.IRON_ORE, Material.DEEPSLATE_IRON_ORE,
            Material.LAPIS_ORE, Material.DEEPSLATE_LAPIS_ORE,
            Material.NETHER_GOLD_ORE, Material.NETHER_QUARTZ_ORE
    );

    private static final Set<Material> LAPIS_ORE = EnumSet.of(Material.LAPIS_ORE, Material.DEEPSLATE_LAPIS_ORE);
    private static final int LAPIS_BASE_DROP_COUNT = 1;

    // Cumulative probabilities for multiplier = index + 1, per Fortune level.
    private static final double[][] CUMULATIVE_CHANCE = {
            {0.60, 1.00},             // Fortune I:   1x 60%, 2x 40%
            {0.40, 0.90, 1.00},       // Fortune II:  1x 40%, 2x 50%, 3x 10%
            {0.20, 0.80, 0.90, 1.00}, // Fortune III: 1x 20%, 2x 60%, 3x 10%, 4x 10%
    };

    @EventHandler(ignoreCancelled = true)
    public void onBlockDropItem(BlockDropItemEvent event) {
        BlockState state = event.getBlockState();
        Material blockType = state.getType();
        if (!FORTUNE_ORE_DROPS.contains(blockType)) return;

        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        ItemMeta meta = tool.getItemMeta();
        if (meta == null) return;
        if (meta.getEnchantLevel(Enchantment.SILK_TOUCH) > 0) return;

        int fortuneLevel = meta.getEnchantLevel(Enchantment.FORTUNE);
        boolean lapis = LAPIS_ORE.contains(blockType);

        if (fortuneLevel <= 0) {
            // No Fortune: vanilla's own base is kept, except lapis, which is flattened to 1.
            if (lapis) {
                setTotals(event, state, Map.of(Material.LAPIS_LAZULI, LAPIS_BASE_DROP_COUNT));
            }
            return;
        }
        if (fortuneLevel > CUMULATIVE_CHANCE.length) {
            return; // above Fortune III (commands only): vanilla's formula
        }

        // The drops in the event already carry vanilla's Fortune, so the base is
        // re-rolled from the block's own loot table with Fortune taken off the
        // tool. Then that base, whatever it is (copper's 2-5, amethyst's 4,
        // everyone else's 1), is multiplied. Setting the count straight to the
        // table's number, as this listener used to, made Fortune worse than no
        // Fortune on blocks whose base is more than 1.
        Map<Material, Integer> base = new EnumMap<>(Material.class);
        if (lapis) {
            base.put(Material.LAPIS_LAZULI, LAPIS_BASE_DROP_COUNT);
        } else {
            ItemStack withoutFortune = tool.clone();
            withoutFortune.removeEnchantment(Enchantment.FORTUNE);
            for (ItemStack drop : state.getDrops(withoutFortune, player)) {
                base.merge(drop.getType(), drop.getAmount(), Integer::sum);
            }
        }

        // One roll per break, as vanilla's ore_drops makes one roll per drop.
        int multiplier = rollMultiplier(fortuneLevel);
        base.replaceAll((material, amount) -> amount * multiplier);
        setTotals(event, state, base);
    }

    /**
     * Makes the break drop exactly {@code wanted} of each material: the first
     * stack of a material takes its whole total, further stacks of it are
     * removed, and anything with no stack to carry it is dropped directly.
     */
    private static void setTotals(BlockDropItemEvent event, BlockState state, Map<Material, Integer> totals) {
        Map<Material, Integer> wanted = new EnumMap<>(Material.class);
        wanted.putAll(totals);
        for (Iterator<Item> items = event.getItems().iterator(); items.hasNext(); ) {
            Item item = items.next();
            ItemStack stack = item.getItemStack();
            int remaining = wanted.getOrDefault(stack.getType(), 0);
            if (remaining <= 0) {
                items.remove();
                continue;
            }
            wanted.put(stack.getType(), 0);
            stack.setAmount(remaining);
            item.setItemStack(stack);
        }
        for (Map.Entry<Material, Integer> shortfall : wanted.entrySet()) {
            if (shortfall.getValue() <= 0) continue;
            state.getWorld().dropItemNaturally(
                    state.getLocation().add(0.5, 0.5, 0.5),
                    new ItemStack(shortfall.getKey(), shortfall.getValue()));
        }
    }

    private static int rollMultiplier(int fortuneLevel) {
        double[] cumulative = CUMULATIVE_CHANCE[fortuneLevel - 1];
        double roll = ThreadLocalRandom.current().nextDouble();
        for (int i = 0; i < cumulative.length; i++) {
            if (roll < cumulative[i]) {
                return i + 1;
            }
        }
        return cumulative.length;
    }
}
