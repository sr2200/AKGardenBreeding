package com.akf.garden.registry;

import com.akf.garden.AkGarden;
import com.akf.garden.component.BouquetData;
import com.akf.garden.component.GenomeData;
import com.akf.garden.component.GoalData;
import com.akf.garden.component.PollenData;
import com.akf.garden.component.RibbonData;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.goal.Goal;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

/** アイテムのデータコンポーネント（設計書 5.2.1）。 */
public final class ModDataComponents {
	/** 株・種の遺伝の情報。 */
	public static final DataComponentType<GenomeData> GENOME = register("genome",
			DataComponentType.<GenomeData>builder().persistent(GenomeData.CODEC).networkSynchronized(GenomeData.STREAM_CODEC).build());

	/**
	 * 切り花の見た目のキー（{@link VarietyKey} の文字）。切り花の付加情報はこれだけにする（登録品種なら
	 * {@code ak_garden:registered} も。設計書 11章）。
	 */
	public static final DataComponentType<String> VARIETY = register("variety",
			DataComponentType.<String>builder()
					.persistent(Codec.STRING.validate(s -> VarietyKey.parse(s) != null
							? DataResult.success(s) : DataResult.error(() -> "Bad variety key: " + s)))
					.networkSynchronized(ByteBufCodecs.STRING_UTF8)
					.build());

	/** 受粉の筆が持つ花粉（設計書 5.5）。 */
	public static final DataComponentType<PollenData> POLLEN = register("pollen",
			DataComponentType.<PollenData>builder().persistent(PollenData.CODEC).networkSynchronized(PollenData.STREAM_CODEC).build());

	/** 切り花の登録番号（登録品種の時だけ。設計書 4.8.1・5.2.1）。株・種は genome の中に持つ。 */
	public static final DataComponentType<Integer> REGISTERED = register("registered",
			DataComponentType.<Integer>builder().persistent(Codec.intRange(1, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

	/** 品評会のリボン（設計書 7.5）。 */
	public static final DataComponentType<RibbonData> RIBBON = register("ribbon",
			DataComponentType.<RibbonData>builder().persistent(RibbonData.CODEC).networkSynchronized(RibbonData.STREAM_CODEC).build());

	/** 目標の札に書いた目標（設計書 4.9）。 */
	public static final DataComponentType<Goal> GOAL = register("goal",
			DataComponentType.<Goal>builder().persistent(GoalData.CODEC).networkSynchronized(GoalData.STREAM_CODEC).build());

	/** 花束・花冠に入れた花の並び（設計書 5.10）。 */
	public static final DataComponentType<BouquetData> BOUQUET = register("bouquet",
			DataComponentType.<BouquetData>builder().persistent(BouquetData.CODEC).networkSynchronized(BouquetData.STREAM_CODEC).build());

	private ModDataComponents() {
	}

	private static <T> DataComponentType<T> register(String name, DataComponentType<T> type) {
		return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, AkGarden.id(name), type);
	}

	public static void init() {
	}
}
