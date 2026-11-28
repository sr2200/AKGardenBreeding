package com.akf.garden.network;

import com.akf.garden.AkGarden;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * クライアントだけの設定のうち、サーバーが文を作るのに要るもの（設計書 8.4）：虫めがねの結果の出し先と、遺伝子の見せ方。
 * つないだ時と変えた時にクライアントから送る。サーバーはつないでいる間だけ覚え、伝えてこない人には既定の出し方で出す。
 *
 * @param magnifierOverlay 虫めがねの結果を画面の下に短く出す（{@code false} なら会話の欄）
 * @param geneWords        遺伝子を言葉で見せる（{@code false} なら記号）
 */
public record ClientPrefsC2S(boolean magnifierOverlay, boolean geneWords) implements CustomPacketPayload {
	public static final Type<ClientPrefsC2S> TYPE = new Type<>(AkGarden.id("client_prefs"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ClientPrefsC2S> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, ClientPrefsC2S::magnifierOverlay,
			ByteBufCodecs.BOOL, ClientPrefsC2S::geneWords,
			ClientPrefsC2S::new);

	/** 既定の出し方（会話の欄・記号）。 */
	public static final ClientPrefsC2S DEFAULT = new ClientPrefsC2S(false, false);

	private static final Map<UUID, ClientPrefsC2S> PREFS = new ConcurrentHashMap<>();

	public static void init() {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PREFS.remove(handler.getPlayer().getUUID()));
	}

	/** その人の出し方。 */
	public static ClientPrefsC2S of(ServerPlayer player) {
		return PREFS.getOrDefault(player.getUUID(), DEFAULT);
	}

	void handle(ServerPlayer player) {
		PREFS.put(player.getUUID(), this);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
