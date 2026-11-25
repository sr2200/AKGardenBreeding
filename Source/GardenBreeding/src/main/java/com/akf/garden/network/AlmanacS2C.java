package com.akf.garden.network;

import com.akf.garden.AkGarden;
import com.akf.garden.state.PlayerAlmanac;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** その人の図鑑（設計書 6章）：図鑑の本を使った時にサーバーから送る。クライアントは受け取ると図鑑の画面を開く。 */
public record AlmanacS2C(PlayerAlmanac almanac) implements CustomPacketPayload {
	public static final Type<AlmanacS2C> TYPE = new Type<>(AkGarden.id("almanac"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AlmanacS2C> CODEC = StreamCodec.composite(
			PlayerAlmanac.STREAM_CODEC, AlmanacS2C::almanac,
			AlmanacS2C::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
