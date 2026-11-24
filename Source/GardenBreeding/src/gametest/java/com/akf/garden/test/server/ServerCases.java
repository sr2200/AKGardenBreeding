package com.akf.garden.test.server;

import com.akf.garden.AkGarden;
import net.fabricmc.loader.api.FabricLoader;

import java.util.List;

/** Every server case, in the order they run. Later stages add their cases here. */
public final class ServerCases {
	private ServerCases() {
	}

	public static List<ServerCase> all() {
		return List.of(
				new ServerCase("startup", helper -> {
					if (!FabricLoader.getInstance().isModLoaded(AkGarden.MOD_ID)) throw new AssertionError("ak_garden is not loaded");
				}));
	}
}
