package com.akf.garden.config;

import com.akf.garden.AkGarden;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.network.ConfigSyncS2C;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** サーバー側の設定の扱い：つないだ人に表示用の値を送る・{@code /akgarden reload}・ほかの人の花を守る（設計書 5.1.2・8.3・12.1）。 */
public final class ServerConfig {
	private ServerConfig() {
	}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sender.sendPacket(ConfigSyncS2C.current()));
		// ほかの人の花を守る設定の時は、手で壊すのも止める（設計書 5.1.2）
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) ->
				!(state.getBlock() instanceof BreedFlowerBlock) || FlowerActions.mayTouch(player, level, pos));
	}

	/** 設定ファイルを読み直して使い、つないでいる人に送り直す。 */
	public static void reload(MinecraftServer server) {
		ConfigManager.load();
		sync(server);
		AkGarden.LOGGER.info("Reloaded {}", ConfigManager.path());
	}

	public static void sync(MinecraftServer server) {
		ConfigSyncS2C sync = ConfigSyncS2C.current();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, sync);
	}
}
