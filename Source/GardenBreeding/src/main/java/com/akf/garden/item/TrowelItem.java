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
import net.minecraft.world.level.block.state.BlockState;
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
				ItemStack item = FlowerActions.dig(serverLevel, pos);
				if (item.isEmpty()) return InteractionResult.FAIL;
				finish(level, pos, player, item);
			}
			return InteractionResult.SUCCESS;
		}
		// どの花が株にできるかはデータパック（wild）で決まり、サーバーでだけ分かる
		WildFlowers.Wild wild = WildFlowers.of(state.getBlock());
		if (!(level instanceof ServerLevel serverLevel)) return state.is(BlockTags.FLOWERS) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		if (wild != null) {
			ItemStack item = digWild(serverLevel, pos, wild);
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

	/** 野生の花を掘って株にする（ブロックは消える）。適応の遺伝子は、咲いていた所の環境に合わせる（設計書 4.2.3）。 */
	public static ItemStack digWild(ServerLevel level, BlockPos pos, WildFlowers.Wild wild) {
		Strain strain = wild.strainOrNull();
		if (strain == null) return ItemStack.EMPTY;
		GenomeData genome = WildFlowers.create(wild, EnvironmentReader.read(level, pos), EnvironmentReader.biomeId(level, pos),
				Randoms.of(level.getRandom()));
		ItemStack item = new ItemStack(strain.plant());
		item.set(ModDataComponents.GENOME, genome);
		level.removeBlock(pos, false);
		return item;
	}

	private static void finish(Level level, BlockPos pos, Player player, ItemStack item) {
		level.playSound(null, pos, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 1.0f, 1.0f);
		if (player != null) {
			FlowerActions.give(player, item, level, pos);
		} else {
			net.minecraft.world.level.block.Block.popResource(level, pos, item);
		}
	}
}
