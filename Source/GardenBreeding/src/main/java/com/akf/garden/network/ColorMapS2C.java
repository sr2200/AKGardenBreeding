package com.akf.garden.network;

import com.akf.garden.AkGarden;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.data.GardenColors;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * 色の対応表（設計書 9.5）：つないだ時と {@code /reload} のあとに、サーバーから送る。着色と説明に使う。
 * 色素の組み合わせ 0〜7 の順に、色の名前と3段の色。
 */
public record ColorMapS2C(List<Color> colors) implements CustomPacketPayload {
	public record Color(String name, int pale, int normal, int deep) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Color> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, Color::name,
				ByteBufCodecs.INT, Color::pale,
				ByteBufCodecs.INT, Color::normal,
				ByteBufCodecs.INT, Color::deep,
				Color::new);
	}

	public static final Type<ColorMapS2C> TYPE = new Type<>(AkGarden.id("color_map"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ColorMapS2C> CODEC = StreamCodec.composite(
			Color.STREAM_CODEC.apply(ByteBufCodecs.list(8)), ColorMapS2C::colors,
			ColorMapS2C::new);

	public static ColorMapS2C current() {
		ColorMap map = GardenColors.get();
		List<Color> list = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			String name = map.colorOf(i);
			int[] rgb = map.rgbOf(name);
			list.add(new Color(name, rgb[0], rgb[1], rgb[2]));
		}
		return new ColorMapS2C(list);
	}

	/** クライアントで受け取った表を今の表にする。壊れていれば既定の表。 */
	public void applyOnClient() {
		try {
			ColorMap.Builder b = ColorMap.builder();
			for (int i = 0; i < colors.size(); i++) {
				Color c = colors.get(i);
				b.color(i, c.name(), c.pale(), c.normal(), c.deep());
			}
			GardenColors.replace(b.build());
		} catch (RuntimeException e) {
			AkGarden.LOGGER.warn("Bad colour table from the server: {}", e.getMessage());
			GardenColors.replace(null);
		}
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
