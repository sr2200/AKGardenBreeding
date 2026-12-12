package com.akf.garden;

import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.block.ComposterMulch;
import com.akf.garden.breeding.FlowerClock;
import com.akf.garden.breeding.TraderOffers;
import com.akf.garden.item.AlmanacLectern;
import com.akf.garden.compat.trade.TradeCompat;
import com.akf.garden.command.GardenCommand;
import com.akf.garden.config.ConfigManager;
import com.akf.garden.config.ServerConfig;
import com.akf.garden.data.GardenData;
import com.akf.garden.network.ModPayloads;
import com.akf.garden.recipe.CutFlowerDyeRecipe;
import com.akf.garden.registry.ModBlockEntities;
import com.akf.garden.registry.ModBlocks;
import com.akf.garden.registry.ModCreativeTab;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.akf.garden.registry.ModMenus;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.show.GardenShow;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** AK Garden Breeding の入口（共通・サーバー）。 */
public class AkGarden implements ModInitializer {
	public static final String MOD_ID = "ak_garden";
	public static final Logger LOGGER = LoggerFactory.getLogger("AKGardenBreeding");

	@Override
	public void onInitialize() {
		ConfigManager.load();
		ModDataComponents.init();
		ModBlocks.init();
		ModItems.init();
		ModBlockEntities.init();
		ModMenus.init();
		ModStrains.init();
		ModCreativeTab.init();
		GardenData.init();
		ModPayloads.init();
		GardenAlmanac.init();
		GardenShow.init();
		FlowerClock.init();
		TraderOffers.init();
		ServerConfig.init();
		ComposterMulch.init();
		AlmanacLectern.init();
		TradeCompat.init();
		com.akf.garden.breeding.BeePollination.init();
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("cut_flower_dye"), CutFlowerDyeRecipe.SERIALIZER);
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("bouquet"), com.akf.garden.recipe.BouquetRecipe.BOUQUET_SERIALIZER);
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("flower_crown"), com.akf.garden.recipe.BouquetRecipe.CROWN_SERIALIZER);
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> GardenCommand.register(dispatcher));
		LOGGER.info("AK Garden Breeding loaded");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
