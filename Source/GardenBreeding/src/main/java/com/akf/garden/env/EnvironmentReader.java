package com.akf.garden.env;

import com.akf.garden.AkGarden;
import com.akf.garden.block.FlowerbedSoilBlock;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.core.fitness.Environment;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 環境の値の読み取り（設計書 4.5.1）。読んだ値を {@link Environment.Factors} にして、{@code core/} で 0〜6 に直す。
 * 花の場所（{@code pos}）と、その下の土を見る。
 */
public final class EnvironmentReader {
	/** バイオームの雨の多さ（{@code Biome.climateSettings.downfall()}。バニラで公開されていないので、名前で読む）。 */
	private static final Map<Biome, Double> DOWNFALL = Collections.synchronizedMap(new WeakHashMap<>());
	private static Field climateField;
	private static Method downfallMethod;
	private static boolean reflectionFailed;

	private EnvironmentReader() {
	}

	public static Environment read(Level level, BlockPos pos) {
		return Environment.of(factors(level, pos), GardenRules.ENVIRONMENT);
	}

	public static Environment.Factors factors(Level level, BlockPos pos) {
		Holder<Biome> biome = level.getBiome(pos);
		BlockPos soilPos = pos.below();
		BlockState soilState = level.getBlockState(soilPos);
		Environment.Soil soil = soilState.getBlock() instanceof FlowerbedSoilBlock s ? s.soil() : Environment.Soil.NORMAL;
		boolean sky = level.dimensionType().hasSkyLight();
		return new Environment.Factors(
				biome.value().getBaseTemperature(),
				downfall(biome.value()),
				pos.getY() - level.getSeaLevel(),
				waterNearby(level, soilPos, GardenRules.WATER_RANGE),
				soil,
				sky ? level.getBrightness(LightLayer.SKY, pos) : 0,
				level.getBrightness(LightLayer.BLOCK, pos),
				sky,
				isGreenhouse(level, pos, GardenRules.GREENHOUSE_RANGE));
	}

	/** バイオームの名前（例 {@code minecraft:plains}）。名前の無いバイオームは空の文字。 */
	public static String biomeId(Level level, BlockPos pos) {
		return level.getBiome(pos).unwrapKey().map(k -> k.identifier().toString()).orElse("");
	}

	/** 土の横 {@code range} 以内（縦は土の上下1つまで）に水があるか。 */
	public static boolean waterNearby(Level level, BlockPos soil, int range) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -range; dx <= range; dx++) {
				for (int dz = -range; dz <= range; dz++) {
					p.set(soil.getX() + dx, soil.getY() + dy, soil.getZ() + dz);
					if (level.getFluidState(p).is(FluidTags.WATER)) return true;
				}
			}
		}
		return false;
	}

	/**
	 * 温室の中か（設計書 4.5.1）：上を {@code range} まで見て、最初に当たる（当たり判定のある）ブロックがガラスで、
	 * 東西南北それぞれ {@code range} 以内に当たり判定のあるブロック（壁）がある。花や草のように当たり判定の無いブロックは見通す。
	 */
	public static boolean isGreenhouse(Level level, BlockPos pos, int range) {
		BlockState roof = firstSolid(level, pos, Direction.UP, range);
		if (roof == null || !(roof.is(ConventionalBlockTags.GLASS_BLOCKS) || roof.is(ConventionalBlockTags.GLASS_PANES))) return false;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (firstSolid(level, pos, side, range) == null) return false;
		}
		return true;
	}

	private static BlockState firstSolid(Level level, BlockPos from, Direction direction, int range) {
		BlockPos.MutableBlockPos p = from.mutable();
		for (int i = 0; i < range; i++) {
			p.move(direction);
			BlockState state = level.getBlockState(p);
			if (!state.getCollisionShape(level, p).isEmpty()) return state;
		}
		return null;
	}

	/** バイオームの雨の多さ（0〜1）。読めない時は、雨が降るバイオームなら 0.5、降らなければ 0。 */
	public static double downfall(Biome biome) {
		Double known = DOWNFALL.get(biome);
		if (known != null) return known;
		double value = readDownfall(biome);
		DOWNFALL.put(biome, value);
		return value;
	}

	private static synchronized double readDownfall(Biome biome) {
		double fallback = biome.hasPrecipitation() ? 0.5 : 0.0;
		if (reflectionFailed) return fallback;
		try {
			if (climateField == null) {
				climateField = Biome.class.getDeclaredField("climateSettings");
				climateField.setAccessible(true);
				Object climate = climateField.get(biome);
				downfallMethod = climate.getClass().getDeclaredMethod("downfall");
				downfallMethod.setAccessible(true);
			}
			Object climate = climateField.get(biome);
			return ((Number) downfallMethod.invoke(climate)).doubleValue();
		} catch (ReflectiveOperationException | RuntimeException e) {
			reflectionFailed = true;
			AkGarden.LOGGER.warn("Could not read biome downfall; using precipitation instead", e);
			return fallback;
		}
	}
}
