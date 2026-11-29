package com.example.vanillakfc;

import com.example.vanillakfc.advancements.Advancements;
import com.example.vanillakfc.items.CustomGiveCommand;
import com.example.vanillakfc.listeners.AnvilRenameListener;
import com.example.vanillakfc.listeners.CustomItemGuardListener;
import com.example.vanillakfc.listeners.WardenHelmetListener;
import com.example.vanillakfc.listeners.AnvilRepairListener;
import com.example.vanillakfc.listeners.BeaconListener;
import com.example.vanillakfc.listeners.BedExplosionListener;
import com.example.vanillakfc.listeners.BreedingGrowthListener;
import com.example.vanillakfc.listeners.ChargedCreeperDeathMessageListener;
import com.example.vanillakfc.listeners.ChargedCreeperKillListener;
import com.example.vanillakfc.listeners.CatLivesListener;
import com.example.vanillakfc.listeners.CreeperBehaviorTask;
import com.example.vanillakfc.listeners.CreeperListener;
import com.example.vanillakfc.listeners.ConcretePowderListener;
import com.example.vanillakfc.listeners.CropFortuneListener;
import com.example.vanillakfc.listeners.CropGrowthListener;
import com.example.vanillakfc.debug.LightLevelDebug;
import com.example.vanillakfc.listeners.DeathDropListener;
import com.example.vanillakfc.listeners.DeathMilestoneListener;
import com.example.vanillakfc.listeners.DeepQuiverListener;
import com.example.vanillakfc.listeners.DiamondTradePriceListener;
import com.example.vanillakfc.listeners.DragonFightListener;
import com.example.vanillakfc.listeners.DrownedTridentListener;
import com.example.vanillakfc.listeners.DurabilityListener;
import com.example.vanillakfc.listeners.ElytraEnchantListener;
import com.example.vanillakfc.listeners.EndCityLootListener;
import com.example.vanillakfc.listeners.EnderChestShulkerListener;
import com.example.vanillakfc.listeners.EndermanDodgeSoundPackListener;
import com.example.vanillakfc.listeners.EndermanListener;
import com.example.vanillakfc.listeners.FishingLootListener;
import com.example.vanillakfc.listeners.FoodSaturationListener;
import com.example.vanillakfc.listeners.FortuneLootListener;
import com.example.vanillakfc.listeners.MobHealthDisplayListener;
import com.example.vanillakfc.listeners.HappyGhastListener;
import com.example.vanillakfc.listeners.HeldTorchLightListener;
import com.example.vanillakfc.listeners.HorseHealthListener;
import com.example.vanillakfc.listeners.IronGolemListener;
import com.example.vanillakfc.listeners.LightningListener;
import com.example.vanillakfc.listeners.MaceDamageListener;
import com.example.vanillakfc.listeners.MobXpListener;
import com.example.vanillakfc.listeners.NetherPortalScaleListener;
import com.example.vanillakfc.listeners.NetherRoofVoidDamageListener;
import com.example.vanillakfc.listeners.PetHealthDisplayListener;
import com.example.vanillakfc.listeners.PetAmbientSoundTask;
import com.example.vanillakfc.listeners.PodSpawnCooldownListener;
import com.example.vanillakfc.listeners.RecipeDiscoveryListener;
import com.example.vanillakfc.listeners.SharperFangsListener;
import com.example.vanillakfc.listeners.ShulkerDuplicationListener;
import com.example.vanillakfc.listeners.ShieldBreakListener;
import com.example.vanillakfc.listeners.SkeletonListener;
import com.example.vanillakfc.listeners.SleepStreakListener;
import com.example.vanillakfc.listeners.WallhacksListener;
import com.example.vanillakfc.listeners.SpearDamageListener;
import com.example.vanillakfc.listeners.SpiderListener;
import com.example.vanillakfc.listeners.TamedWolfListener;
import com.example.vanillakfc.listeners.UnbreakingListener;
import com.example.vanillakfc.listeners.VillagerTradeListener;
import com.example.vanillakfc.listeners.WeaponStatListener;
import com.example.vanillakfc.listeners.WolfGuardListener;
import com.example.vanillakfc.listeners.XpCapListener;
import com.example.vanillakfc.listeners.ZombiePodListener;
import com.example.vanillakfc.recipes.CustomRecipes;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

public class VanillaKFC extends JavaPlugin {

    private CreeperBehaviorTask creeperBehaviorTask;
    private EndermanDodgeSoundPackListener endermanDodgeSoundPackListener;
    private LightningListener lightningListener;
    private NetherRoofVoidDamageListener netherRoofVoidDamageListener;
    private ConcretePowderListener concretePowderListener;
    private PetHealthDisplayListener petHealthDisplayListener;
    private PetAmbientSoundTask petAmbientSoundTask;
    private HappyGhastListener happyGhastListener;
    private CatLivesListener catLivesListener;
    private BeaconListener beaconListener;
    private DragonFightListener dragonFightListener;
    private SkeletonListener skeletonListener;
    private TamedWolfListener tamedWolfListener;
    private WolfGuardListener wolfGuardListener;
    private MobHealthDisplayListener mobHealthDisplayListener;
    private RecipeDiscoveryListener recipeDiscoveryListener;
    private SleepStreakListener sleepStreakListener;
    private XpCapListener xpCapListener;
    private WardenHelmetListener wardenHelmetListener;
    private LightLevelDebug lightLevelDebug;
    private HeldTorchLightListener heldTorchLightListener;

    @Override
    public void onEnable() {
        Advancements advancements = new Advancements(this);
        getServer().getPluginManager().registerEvents(new DeathDropListener(this), this);
        getServer().getPluginManager().registerEvents(new DurabilityListener(), this);
        getServer().getPluginManager().registerEvents(new BedExplosionListener(), this);
        getServer().getPluginManager().registerEvents(new CreeperListener(), this);
        getServer().getPluginManager().registerEvents(new IronGolemListener(), this);
        HorseHealthListener horseHealthListener = new HorseHealthListener(getLogger());
        getServer().getPluginManager().registerEvents(horseHealthListener, this);
        horseHealthListener.convertLoaded();
        getServer().getPluginManager().registerEvents(new EndermanListener(this), this);
        getServer().getPluginManager().registerEvents(new DrownedTridentListener(), this);
        getServer().getPluginManager().registerEvents(new SpiderListener(), this);
        getServer().getPluginManager().registerEvents(new ZombiePodListener(), this);
        getServer().getPluginManager().registerEvents(new PodSpawnCooldownListener(), this);
        skeletonListener = new SkeletonListener(this);
        getServer().getPluginManager().registerEvents(skeletonListener, this);
        skeletonListener.start();
        getServer().getPluginManager().registerEvents(new WeaponStatListener(), this);
        getServer().getPluginManager().registerEvents(new ElytraEnchantListener(), this);
        getServer().getPluginManager().registerEvents(new MaceDamageListener(), this);
        getServer().getPluginManager().registerEvents(new DeepQuiverListener(), this);
        getServer().getPluginManager().registerEvents(new ShieldBreakListener(this), this);
        getServer().getPluginManager().registerEvents(new SpearDamageListener(), this);
        getServer().getPluginManager().registerEvents(new AnvilRepairListener(this, advancements), this);
        getServer().getPluginManager().registerEvents(new AnvilRenameListener(), this);
        getServer().getPluginManager().registerEvents(new CustomItemGuardListener(), this);
        wardenHelmetListener = new WardenHelmetListener(this);
        getServer().getPluginManager().registerEvents(wardenHelmetListener, this);
        wardenHelmetListener.start();
        getServer().getPluginManager().registerEvents(new VillagerTradeListener(this), this);
        DiamondTradePriceListener diamondTradePriceListener = new DiamondTradePriceListener(this);
        getServer().getPluginManager().registerEvents(diamondTradePriceListener, this);
        diamondTradePriceListener.migrateLoaded();
        SharperFangsListener sharperFangsListener = new SharperFangsListener(this);
        getServer().getPluginManager().registerEvents(sharperFangsListener, this);
        sharperFangsListener.convertLoaded();
        xpCapListener = new XpCapListener(this);
        getServer().getPluginManager().registerEvents(xpCapListener, this);
        xpCapListener.start();
        getServer().getPluginManager().registerEvents(new MobXpListener(), this);
        sleepStreakListener = new SleepStreakListener(this, advancements);
        getServer().getPluginManager().registerEvents(sleepStreakListener, this);
        sleepStreakListener.start();

        lightLevelDebug = new LightLevelDebug(this);
        getServer().getPluginManager().registerEvents(lightLevelDebug, this);
        // Paper plugins have no commands: block and no getCommand(); the
        // registrar event is where a command tree gets handed over, and it
        // re-fires on /reload so it has to be a handler, not a one-off call.
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(lightLevelDebug.buildCommand(),
                    "Toggle a private overlay marking nearby spots dark enough for hostile mobs to spawn.");
            event.registrar().register(CustomGiveCommand.build(),
                    "Give the plugin's custom items, e.g. /customgive @s vanillakfc:warden_helmet.");
        });
        lightLevelDebug.start();
        getServer().getPluginManager().registerEvents(new CropGrowthListener(), this);
        getServer().getPluginManager().registerEvents(new FoodSaturationListener(), this);
        getServer().getPluginManager().registerEvents(new BreedingGrowthListener(), this);
        getServer().getPluginManager().registerEvents(new NetherPortalScaleListener(), this);
        getServer().getPluginManager().registerEvents(new FishingLootListener(), this);
        getServer().getPluginManager().registerEvents(new FortuneLootListener(), this);
        getServer().getPluginManager().registerEvents(new CropFortuneListener(), this);
        getServer().getPluginManager().registerEvents(new EndCityLootListener(), this);
        getServer().getPluginManager().registerEvents(new DeathMilestoneListener(this, advancements), this);
        getServer().getPluginManager().registerEvents(new ChargedCreeperKillListener(advancements), this);
        getServer().getPluginManager().registerEvents(new WallhacksListener(advancements), this);
        getServer().getPluginManager().registerEvents(new ChargedCreeperDeathMessageListener(), this);
        getServer().getPluginManager().registerEvents(new EnderChestShulkerListener(), this);
        getServer().getPluginManager().registerEvents(new ShulkerDuplicationListener(), this);
        CustomRecipes.registerAll(this, getLogger());

        // Must come after registerAll - it reads the registry that call fills.
        recipeDiscoveryListener = new RecipeDiscoveryListener(this);
        getServer().getPluginManager().registerEvents(recipeDiscoveryListener, this);
        recipeDiscoveryListener.start();

        creeperBehaviorTask = new CreeperBehaviorTask(this);
        getServer().getPluginManager().registerEvents(creeperBehaviorTask, this);
        creeperBehaviorTask.start();

        getServer().getPluginManager().registerEvents(new UnbreakingListener(), this);

        heldTorchLightListener = new HeldTorchLightListener(this);
        getServer().getPluginManager().registerEvents(heldTorchLightListener, this);
        heldTorchLightListener.start();

        endermanDodgeSoundPackListener = new EndermanDodgeSoundPackListener();
        getServer().getPluginManager().registerEvents(endermanDodgeSoundPackListener, this);
        endermanDodgeSoundPackListener.start(this, getFile());

        lightningListener = new LightningListener(this);
        lightningListener.start();

        netherRoofVoidDamageListener = new NetherRoofVoidDamageListener(this);
        netherRoofVoidDamageListener.start();

        concretePowderListener = new ConcretePowderListener(this, advancements);
        concretePowderListener.start();

        petHealthDisplayListener = new PetHealthDisplayListener(this);
        getServer().getPluginManager().registerEvents(petHealthDisplayListener, this);
        petHealthDisplayListener.start();

        petAmbientSoundTask = new PetAmbientSoundTask(this);
        petAmbientSoundTask.start();

        tamedWolfListener = new TamedWolfListener(this);
        getServer().getPluginManager().registerEvents(tamedWolfListener, this);
        tamedWolfListener.start();
        wolfGuardListener = new WolfGuardListener(this);
        getServer().getPluginManager().registerEvents(wolfGuardListener, this);
        wolfGuardListener.start();

        mobHealthDisplayListener = new MobHealthDisplayListener(this);
        getServer().getPluginManager().registerEvents(mobHealthDisplayListener, this);
        mobHealthDisplayListener.removeStrandedLabels();
        mobHealthDisplayListener.start();

        catLivesListener = new CatLivesListener(this);
        getServer().getPluginManager().registerEvents(catLivesListener, this);
        catLivesListener.start();

        happyGhastListener = new HappyGhastListener(this);
        happyGhastListener.start();

        beaconListener = new BeaconListener(this);
        getServer().getPluginManager().registerEvents(beaconListener, this);
        beaconListener.start();

        dragonFightListener = new DragonFightListener(this);
        getServer().getPluginManager().registerEvents(dragonFightListener, this);
        dragonFightListener.start();

        getLogger().info("Unbreaking datapack " + UnbreakingDatapack.describe() + ".");
        getLogger().info("VanillaKFC has been enabled!");
    }

    @Override
    public void onDisable() {
        if (creeperBehaviorTask != null) {
            creeperBehaviorTask.stop();
        }
        if (endermanDodgeSoundPackListener != null) {
            endermanDodgeSoundPackListener.stop();
        }
        if (lightningListener != null) {
            lightningListener.stop();
        }
        if (netherRoofVoidDamageListener != null) {
            netherRoofVoidDamageListener.stop();
        }
        if (concretePowderListener != null) {
            concretePowderListener.stop();
        }
        if (petAmbientSoundTask != null) {
            petAmbientSoundTask.stop();
        }
        if (petHealthDisplayListener != null) {
            petHealthDisplayListener.stop();
        }
        if (wolfGuardListener != null) {
            wolfGuardListener.stop();
        }
        if (tamedWolfListener != null) {
            tamedWolfListener.stop();
        }
        if (mobHealthDisplayListener != null) {
            mobHealthDisplayListener.stop();
        }
        if (catLivesListener != null) {
            catLivesListener.stop();
        }
        if (happyGhastListener != null) {
            happyGhastListener.stop();
        }
        if (beaconListener != null) {
            beaconListener.stop();
        }
        if (dragonFightListener != null) {
            dragonFightListener.stop();
        }
        if (skeletonListener != null) {
            skeletonListener.stop();
        }
        if (sleepStreakListener != null) {
            sleepStreakListener.stop();
        }
        if (lightLevelDebug != null) {
            lightLevelDebug.stop();
        }
        if (recipeDiscoveryListener != null) {
            recipeDiscoveryListener.stop();
        }
        if (xpCapListener != null) {
            xpCapListener.stop();
        }
        if (heldTorchLightListener != null) {
            heldTorchLightListener.stop();
        }
        if (wardenHelmetListener != null) {
            wardenHelmetListener.stop();
        }
        getLogger().info("VanillaKFC has been disabled!");
    }
}
