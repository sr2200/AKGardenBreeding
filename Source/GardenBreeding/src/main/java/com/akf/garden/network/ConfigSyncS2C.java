package com.akf.garden.network;

import com.akf.garden.AkGarden;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.core.fitness.LandStreak;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * クライアントの表示に要るサーバーの設定（設計書 8.3）：つないだ時と {@code /akgarden reload} のあとに送る。
 * 今は株の説明の「〇〇育ち」の条件だけ。
 */
public record ConfigSyncS2C(int landVisible, int landTotal, int landFitness) implements CustomPacketPayload {
	public static final Type<ConfigSyncS2C> TYPE = new Type<>(AkGarden.id("config_sync"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ConfigSyncS2C> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ConfigSyncS2C::landVisible,
			ByteBufCodecs.VAR_INT, ConfigSyncS2C::landTotal,
			ByteBufCodecs.VAR_INT, ConfigSyncS2C::landFitness,
			ConfigSyncS2C::new);

	public static ConfigSyncS2C current() {
		LandStreak.Needed land = GardenRules.LAND;
		return new ConfigSyncS2C(land.visible(), land.total(), land.fitness());
	}

	/** クライアントで、届いた値を使う。 */
	public void applyOnClient() {
		GardenRules.LAND = new LandStreak.Needed(landVisible, landTotal, landFitness);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
