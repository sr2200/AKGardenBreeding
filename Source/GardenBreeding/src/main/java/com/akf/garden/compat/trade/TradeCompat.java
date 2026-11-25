package com.akf.garden.compat.trade;

import com.akf.garden.core.show.Ribbon;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

/**
 * AK Trade Expansion が入っているかを見て、入っている時だけ {@link TradeIntegration} を呼ぶ入口（設計書 11章）。
 * このクラス自身は Trade Expansion のクラスを使わないので、いつ読み込んでもよい。
 */
public final class TradeCompat {
	public static final String MOD_ID = "ak_trade_expansion";
	public static final boolean LOADED = FabricLoader.getInstance().isModLoaded(MOD_ID);

	private TradeCompat() {
	}

	/** 品評会の賞金（入っていなければ何もしない）。 */
	public static void prize(ServerPlayer player, Ribbon ribbon) {
		if (LOADED) TradeIntegration.prize(player, ribbon);
	}
}
