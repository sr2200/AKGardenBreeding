package com.akf.garden.client;

import com.akf.garden.AkGarden;
import com.akf.garden.client.mixin.ItemTintSourcesAccessor;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.registry.ModMenus;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.strain.Strain;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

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
		MenuScreens.register(ModMenus.BREEDING_BED, BreedingBedScreen::new);
		MenuScreens.register(ModMenus.SEED_SHELF, SeedShelfScreen::new);

		// 目標の札を使うと、クライアントで書く画面を開く（設計書 4.9）。サーバー側の使い方は何もしない。
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (level.isClientSide() && stack.getItem() instanceof GoalTagItem) {
				Minecraft.getInstance().gui.setScreen(new GoalTagScreen(hand, GoalTagItem.goalOf(stack)));
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
	}
}
