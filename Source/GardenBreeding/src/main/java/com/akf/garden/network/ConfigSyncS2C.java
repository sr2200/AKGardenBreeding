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
 * 株の説明の「〇〇育ち」の条件と、図鑑の画面に出す虫めがねの境目。
 */
public record ConfigSyncS2C(int landVisible, int landTotal, int landFitness, int magnifierMarksAt, int magnifierGenesAt) implements CustomPacketPayload {
	public static final Type<ConfigSyncS2C> TYPE = new Type<>(AkGarden.id("config_sync"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ConfigSyncS2C> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ConfigSyncS2C::landVisible,
			ByteBufCodecs.VAR_INT, ConfigSyncS2C::landTotal,
			ByteBufCodecs.VAR_INT, ConfigSyncS2C::landFitness,
			ByteBufCodecs.VAR_INT, ConfigSyncS2C::magnifierMarksAt,
			ByteBufCodecs.VAR_INT, ConfigSyncS2C::magnifierGenesAt,
			ConfigSyncS2C::new);

	public static ConfigSyncS2C current() {
		LandStreak.Needed land = GardenRules.LAND;
		return new ConfigSyncS2C(land.visible(), land.total(), land.fitness(), GardenRules.MAGNIFIER_MARKS_AT, GardenRules.MAGNIFIER_GENES_AT);
	}

	/** クライアントで、届いた値を使う。 */
	public void applyOnClient() {
		GardenRules.LAND = new LandStreak.Needed(landVisible, landTotal, landFitness);
		GardenRules.MAGNIFIER_MARKS_AT = magnifierMarksAt;
		GardenRules.MAGNIFIER_GENES_AT = magnifierGenesAt;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
