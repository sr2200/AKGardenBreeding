package com.akf.garden.network;

import com.akf.garden.AkGarden;
import com.akf.garden.state.PlayerAlmanac;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * その人の図鑑（設計書 6章）と次のめあて（6.6）：図鑑の本を使った時にサーバーから送る。クライアントは受け取ると図鑑の画面を開く。
 *
 * @param atLectern 書見台に乗せた図鑑から開いたか（図鑑のごほうびを受け取れるか、6.5）
 */
public record AlmanacS2C(PlayerAlmanac almanac, NextGoalView nextGoal, boolean atLectern) implements CustomPacketPayload {
	public static final Type<AlmanacS2C> TYPE = new Type<>(AkGarden.id("almanac"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AlmanacS2C> CODEC = StreamCodec.composite(
			PlayerAlmanac.STREAM_CODEC, AlmanacS2C::almanac,
			NextGoalView.STREAM_CODEC, AlmanacS2C::nextGoal,
			ByteBufCodecs.BOOL, AlmanacS2C::atLectern,
			AlmanacS2C::new);

	/**
	 * 次のめあて（サーバーで選んだもの、設計書 6.6）。
	 *
	 * @param kind    {@link #START}（まだ品種が無い）・{@link #ALL_FOUND}（全部見つけた）・{@link #GOAL}
	 * @param named   名前付き品種の ID（{@link #GOAL} の時）
	 * @param clue    手がかりの見た目のキー（無ければ空）
	 * @param matched 合う部分の数
	 * @param total   決まっている部分の数
	 */
	public record NextGoalView(int kind, String named, String clue, int matched, int total) {
		public static final int START = 0, ALL_FOUND = 1, GOAL = 2;
		public static final StreamCodec<ByteBuf, NextGoalView> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, NextGoalView::kind,
				ByteBufCodecs.STRING_UTF8, NextGoalView::named,
				ByteBufCodecs.STRING_UTF8, NextGoalView::clue,
				ByteBufCodecs.VAR_INT, NextGoalView::matched,
				ByteBufCodecs.VAR_INT, NextGoalView::total,
				NextGoalView::new);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
