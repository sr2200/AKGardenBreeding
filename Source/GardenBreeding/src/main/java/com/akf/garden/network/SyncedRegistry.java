package com.akf.garden.network;

import com.akf.garden.state.RegistryState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * クライアントに届いた登録品種の名簿（{@link RegistryS2C}）。株・種・切り花の説明に「〇〇さんの『春の雪』」と出すのに使う（表示だけ）。
 * クライアントのクラスは使わないので、共通の側に置く。
 */
public final class SyncedRegistry {
	private static volatile Map<Integer, RegistryState.Entry> entries = Map.of();

	private SyncedRegistry() {
	}

	public static void replace(List<RegistryState.Entry> list) {
		Map<Integer, RegistryState.Entry> map = new LinkedHashMap<>();
		for (RegistryState.Entry e : list) map.put(e.id(), e);
		entries = map;
	}

	public static Map<Integer, RegistryState.Entry> all() {
		return entries;
	}

	public static RegistryState.Entry get(int id) {
		return entries.get(id);
	}

	/** 「〇〇さんの『春の雪』」。名簿に無い（消された）時は {@code null}。 */
	public static MutableComponent label(int id) {
		RegistryState.Entry e = id > 0 ? entries.get(id) : null;
		if (e == null) return null;
		return Component.translatable("tooltip.ak_garden.registered", e.creatorName(), e.name()).withStyle(ChatFormatting.LIGHT_PURPLE);
	}
}
