package com.akf.garden.block;

import com.akf.garden.breeding.Pollination;
import com.akf.garden.breeding.Randoms;
import com.akf.garden.component.GenomeData;
import com.akf.garden.component.PollenData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.fitness.FitnessEffect;
import com.akf.garden.item.FlowerText;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.akf.garden.strain.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 品種の花への操作（植える・育つ・切る・掘る・受粉・種を取る・株分け）。ブロック・アイテム・コマンド・自動テストから同じ処理を呼ぶ。
 * サーバーでだけ呼ぶ。
 */
public final class FlowerActions {
	/** 変わり咲きが咲いた時に知らせる範囲（ブロック）。 */
	private static final double SPORT_NOTICE_RANGE = 16;

	private FlowerActions() {
	}

	/** 受粉の結果。 */
	public enum PollinateResult {
		/** 受粉した。 */
		OK,
		/** 「咲き」の段でない。 */
		NOT_BLOOMING,
		/** 系統が違う。 */
		OTHER_STRAIN,
		/** もう受粉している。 */
		ALREADY_POLLINATED
	}

	/** その場所に植えられるか（下が花壇の土で、その場所が空いている）。 */
	public static boolean canPlant(Level level, BlockPos pos) {
		BlockState here = level.getBlockState(pos);
		return (here.isAir() || here.canBeReplaced()) && level.getBlockState(pos.below()).getBlock() instanceof FlowerbedSoilBlock;
	}

	/**
	 * 植える。株は「つぼみ」、種は「芽」から。植えられない時は {@code false}。
	 * 株の番号が無ければ（種・野生の花から取った株）、ここで付ける（設計書 5.2.2）。
	 */
	public static boolean plant(ServerLevel level, BlockPos pos, BreedFlowerBlock block, GenomeData genome, FlowerStage stage, UUID owner) {
		if (!canPlant(level, pos)) return false;
		if (!genome.hasPlantId()) genome = genome.withPlantId(newPlantId(level));
		level.setBlock(pos, block.stateFor(genome, stage), Block.UPDATE_ALL);
		if (level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) {
			flower.setData(genome, owner);
			return true;
		}
		return false;
	}

	private static long newPlantId(ServerLevel level) {
		long id;
		do {
			id = level.getRandom().nextLong();
		} while (id == 0L);
		return id;
	}

	/**
	 * 育つ段を1つ進める（芽 → つぼみ → 咲き）。咲いた時に変わり咲きなら、近くの人に知らせる（設計書 4.4.1）。
	 * 図鑑への記録は段階6。
	 */
	public static void grow(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block)) return;
		FlowerStage stage = state.getValue(BreedFlowerBlock.STAGE);
		if (!stage.isGrowing()) return;
		FlowerStage next = stage.next();
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, next), Block.UPDATE_CLIENTS);
		if (next == FlowerStage.BLOOM && level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower
				&& flower.genome() != null && Phenotype.isSport(flower.genome().genome())) {
			announceSport(level, pos, block, flower.genome());
		}
	}

	private static void announceSport(ServerLevel level, BlockPos pos, BreedFlowerBlock block, GenomeData genome) {
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.0);
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.2f);
		Component message = Component.translatable("message.ak_garden.sport_bloomed", FlowerText.describe(variety(block, genome)))
				.withStyle(ChatFormatting.LIGHT_PURPLE);
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(Vec3.atCenterOf(pos)) <= SPORT_NOTICE_RANGE * SPORT_NOTICE_RANGE) player.sendOverlayMessage(message);
		}
	}

	/** 「咲き」の花を切る：切り花を返し、花は「つぼみ」に戻る（受粉していたら花粉も消える）。切れない時は空。 */
	public static ItemStack cut(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) {
			return ItemStack.EMPTY;
		}
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) return ItemStack.EMPTY;
		ItemStack cut = cutFlower(block.strainId(), flower.genome());
		flower.setPollen(null);
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, FlowerStage.BUD), Block.UPDATE_CLIENTS);
		return cut;
	}

	/** 掘る：その花そのもの（同じ遺伝子）を株として返し（芽なら種）、ブロックを消す。掘れない時は空。 */
	public static ItemStack dig(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block)) return ItemStack.EMPTY;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower)) return ItemStack.EMPTY;
		ItemStack item = itemFor(block, state, flower.genome());
		level.removeBlock(pos, false);
		return item;
	}

	/** 花粉を取る（設計書 5.5）。「咲き」の花でない時は {@code null}。 */
	public static PollenData takePollen(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) return null;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) return null;
		return new PollenData(block.strainId(), flower.genome());
	}

	/** 受粉させる。花はしばらくして「種」の段になる（{@link #ripen}）。自分の花粉でもよい（自家受粉）。 */
	public static PollinateResult pollinate(ServerLevel level, BlockPos pos, PollenData pollen) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) {
			return PollinateResult.NOT_BLOOMING;
		}
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) return PollinateResult.NOT_BLOOMING;
		if (!block.strainId().equals(pollen.strain())) return PollinateResult.OTHER_STRAIN;
		if (flower.pollen() != null) return PollinateResult.ALREADY_POLLINATED;
		flower.setPollen(pollen);
		level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 6, 0.25, 0.25, 0.25, 0.0);
		return PollinateResult.OK;
	}

	/** 受粉した「咲き」の花を「種」の段にする。受粉していなければ何もしない。 */
	public static boolean ripen(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) return false;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.pollen() == null) return false;
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, FlowerStage.SEED), Block.UPDATE_CLIENTS);
		return true;
	}

	/**
	 * 「種」の段の花から種を取る：種のアイテムを返し、花は「咲き」に戻る（花粉は消える）。取れない時は空のリスト。
	 * 種の数が 0 のこともある（適合度が低い時。段階4）。
	 */
	public static List<ItemStack> harvestSeeds(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.SEED) return List.of();
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower)) return List.of();
		List<ItemStack> seeds = seedsOf(block, flower, level);
		flower.setPollen(null);
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, FlowerStage.BLOOM), Block.UPDATE_CLIENTS);
		return seeds;
	}

	/** 受粉した花の種（取る・壊した時に落とす）。受粉していなければ空。 */
	static List<ItemStack> seedsOf(BreedFlowerBlock block, BreedFlowerBlockEntity flower, ServerLevel level) {
		Strain strain = block.strain();
		if (strain == null || flower.genome() == null || flower.pollen() == null) return List.of();
		List<ItemStack> out = new ArrayList<>();
		for (GenomeData seed : Pollination.seeds(block.strainId(), flower.pollen().father(), flower.genome(),
				FitnessEffect.NEUTRAL, Randoms.of(level.getRandom()))) {
			ItemStack stack = new ItemStack(strain.seeds());
			stack.set(ModDataComponents.GENOME, seed);
			merge(out, stack);
		}
		return out;
	}

	/** 同じ種（付加情報が同じ）は1つの山にまとめる。 */
	private static void merge(List<ItemStack> stacks, ItemStack stack) {
		for (ItemStack s : stacks) {
			if (ItemStack.isSameItemSameComponents(s, stack) && s.getCount() < s.getMaxStackSize()) {
				s.grow(stack.getCount());
				return;
			}
		}
		stacks.add(stack);
	}

	/**
	 * 株分け（接ぎ木ばさみ、設計書 5.1.1）：「咲き」の花と同じ遺伝子の株（同じ株の番号）を返し、もとの花は「芽」に戻る。
	 * 受粉していたら花粉は消える。できない時は空。
	 */
	public static ItemStack graft(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) {
			return ItemStack.EMPTY;
		}
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) return ItemStack.EMPTY;
		ItemStack plant = itemFor(block, state, flower.genome());
		if (plant.isEmpty()) return ItemStack.EMPTY;
		flower.setPollen(null);
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, FlowerStage.SPROUT), Block.UPDATE_CLIENTS);
		return plant;
	}

	/** その花を株・種のアイテムにしたもの（芽なら種、ほかは株）。種には株の番号を付けない。 */
	public static ItemStack itemFor(BreedFlowerBlock block, BlockState state, GenomeData genome) {
		Strain strain = block.strain();
		if (strain == null || genome == null) return ItemStack.EMPTY;
		boolean sprout = state.getValue(BreedFlowerBlock.STAGE) == FlowerStage.SPROUT;
		ItemStack stack = new ItemStack(sprout ? strain.seeds() : strain.plant());
		stack.set(ModDataComponents.GENOME, sprout ? genome.withoutPlantId() : genome);
		return stack;
	}

	/** 切り花：見た目のキーだけを持つ（設計書 5.2）。 */
	public static ItemStack cutFlower(String strainId, GenomeData genome) {
		ItemStack stack = new ItemStack(ModItems.CUT_FLOWER);
		stack.set(ModDataComponents.VARIETY, VarietyKey.of(strainId, Phenotype.of(genome.genome()), ColorMap.DEFAULT).toString());
		return stack;
	}

	public static VarietyKey variety(BreedFlowerBlock block, GenomeData genome) {
		return VarietyKey.of(block.strainId(), Phenotype.of(genome.genome()), ColorMap.DEFAULT);
	}

	/** 手に入れる：持ち物に入らなければ足もとに落とす。 */
	public static void give(Player player, ItemStack stack, Level level, BlockPos pos) {
		if (!player.getInventory().add(stack) && !stack.isEmpty()) Block.popResource(level, pos, stack);
	}

	/** 種を取る音。 */
	public static void playHarvestSound(Level level, BlockPos pos) {
		level.playSound(null, pos, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 1.0f, 1.0f);
	}
}
