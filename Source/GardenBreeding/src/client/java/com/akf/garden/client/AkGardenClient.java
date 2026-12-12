package com.akf.garden.client;

import com.akf.garden.AkGarden;
import com.akf.garden.client.config.ClientConfig;
import com.akf.garden.config.ConfigManager;
import com.akf.garden.data.GardenColors;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.menu.BreedingBedMenu;
import com.akf.garden.menu.SeedShelfMenu;
import com.akf.garden.network.AlmanacS2C;
import com.akf.garden.network.ColorMapS2C;
import com.akf.garden.network.ConfigSyncS2C;
import com.akf.garden.network.NoticeS2C;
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
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** AK Garden Breeding の入口（クライアント。描画・着色・画面）。 */
public class AkGardenClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// クライアントだけの設定（設計書 8.4）。つないだら、サーバーが文を作るのに要る分を伝える
		ClientConfig.load();
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ClientConfig.sendPrefs());
		ClientPlayNetworking.registerGlobalReceiver(NoticeS2C.TYPE, (payload, context) -> ClientNotices.show(payload));
		// 花びら（tintindex 0）と葉のつや（tintindex 1）。挿した切り花は葉が無いので花びらだけ（設計書 5.4）
		for (Strain strain : ModStrains.all()) {
			BlockColorRegistry.register(List.of(FlowerTint.INSTANCE, LeafGloss.INSTANCE), strain.block());
			if (ModBlocks.stuckFor(strain.id()) != null) BlockColorRegistry.register(List.of(FlowerTint.INSTANCE), ModBlocks.stuckFor(strain.id()));
		}
		BlockColorRegistry.register(List.of(FlowerTint.INSTANCE, LeafGloss.INSTANCE), ModBlocks.DISPLAY_STAND);
		BlockColorRegistry.register(VaseTint.all(com.akf.garden.core.show.BouquetScoring.MAX_FLOWERS), ModBlocks.FLOWER_VASE);
		// アイテムモデルの着色の種類と、選び分けの種類（26.4 からクライアントのレジストリ）
		Registry.register(BuiltInClientRegistries.ITEM_TINT_SOURCE_TYPE, AkGarden.id("flower_color"), FlowerItemTint.CODEC);
		Registry.register(BuiltInClientRegistries.ITEM_TINT_SOURCE_TYPE, AkGarden.id("ribbon_color"), RibbonColorTint.CODEC);
		Registry.register(BuiltInClientRegistries.ITEM_TINT_SOURCE_TYPE, AkGarden.id("bouquet_color"), BouquetTint.CODEC);
		Registry.register(BuiltInClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE, AkGarden.id("bouquet_size"), BouquetSizeProperty.TYPE);
		Registry.register(BuiltInClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE, AkGarden.id("strain"), FlowerStrainProperty.TYPE);
		Registry.register(BuiltInClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE, AkGarden.id("ribbon_emblem"), RibbonEmblemProperty.TYPE);
		BrushKinshipHint.init();
		// 26.4 から、画面はクライアントのレジストリに入れる
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(ModMenus.BREEDING_BED),
				(MenuScreens.ScreenConstructor<BreedingBedMenu, BreedingBedScreen>) BreedingBedScreen::new);
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(ModMenus.SEED_SHELF),
				(MenuScreens.ScreenConstructor<SeedShelfMenu, SeedShelfScreen>) SeedShelfScreen::new);

		// サーバーの設定のうち表示に要る値（設計書 8.3）。抜けたら自分の設定ファイルに戻す
		ClientPlayNetworking.registerGlobalReceiver(ConfigSyncS2C.TYPE, (payload, context) -> payload.applyOnClient());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ConfigManager.load();
			GardenColors.replace(null);
		});

		// サーバーから届く色の表（設計書 9.5）・名前付き品種・登録品種の名簿・図鑑（設計書 6章）
		ClientPlayNetworking.registerGlobalReceiver(ColorMapS2C.TYPE, (payload, context) -> payload.applyOnClient());
		ClientPlayNetworking.registerGlobalReceiver(VarietiesS2C.TYPE, (payload, context) -> NamedVarieties.replace(payload.varieties()));
		ClientPlayNetworking.registerGlobalReceiver(RegistryS2C.TYPE, (payload, context) -> SyncedRegistry.replace(payload.entries()));
		ClientPlayNetworking.registerGlobalReceiver(AlmanacS2C.TYPE, (payload, context) ->
				context.client().gui.setScreen(AlmanacScreen.of(payload, context.client().gui.screen())));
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
