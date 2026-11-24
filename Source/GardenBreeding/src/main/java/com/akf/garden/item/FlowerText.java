package com.akf.garden.item;

import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Special;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** 見た目を言葉にする（説明文・コマンドの表示）。言語ファイルのキーは {@code flower.ak_garden.*}。 */
public final class FlowerText {
	private FlowerText() {
	}

	/** 「橙・濃い・八重・大輪」のような1行。模様・特別は、ある時だけ足す。 */
	public static MutableComponent describe(VarietyKey key) {
		MutableComponent text = Component.translatable("flower.ak_garden.color." + key.color())
				.append(sep()).append(Component.translatable("flower.ak_garden.depth." + key.depth().id()))
				.append(sep()).append(Component.translatable("flower.ak_garden.form." + key.form().id()))
				.append(sep()).append(Component.translatable("flower.ak_garden.size." + key.size().id()));
		if (key.pattern() != Pattern.PLAIN) {
			text.append(sep()).append(Component.translatable("flower.ak_garden.pattern." + key.pattern().id()));
		}
		if (key.special() != Special.NONE) {
			text.append(sep()).append(Component.translatable("flower.ak_garden.special." + key.special().id()));
		}
		return text.withStyle(ChatFormatting.GRAY);
	}

	private static Component sep() {
		return Component.translatable("flower.ak_garden.separator");
	}
}
