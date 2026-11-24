package com.akf.garden.client;

import com.akf.garden.AkGarden;
import com.akf.garden.client.mixin.ItemTintSourcesAccessor;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.strain.Strain;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;

import java.util.List;

/** AK Garden Breeding の入口（クライアント。描画・着色・画面）。 */
public class AkGardenClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		for (Strain strain : ModStrains.all()) {
			BlockColorRegistry.register(List.of(FlowerTint.INSTANCE), strain.block());
		}
		ItemTintSourcesAccessor.akGarden$idMapper().put(AkGarden.id("flower_color"), FlowerItemTint.CODEC);
		BrushKinshipHint.init();
	}
}
