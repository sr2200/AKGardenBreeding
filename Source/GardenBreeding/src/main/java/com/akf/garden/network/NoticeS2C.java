package com.akf.garden.network;

import com.akf.garden.AkGarden;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * 知らせ（設計書 6.1・8.4）：画面の下に出す文・会話の欄に出す文・鳴らす音。どれを出すかは、クライアントだけの設定
 * （{@code notify.overlay}・{@code notify.chat}・{@code notify.sound}）でクライアントが決める。
 */
public record NoticeS2C(Optional<Component> overlay, Optional<Component> chat, int sound) implements CustomPacketPayload {
	public static final Type<NoticeS2C> TYPE = new Type<>(AkGarden.id("notice"));
	public static final StreamCodec<RegistryFriendlyByteBuf, NoticeS2C> CODEC = StreamCodec.composite(
			ComponentSerialization.OPTIONAL_STREAM_CODEC, NoticeS2C::overlay,
			ComponentSerialization.OPTIONAL_STREAM_CODEC, NoticeS2C::chat,
			ByteBufCodecs.VAR_INT, NoticeS2C::sound,
			NoticeS2C::new);

	/** 音なし・新しい見た目の品種（小さな音）・名前付き品種（少し目立つ音）。 */
	public static final int SOUND_NONE = 0, SOUND_VARIETY = 1, SOUND_NAMED = 2;

	/** 知らせる。この Mod の入っていないクライアントには、そのまま文を送る。 */
	public static void send(ServerPlayer player, Component overlay, Component chat, int sound) {
		if (ServerPlayNetworking.canSend(player, TYPE)) {
			ServerPlayNetworking.send(player, new NoticeS2C(Optional.ofNullable(overlay), Optional.ofNullable(chat), sound));
			return;
		}
		if (overlay != null) player.sendOverlayMessage(overlay);
		if (chat != null) player.sendSystemMessage(chat);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
