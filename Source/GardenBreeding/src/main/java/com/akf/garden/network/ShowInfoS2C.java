package com.akf.garden.network;

import com.akf.garden.AkGarden;
import com.akf.garden.component.GoalData;
import com.akf.garden.core.goal.Goal;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.Optional;

/**
 * 品評会の看板の画面の中身（設計書 7.5）：看板を開いた時と、ボタンを押したあとにサーバーから送る。クライアントは表示だけ。
 */
public record ShowInfoS2C(Header header, ThemeView theme, List<EntryView> entries, List<StandView> stands, List<Component> results)
		implements CustomPacketPayload {
	public static final Type<ShowInfoS2C> TYPE = new Type<>(AkGarden.id("show_info"));

	/**
	 * @param sign     看板の場所
	 * @param owner    見ている人が持ち主か
	 * @param active   持ち主の今の看板か（2つ目を立てると前の看板は使えない）
	 * @param show     回（1 から）
	 * @param daysLeft 品評会の日まであと何日（品評会の日なら 0）
	 * @param village  村の看板か（設計書 7.4.2）
	 */
	public record Header(BlockPos sign, boolean owner, boolean active, int show, int daysLeft, boolean village) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Header> STREAM_CODEC = StreamCodec.composite(
				BlockPos.STREAM_CODEC, Header::sign,
				ByteBufCodecs.BOOL, Header::owner,
				ByteBufCodecs.BOOL, Header::active,
				ByteBufCodecs.VAR_INT, Header::show,
				ByteBufCodecs.VAR_INT, Header::daysLeft,
				ByteBufCodecs.BOOL, Header::village,
				Header::new);
	}

	/** お題（名前が無ければ「お題なし」）。{@code biome} が空ならどこでもよい。 */
	public record ThemeView(Optional<Component> name, Goal goal, String biome) {
		public static final StreamCodec<RegistryFriendlyByteBuf, ThemeView> STREAM_CODEC = StreamCodec.composite(
				ComponentSerialization.OPTIONAL_STREAM_CODEC, ThemeView::name,
				GoalData.STREAM_CODEC, ThemeView::goal,
				ByteBufCodecs.STRING_UTF8, ThemeView::biome,
				ThemeView::new);
	}

	/** 自分の申し込み1つ。 */
	public record EntryView(String division, int score) {
		public static final StreamCodec<RegistryFriendlyByteBuf, EntryView> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, EntryView::division,
				ByteBufCodecs.VAR_INT, EntryView::score,
				EntryView::new);
	}

	/** 範囲の中の鉢植え台1つ（株が置いてあるもの）か、花瓶1つ（花が3本以上。{@code vase}、花束の部に出す。設計書 7.1）。 */
	public record StandView(BlockPos pos, Component description, boolean vase) {
		public static final StreamCodec<RegistryFriendlyByteBuf, StandView> STREAM_CODEC = StreamCodec.composite(
				BlockPos.STREAM_CODEC, StandView::pos,
				ComponentSerialization.STREAM_CODEC, StandView::description,
				ByteBufCodecs.BOOL, StandView::vase,
				StandView::new);
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, ShowInfoS2C> CODEC = StreamCodec.composite(
			Header.STREAM_CODEC, ShowInfoS2C::header,
			ThemeView.STREAM_CODEC, ShowInfoS2C::theme,
			EntryView.STREAM_CODEC.apply(ByteBufCodecs.list()), ShowInfoS2C::entries,
			StandView.STREAM_CODEC.apply(ByteBufCodecs.list()), ShowInfoS2C::stands,
			ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), ShowInfoS2C::results,
			ShowInfoS2C::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
