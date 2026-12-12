package com.akf.garden.breeding;

import com.akf.garden.AkGarden;
import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.block.BreedCropBlock;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.FlowerStage;
import com.akf.garden.block.NoCrossTagBlock;
import com.akf.garden.component.GenomeData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.level.block.state.BlockState;

import java.util.random.RandomGenerator;

/**
 * ミツバチの受粉（設計書 5.9）：ミツバチが品種の花で蜜を集め終えた時に呼ぶ（{@code BeeMixin}）。持っている花粉で掛け合わせ、その花の花粉に持ち替える。
 * 花粉はミツバチの付加データ {@code ak_garden:bee_pollen}（巣に入っても残る）。
 */
public final class BeePollination {
	/** 花粉が消えるまでの時間（ゲームの時刻、1日）。 */
	public static final long POLLEN_TICKS = 24000L;

	/**
	 * ミツバチが持つ花粉。
	 *
	 * @param strain  系統
	 * @param father  父（花粉を取った花）の遺伝子
	 * @param takenAt 取った時刻（ゲームの時刻）
	 * @param from    取った花の場所（同じ花に付けないため）
	 */
	public record BeePollen(String strain, GenomeData father, long takenAt, BlockPos from) {
		public static final Codec<BeePollen> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("strain").forGetter(BeePollen::strain),
				GenomeData.CODEC.fieldOf("father").forGetter(BeePollen::father),
				Codec.LONG.fieldOf("taken_at").forGetter(BeePollen::takenAt),
				BlockPos.CODEC.optionalFieldOf("pos", BlockPos.ZERO).forGetter(BeePollen::from)
		).apply(i, BeePollen::new));

		/** 取ってから {@link #POLLEN_TICKS} が過ぎたか（時刻が戻った時も消す）。 */
		public boolean expired(long now) {
			return now < takenAt || now - takenAt > POLLEN_TICKS;
		}
	}

	public static final AttachmentType<BeePollen> POLLEN = AttachmentRegistry.create(AkGarden.id("bee_pollen"), b -> b.persistent(BeePollen.CODEC));

	private BeePollination() {
	}

	/** 付加データを登録する（メインの初期化から）。 */
	public static void init() {
	}

	/** 品種の花がミツバチを呼ぶか：咲いている品種の花だけ（品種の作物は呼ばない）。品種の花でなければ {@code null}（バニラの判定に任せる）。 */
	public static Boolean attracts(BlockState state) {
		if (!(state.getBlock() instanceof BreedFlowerBlock) || state.getBlock() instanceof BreedCropBlock) return null;
		return state.getValue(BreedFlowerBlock.STAGE) == FlowerStage.BLOOM;
	}

	/** 蜜を集め終えた時（{@code Bee.setHasNectar(true)}）。 */
	public static void onNectar(ServerLevel level, Bee bee, BlockPos flower) {
		if (flower == null) return;
		visit(level, bee, flower, GardenRules.NATURAL_BEE_CHANCE / 100.0, Randoms.of(level.getRandom()));
	}

	/**
	 * ミツバチが {@code pos} の花に寄った：持っている花粉で、確率 {@code chance} で掛け合わせ（種が植わったら {@code true}）、
	 * その花の花粉に持ち替える。掛け合わせない札の周りの花では何もしない。ミツバチの受粉か自然な掛け合わせを切っている時も何もしない。
	 */
	public static boolean visit(ServerLevel level, Bee bee, BlockPos pos, double chance, RandomGenerator random) {
		if (!GardenRules.NATURAL_CROSSING || !GardenRules.NATURAL_BEES) return false;
		BlockState state = level.getBlockState(pos);
		if (attracts(state) != Boolean.TRUE || !(state.getBlock() instanceof BreedFlowerBlock block)) return false;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) return false;
		if (NoCrossTagBlock.guarded(pos, NoCrossTagBlock.tagsAround(level, pos))) return false;
		long now = level.getGameTime();
		BeePollen held = bee.getAttached(POLLEN);
		if (held != null && held.expired(now)) held = null;
		boolean crossed = false;
		if (held != null && held.strain().equals(block.strainId()) && !held.from().equals(pos) && random.nextDouble() < chance) {
			crossed = NaturalCrossing.crossWith(level, pos, held.father(), random);
			if (crossed && flower.owner() != null) GardenAlmanac.event(level.getServer(), flower.owner(), GardenAlmanac.BEE_CROSS);
		}
		// 掛け合わせると母は種を付けて枯れることがあるので、持ち替えは咲いている時だけ
		if (level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity after && after.genome() != null
				&& level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BLOOM) {
			bee.setAttached(POLLEN, new BeePollen(block.strainId(), after.genome(), now, pos.immutable()));
			level.sendParticles(ParticleTypes.FALLING_NECTAR, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 3, 0.2, 0.1, 0.2, 0.0);
		} else {
			bee.removeAttached(POLLEN);
		}
		return crossed;
	}
}
