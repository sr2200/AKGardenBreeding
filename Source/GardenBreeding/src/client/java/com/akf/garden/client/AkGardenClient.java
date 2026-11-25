package com.akf.garden.client;

import com.akf.garden.AkGarden;
import com.akf.garden.client.mixin.ItemTintSourcesAccessor;
import com.akf.garden.client.mixin.SelectItemModelPropertiesAccessor;
import com.akf.garden.config.ConfigManager;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.network.AlmanacS2C;
import com.akf.garden.network.ConfigSyncS2C;
import com.akf.garden.network.RegistryS2C;
import com.akf.garden.network.ShowInfoS2C;
import com.akf.garden.network.SyncedRegistry;
import com.akf.garden.network.VarietiesS2C;
import com.akf.garden.registry.ModBlocks;
import com.akf.garden.registry.ModMenus;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.strain.Strain;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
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
		BlockColorRegistry.register(List.of(FlowerTint.INSTANCE), ModBlocks.DISPLAY_STAND);
		ItemTintSourcesAccessor.akGarden$idMapper().put(AkGarden.id("flower_color"), FlowerItemTint.CODEC);
		SelectItemModelPropertiesAccessor.akGarden$idMapper().put(AkGarden.id("strain"), FlowerStrainProperty.TYPE);
		BrushKinshipHint.init();
		MenuScreens.register(ModMenus.BREEDING_BED, BreedingBedScreen::new);
		MenuScreens.register(ModMenus.SEED_SHELF, SeedShelfScreen::new);

		// サーバーの設定のうち表示に要る値（設計書 8.3）。抜けたら自分の設定ファイルに戻す
		ClientPlayNetworking.registerGlobalReceiver(ConfigSyncS2C.TYPE, (payload, context) -> payload.applyOnClient());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ConfigManager.load());

		// サーバーから届く名前付き品種・登録品種の名簿・図鑑（設計書 6章）
		ClientPlayNetworking.registerGlobalReceiver(VarietiesS2C.TYPE, (payload, context) -> NamedVarieties.replace(payload.varieties()));
		ClientPlayNetworking.registerGlobalReceiver(RegistryS2C.TYPE, (payload, context) -> SyncedRegistry.replace(payload.entries()));
		ClientPlayNetworking.registerGlobalReceiver(AlmanacS2C.TYPE, (payload, context) ->
				context.client().gui.setScreen(new AlmanacScreen(payload.almanac())));
		ClientPlayNetworking.registerGlobalReceiver(ShowInfoS2C.TYPE, (payload, context) -> context.client().gui.setScreen(new ShowScreen(payload)));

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
