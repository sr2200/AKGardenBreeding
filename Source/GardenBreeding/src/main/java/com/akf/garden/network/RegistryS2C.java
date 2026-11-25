package com.akf.garden.network;

import com.akf.garden.AkGarden;
import com.akf.garden.state.RegistryState;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** 登録品種の名簿（設計書 4.8.1）：つないだ時と、名簿が変わった時に、サーバーからみんなへ送る。 */
public record RegistryS2C(List<RegistryState.Entry> entries) implements CustomPacketPayload {
	public static final Type<RegistryS2C> TYPE = new Type<>(AkGarden.id("registry"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RegistryS2C> CODEC = StreamCodec.composite(
			RegistryState.Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), RegistryS2C::entries,
			RegistryS2C::new);

	public static RegistryS2C of(RegistryState state) {
		return new RegistryS2C(state.list());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
