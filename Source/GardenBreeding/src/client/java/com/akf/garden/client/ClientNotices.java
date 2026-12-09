package com.akf.garden.client;

import com.akf.garden.client.config.ClientConfig;
import com.akf.garden.network.NoticeS2C;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;

/**
 * サーバーから届いた知らせを出す（設計書 6.1・8.4）。画面の下・会話の欄・音を、それぞれクライアントだけの設定で切れる。
 * 音はバニラの音を小さく鳴らし、名前付き品種の方を少し目立たせる。
 */
public final class ClientNotices {
	private ClientNotices() {
	}

	public static void show(NoticeS2C notice) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null) return;
		ClientConfig c = ClientConfig.get();
		if (c.overlay) notice.overlay().ifPresent(player::sendOverlayMessage);
		if (c.chat) notice.chat().ifPresent(player::sendSystemMessage);
		if (!c.sound) return;
		switch (notice.sound()) {
			case NoticeS2C.SOUND_VARIETY -> mc.getSoundManager().play(SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.AMETHYST_BLOCK_CHIME), 1.6f, 0.35f));
			case NoticeS2C.SOUND_NAMED -> mc.getSoundManager().play(SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.PLAYER_LEVELUP), 1.4f, 0.3f));
			default -> {
			}
		}
	}
}
