package com.akf.garden.compat.trade;

import com.akf.garden.breeding.GardenRules;
import com.akf.garden.core.show.Ribbon;
import com.akf.tradeexpansion.api.TradeExpansionApi;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * AK Trade Expansion との連携（設計書 11.2）。Trade Expansion の公開 API だけを使う。
 * このクラスは {@link TradeCompat#LOADED} の時だけ読み込む（入っていない時に読み込むと落ちる）。
 */
public final class TradeIntegration {
	private TradeIntegration() {
	}

	/** 品評会の賞金を現金で渡す（つないでいる人に。つないでいない人は、リボンと一緒に次につないだ時）。 */
	public static void prize(ServerPlayer player, Ribbon ribbon) {
		long amount = GardenRules.prizeOf(ribbon);
		if (amount <= 0) return;
		TradeExpansionApi.giveCash(player, amount);
		player.sendSystemMessage(Component.translatable("message.ak_garden.show.prize", amount).withStyle(ChatFormatting.GOLD));
	}
}
