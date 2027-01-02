package com.example.examplemod;

import com.example.examplemod.rootimpact.AnimalTransportHandler;
import com.example.examplemod.rootimpact.CombatModifierHandler;
import com.example.examplemod.rootimpact.PlayerWeightHandler;
import com.example.examplemod.rootimpact.WeightPenaltySystem;
import com.example.examplemod.rootimpact.WeightRegistry;
import com.example.examplemod.rootimpact.creative.CreativeLimitData;
import com.example.examplemod.rootimpact.creative.CreativeLimitHandler;
import com.example.examplemod.rootimpact.enderchest.EnderChestHandler;
import com.example.examplemod.rootimpact.food.FoodItems;
import com.example.examplemod.rootimpact.food.FoodSpoilageData;
import com.example.examplemod.rootimpact.food.FoodSpoilageManager;
import com.example.examplemod.rootimpact.food.FoodSpoilageRegistry;
import com.example.examplemod.rootimpact.food.PumpkinPieStackSizeHandler;
import com.example.examplemod.rootimpact.repair.RepairCountComponent;
import com.example.examplemod.rootimpact.repair.RepairHandler;
import com.example.examplemod.rootimpact.tagri.TagRiComponent;
import com.example.examplemod.rootimpact.tagri.TagRiHandler;
import com.example.examplemod.rootimpact.tagri.TotemUsesComponent;
import com.example.examplemod.rootimpact.tagri.EvokerTotemDropHandler;
import com.example.examplemod.rootimpact.trade.TradeFilter;
import com.example.examplemod.rootimpact.trade.TradeManager;
import com.example.examplemod.rootimpact.vanish.VanishHandler;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.world.entity.animal.frog.Tadpole;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(ExampleMod.MODID)
public class ExampleMod {
    public static final String MODID = "examplemod";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ExampleMod(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("Root Impact: конструктор мода — начало инициализации.");

        modEventBus.addListener(this::commonSetup);

        NeoForge.EVENT_BUS.register(new PlayerWeightHandler());
        NeoForge.EVENT_BUS.register(new WeightPenaltySystem());
        NeoForge.EVENT_BUS.register(new AnimalTransportHandler());

        NeoForge.EVENT_BUS.register(new CombatModifierHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.JuggernautArmorHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.loot.LootRestrictionHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.loot.DrownedTridentHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.armor.ArmorSetBonusHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.armor.GroupUnityHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.PlayerDataKeys());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.tagri.TagRiCreativeHandler());
        modEventBus.addListener(com.example.examplemod.rootimpact.ItemTweaks::onModifyDefaultComponents);

        NeoForge.EVENT_BUS.register(new RepairHandler());
        NeoForge.EVENT_BUS.register(new TradeManager());
        NeoForge.EVENT_BUS.register(new EnderChestHandler());
        NeoForge.EVENT_BUS.register(new FoodSpoilageManager());
        NeoForge.EVENT_BUS.register(new PumpkinPieStackSizeHandler());
        NeoForge.EVENT_BUS.register(new CreativeLimitHandler());
        NeoForge.EVENT_BUS.register(new VanishHandler());
        NeoForge.EVENT_BUS.register(new TagRiHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.structure.EndCityShipRewardHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.sigil.SigilCommands.Events());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.scars.ScarCommands.Events());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.scars.ScarNetworking.Events());
        NeoForge.EVENT_BUS.register(new EvokerTotemDropHandler());

        RepairCountComponent.register(modEventBus);
        FoodSpoilageData.register(modEventBus);
        CreativeLimitData.register(modEventBus);
        TagRiComponent.register(modEventBus);
        TotemUsesComponent.register(modEventBus);
        FoodItems.register(modEventBus);
        com.example.examplemod.rootimpact.content.ModContent.register(modEventBus);
        com.example.examplemod.rootimpact.armor.lastchance.LastChanceContent.register(modEventBus);
        com.example.examplemod.rootimpact.compat.avatar.GnosisContent.register(modEventBus);
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.compat.avatar.AvatarCompat.Events());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.compat.avatar.AvatarGhostGate.Events());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.compat.avatar.AvatarAccessManager());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.content.CorrosionHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.forensics.PlayerTrails());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.forensics.InteractionLogHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.content.RevelationClouds());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.MineralDeathDropHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.lives.LivesHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.lives.GhostHandler());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.creative.CreativeLimitHealthGuard());
        NeoForge.EVENT_BUS.register(new com.example.examplemod.rootimpact.armor.lastchance.LastChanceHandler());

        com.example.examplemod.rootimpact.loot.LootRestrictionHandler.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.SERVER, RootImpactConfig.SERVER_SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, RootImpactConfig.CLIENT_SPEC);
        LOGGER.info("Root Impact: инициализация завершена.");
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("Root Impact: commonSetup — начало.");
        Tadpole.ticksToBeFrog = Tadpole.ticksToBeFrog * 3;
        LOGGER.info("Root Impact: Tadpole.ticksToBeFrog = {} (взросление головастика в 3 раза медленнее).", Tadpole.ticksToBeFrog);
        LOGGER.info("Root Impact: замедление возраста АКТИВНО — взросление детёнышей и breeding cooldown ×3 медленнее.");
        WeightRegistry.init();
        FoodSpoilageRegistry.init();
        event.enqueueWork(() -> {
            com.example.examplemod.rootimpact.food.FoodSpoilageRegistry.auditAllFoods();
            com.example.examplemod.rootimpact.compat.avatar.AvatarCompat.init();
            TradeFilter.apply();
        });
        LOGGER.info("Root Impact: commonSetup — завершён.");
    }
}
