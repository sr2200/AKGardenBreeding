package com.akf.garden;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** AK Garden Breeding の入口（共通・サーバー）。 */
public class AkGarden implements ModInitializer {
	public static final String MOD_ID = "ak_garden";
	public static final Logger LOGGER = LoggerFactory.getLogger("AKGardenBreeding");

	@Override
	public void onInitialize() {
		LOGGER.info("AK Garden Breeding loaded");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
