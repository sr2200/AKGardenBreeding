package com.akf.garden.item;

import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.breeding.Randoms;
import com.akf.garden.breeding.WildFlowers;
import com.akf.garden.component.GenomeData;
import com.akf.garden.env.EnvironmentReader;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.strain.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.item.context.UseOnContext;

/**
 * 移植ごて（設計書 5.2）：花を株として掘る。野生のバニラの花からは、遺伝の情報つきの株が取れる（設計書 4.2.3）。
 * 品種の花からは、その花そのもの（同じ遺伝子）の株が取れる。
 */
public class TrowelItem extends Item {
	public TrowelItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);
		Player player = context.getPlayer();
		if (state.getBlock() instanceof BreedFlowerBlock) {
			if (level instanceof ServerLevel serverLevel) {
				if (!FlowerActions.mayTouch(player, level, pos)) return InteractionResult.FAIL;
				ItemStack item = FlowerActions.dig(serverLevel, pos);
				if (item.isEmpty()) return InteractionResult.FAIL;
				finish(level, pos, player, item);
			}
			return InteractionResult.SUCCESS;
		}
		// どの花が株にできるかはデータパック（wild）で決まり、サーバーでだけ分かる
		WildFlowers.Wild wild = WildFlowers.of(state.getBlock());
		if (!(level instanceof ServerLevel serverLevel)) {
			return state.is(BlockTags.FLOWERS) || isVanillaCrop(state) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		}
		if (wild != null) {
			ItemStack item = digWild(serverLevel, pos, wild);
			// 初めて株を手に入れたら、庭の日記に「庭づくりを始めた」（設計書 6.7）
			if (!item.isEmpty() && player instanceof net.minecraft.server.level.ServerPlayer sp) {
				com.akf.garden.almanac.GardenAlmanac.onFirstPlant(sp, wild.strain());
			}
			if (item.isEmpty()) return InteractionResult.FAIL;
			finish(level, pos, player, item);
			return InteractionResult.SUCCESS;
		}
		if (state.is(BlockTags.FLOWERS)) {
			if (player != null) {
				player.sendOverlayMessage(Component.translatable("message.ak_garden.not_a_strain").withStyle(ChatFormatting.YELLOW));
			}
			return InteractionResult.FAIL;
		}
		return InteractionResult.PASS;
	}

	/** 畑のバニラの作物（品種の作物の種にできる、設計書 5.8）。どの作物がなるかは {@code wild} で決まる。 */
	private static boolean isVanillaCrop(BlockState state) {
		return state.getBlock() instanceof CropBlock || state.getBlock() instanceof StemBlock || state.getBlock() instanceof AttachedStemBlock;
	}

	/**
	 * 野生の花を掘って株にする（ブロックは消える）。適応の遺伝子は、咲いていた所の環境に合わせる（設計書 4.2.3）。
	 * 背の高い花（2ブロック）は、上と下のどちらを掘っても両方が消えて株が1つ取れ、環境は下の場所で読む。
	 */
	public static ItemStack digWild(ServerLevel level, BlockPos pos, WildFlowers.Wild wild) {
		Strain strain = wild.strainOrNull();
		if (strain == null) return ItemStack.EMPTY;
		BlockState state = level.getBlockState(pos);
		boolean tall = state.hasProperty(DoublePlantBlock.HALF);
		BlockPos base = tall && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
		GenomeData genome = WildFlowers.create(wild, EnvironmentReader.read(level, base), EnvironmentReader.biomeId(level, base),
				Randoms.of(level.getRandom()));
		ItemStack item = new ItemStack(strain.plant());
		item.set(ModDataComponents.GENOME, genome);
		if (tall) level.setBlock(base.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
		level.setBlock(base, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
		return item;
	}

	private static void finish(Level level, BlockPos pos, Player player, ItemStack item) {
		SoundEvents.ROOTED_DIRT.breakSound().ifPresent(s -> level.playSound(null, pos, s.value(), SoundSource.BLOCKS, 1.0f, 1.0f));
		if (player != null) {
			FlowerActions.give(player, item, level, pos);
		} else {
			Block.popResource(level, pos, item);
		}
	}
}
