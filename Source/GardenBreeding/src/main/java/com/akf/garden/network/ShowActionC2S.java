package com.akf.garden.network;

import com.akf.garden.AkGarden;
import com.akf.garden.show.GardenShow;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * 品評会の看板の画面のボタン（設計書 7.5）。
 *
 * @param sign   看板の場所
 * @param action {@code garden}（庭の部）・{@code single}（一株の部）・{@code theme}（お題の部）・{@code copy_theme}（お題を札に写す）
 * @param stand  一株の部・お題の部に出す鉢植え台の場所（ほかでは看板の場所）
 */
public record ShowActionC2S(BlockPos sign, String action, BlockPos stand) implements CustomPacketPayload {
	public static final Type<ShowActionC2S> TYPE = new Type<>(AkGarden.id("show_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShowActionC2S> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, ShowActionC2S::sign,
			ByteBufCodecs.stringUtf8(16), ShowActionC2S::action,
			BlockPos.STREAM_CODEC, ShowActionC2S::stand,
			ShowActionC2S::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		GardenShow.action(player, sign, action, stand);
	}
}
