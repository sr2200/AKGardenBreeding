package com.akf.garden.network;

import com.akf.garden.AkGarden;
import com.akf.garden.almanac.GardenAlmanac;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** 図鑑のごほうびを受け取る（設計書 6.5）：図鑑の画面の「ごほうびを受け取る」ボタン。書見台の近くにいるかはサーバーで確かめる。 */
public record ClaimRewardsC2S() implements CustomPacketPayload {
	public static final ClaimRewardsC2S INSTANCE = new ClaimRewardsC2S();
	public static final Type<ClaimRewardsC2S> TYPE = new Type<>(AkGarden.id("claim_rewards"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ClaimRewardsC2S> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		GardenAlmanac.claimRewards(player);
	}
}
