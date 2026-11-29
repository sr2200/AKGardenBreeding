package com.akf.garden.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** 送受信の種類の登録（共通）と、サーバーで受け取る処理。サーバーの処理はサーバーのスレッドで動く。クライアントで受け取る処理は src/client。 */
public final class ModPayloads {
	private ModPayloads() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(GoalWriteC2S.TYPE, GoalWriteC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RegisterVarietyC2S.TYPE, RegisterVarietyC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ClaimRewardsC2S.TYPE, ClaimRewardsC2S.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ConfigSyncS2C.TYPE, ConfigSyncS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(VarietiesS2C.TYPE, VarietiesS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ColorMapS2C.TYPE, ColorMapS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RegistryS2C.TYPE, RegistryS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(AlmanacS2C.TYPE, AlmanacS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ShowInfoS2C.TYPE, ShowInfoS2C.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ShowActionC2S.TYPE, ShowActionC2S.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(NoticeS2C.TYPE, NoticeS2C.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ClientPrefsC2S.TYPE, ClientPrefsC2S.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ClientPrefsC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		ClientPrefsC2S.init();
		ServerPlayNetworking.registerGlobalReceiver(ShowActionC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(GoalWriteC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(RegisterVarietyC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(ClaimRewardsC2S.TYPE, (payload, context) -> payload.handle(context.player()));
	}
}
