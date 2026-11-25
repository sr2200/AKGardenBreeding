package com.akf.garden.block;

import com.akf.garden.registry.ModItems;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/**
 * コンポスターから腐葉土を取る（設計書 5.3.1）：仕上がったコンポスターを、しゃがんで右クリックすると、骨粉の代わりに腐葉土が出る。
 * しゃがまなければバニラのまま骨粉。ホッパーからはいつも骨粉。
 */
public final class ComposterMulch {
	private ComposterMulch() {
	}

	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			BlockPos pos = hit.getBlockPos();
			BlockState state = level.getBlockState(pos);
			if (!state.is(Blocks.COMPOSTER) || state.getValue(ComposterBlock.LEVEL) != ComposterBlock.READY || !player.isSecondaryUseActive()) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide()) {
				Vec3 at = Vec3.atLowerCornerWithOffset(pos, 0.5, 1.01, 0.5).offsetRandom(level.getRandom(), 0.7f);
				ItemEntity drop = new ItemEntity(level, at.x(), at.y(), at.z(), new ItemStack(ModItems.MULCH));
				drop.setDefaultPickUpDelay();
				level.addFreshEntity(drop);
				BlockState emptied = state.setValue(ComposterBlock.LEVEL, 0);
				level.setBlock(pos, emptied, 3);
				level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, emptied));
				level.playSound(null, pos, SoundEvents.COMPOSTER_EMPTY, SoundSource.BLOCKS, 1.0f, 1.0f);
			}
			return InteractionResult.SUCCESS;
		});
	}
}
