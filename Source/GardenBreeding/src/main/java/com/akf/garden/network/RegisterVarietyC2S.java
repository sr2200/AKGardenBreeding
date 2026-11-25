package com.akf.garden.network;

import com.akf.garden.AkGarden;
import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.state.RegistryState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 品種登録（設計書 4.8.1）：図鑑の画面から、名前を付けて送る。サーバーが利き手の株・種を調べて名簿に入れ、その山に登録番号を付ける。
 *
 * @param name 品種名
 */
public record RegisterVarietyC2S(String name) implements CustomPacketPayload {
	public static final Type<RegisterVarietyC2S> TYPE = new Type<>(AkGarden.id("register_variety"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RegisterVarietyC2S> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(64), RegisterVarietyC2S::name,
			RegisterVarietyC2S::new);

	/** 登録の結果。 */
	public enum Result {
		OK, NO_PLANT, ALREADY, NOT_FIXED, BAD_NAME, NAME_TAKEN
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		Result result = register(player, name);
		ChatFormatting color = result == Result.OK ? ChatFormatting.GREEN : ChatFormatting.YELLOW;
		Component message = result == Result.OK
				? Component.translatable("message.ak_garden.register.ok", RegistryState.clean(name))
				: Component.translatable("message.ak_garden.register." + result.name().toLowerCase(java.util.Locale.ROOT), RegistryState.MAX_NAME);
		player.sendSystemMessage(message.copy().withStyle(color));
	}

	/** 利き手の株・種を {@code name} で登録する（自動テストからも呼ぶ）。 */
	public static Result register(ServerPlayer player, String name) {
		ItemStack stack = player.getMainHandItem();
		GenomeData genome = stack.get(ModDataComponents.GENOME);
		if (!(stack.getItem() instanceof GenomeItem item) || genome == null) return Result.NO_PLANT;
		if (genome.isRegistered()) return Result.ALREADY;
		if (!genome.genome().isAppearancePure()) return Result.NOT_FIXED;
		if (!RegistryState.validName(name)) return Result.BAD_NAME;
		MinecraftServer server = player.level().getServer();
		RegistryState registry = RegistryState.get(server);
		if (registry.nameTaken(name)) return Result.NAME_TAKEN;
		String variety = VarietyKey.of(item.block().strainId(), Phenotype.of(genome.genome()), ColorMap.DEFAULT).toString();
		RegistryState.Entry entry = registry.register(name, player.getUUID(), player.getGameProfile().name(), System.currentTimeMillis(),
				genome.visibleGeneration(), variety);
		stack.set(ModDataComponents.GENOME, genome.withRegistered(entry.id()));
		GardenAlmanac.onRegister(player, entry.id());
		GardenAlmanac.broadcastRegistry(server);
		return Result.OK;
	}
}
