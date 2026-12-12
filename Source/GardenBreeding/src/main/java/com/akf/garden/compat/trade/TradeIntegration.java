package com.akf.garden.compat.trade;

import com.akf.garden.AkGarden;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.show.MarketValue;
import com.akf.garden.core.show.Rarity;
import com.akf.garden.core.show.Ribbon;
import com.akf.garden.data.GardenColors;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.akf.tradeexpansion.api.ItemValuation;
import com.akf.tradeexpansion.api.TradeExpansionApi;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * AK Trade Expansion との連携（設計書 11.2・11.3）。Trade Expansion の公開 API だけを使う。
 * このクラスは {@link TradeCompat#LOADED} の時だけ読み込む（入っていない時に読み込むと落ちる）。
 */
public final class TradeIntegration {
	private TradeIntegration() {
	}

	/** 品評会の賞金を現金で渡す（つないでいる人に。つないでいない人は、リボンと一緒に次につないだ時）。 */
	public static void prize(ServerPlayer player, Ribbon ribbon, boolean village) {
		long amount = GardenRules.prizeOf(ribbon, village);
		if (amount <= 0) return;
		TradeExpansionApi.giveCash(player, amount);
		player.sendSystemMessage(Component.translatable("message.ak_garden.show.prize", amount).withStyle(ChatFormatting.GOLD));
	}

	/**
	 * どの切り花・株・種も売れる商品（{@code any_cut_flower}・{@code any_plant}・{@code any_seeds}）の値付け（設計書 11.3）。
	 * クライアントの値段のプレビューも同じ答えを使うので、メインの初期化（サーバーとクライアントの両方）で呼ぶ。
	 */
	public static void registerValuations() {
		ItemValuation.register(AkGarden.id("any_cut_flower"), TradeIntegration::cutFlower);
		ItemValuation.register(AkGarden.id("any_plant"), stack -> genomeItem(stack, false));
		ItemValuation.register(AkGarden.id("any_seeds"), stack -> genomeItem(stack, true));
		ItemValuation.register(AkGarden.id("any_bouquet"), TradeIntegration::bouquet);
	}

	private static double cutFlower(ItemStack stack) {
		if (!stack.is(ModItems.CUT_FLOWER)) return -1;
		boolean registered = stack.getOrDefault(ModDataComponents.REGISTERED, 0) > 0;
		VarietyKey key = VarietyKey.parse(stack.get(ModDataComponents.VARIETY));
		if (key == null) return MarketValue.cutFlower(0, registered);
		int pigments = Math.max(0, GardenColors.get().pigmentsOf(key.color())); // a colour the table does not know counts as white
		Phenotype look = new Phenotype(pigments, key.depth(), key.form(), key.size(), key.pattern(), key.special());
		return MarketValue.cutFlower(Rarity.of(look), registered);
	}

	/** 花束・花冠（設計書 11.3）：花の倍率の合計 ×（1 ＋ 花束の点 ÷ 200）。 */
	private static double bouquet(ItemStack stack) {
		if (!stack.is(ModItems.BOUQUET) && !stack.is(ModItems.FLOWER_CROWN)) return -1;
		com.akf.garden.component.BouquetData data = stack.get(ModDataComponents.BOUQUET);
		if (data == null || data.flowers().isEmpty()) return -1;
		return com.akf.garden.item.Bouquets.marketValue(data);
	}

	private static double genomeItem(ItemStack stack, boolean seed) {
		if (!(stack.getItem() instanceof GenomeItem item) || item.isSeed() != seed) return -1;
		GenomeData data = stack.get(ModDataComponents.GENOME);
		if (data == null) return MarketValue.plant(0, 0, false);
		return MarketValue.plant(Rarity.of(Phenotype.of(data.genome())), data.visibleGeneration(), data.isRegistered());
	}
}
