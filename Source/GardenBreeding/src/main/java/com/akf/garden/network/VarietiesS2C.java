package com.akf.garden.network;

import com.akf.garden.AkGarden;
import com.akf.garden.data.NamedVarieties;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** 名前付き品種の表（設計書 9.2）：つないだ時と {@code /reload} のあとに、サーバーから送る。説明に名前を出すのに使う。 */
public record VarietiesS2C(List<NamedVarieties.Named> varieties) implements CustomPacketPayload {
	public static final Type<VarietiesS2C> TYPE = new Type<>(AkGarden.id("varieties"));
	public static final StreamCodec<RegistryFriendlyByteBuf, VarietiesS2C> CODEC = StreamCodec.composite(
			NamedVarieties.Named.STREAM_CODEC.apply(ByteBufCodecs.list()), VarietiesS2C::varieties,
			VarietiesS2C::new);

	public static VarietiesS2C current() {
		return new VarietiesS2C(NamedVarieties.all());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
