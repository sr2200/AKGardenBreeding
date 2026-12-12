package com.akf.garden.compat.trade;

import com.akf.garden.AkGarden;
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

	/**
	 * 初期化（メインの初期化から、サーバーとクライアントの両方で）：どの切り花・株・種も売れる値付けを登録する（設計書 11.3）。
	 * 値付けの仕組みが無い古い Trade Expansion（0.3.22 より前）なら、ログに出して飛ばす（ほかの連携は動く）。
	 */
	public static void init() {
		if (!LOADED) return;
		try {
			TradeIntegration.registerValuations();
		} catch (LinkageError e) {
			AkGarden.LOGGER.warn("AK Trade Expansion is too old to price every cut flower, plant and seed (needs 0.3.22 or later): {}", e.toString());
		}
		// 村人の依頼のお題（設計書 11.4）。依頼の種類の仕組みが無い古い Trade Expansion（0.3.28 より前）なら飛ばす
		try {
			FlowerRequests.register();
		} catch (LinkageError e) {
			AkGarden.LOGGER.warn("AK Trade Expansion is too old for flower requests (needs 0.3.28 or later): {}", e.toString());
		}
	}

	/** 品評会の賞金（入っていなければ何もしない）。村の品評会の申し込みなら倍率を掛ける（設計書 7.4.2）。 */
	public static void prize(ServerPlayer player, Ribbon ribbon, boolean village) {
		if (LOADED) TradeIntegration.prize(player, ribbon, village);
	}
}
