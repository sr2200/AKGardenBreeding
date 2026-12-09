package com.akf.garden.block;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.SpecialTint;
import com.akf.garden.core.fitness.FitnessClass;
import com.akf.garden.core.fitness.FitnessEffect;
import com.akf.garden.data.GardenColors;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.registry.ModBlockEntities;
import com.akf.garden.registry.ModDataComponents;
import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * 鉢植え台のブロックエンティティ（設計書 7.5・10章）：置いた株（アイテム）を1つ持つ。株は育たず、咲いた所の記録もそのまま。
 * 花びらの色は品種の花と同じ着色で出す（描画用のデータ）。
 */
public class DisplayStandBlockEntity extends BlockEntity implements RenderDataBlockEntity {
	private ItemStack plant = ItemStack.EMPTY;
	private int petalColor = -1;

	public DisplayStandBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.DISPLAY_STAND, pos, state);
	}

	public ItemStack plant() {
		return plant;
	}

	/** 置いた株の遺伝の情報（無ければ {@code null}）。 */
	public GenomeData genome() {
		return plant.isEmpty() ? null : plant.get(ModDataComponents.GENOME);
	}

	/** 置いた株の系統の花のブロック（無ければ {@code null}）。 */
	public BreedFlowerBlock flowerBlock() {
		return plant.getItem() instanceof GenomeItem item ? item.block() : null;
	}

	public void setPlant(ItemStack stack) {
		plant = stack.copyWithCount(stack.isEmpty() ? 0 : 1);
		updateColor();
		setChanged();
		if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	private void updateColor() {
		GenomeData genome = genome();
		if (genome == null) {
			petalColor = -1;
			return;
		}
		Phenotype look = Phenotype.of(genome.genome());
		int rgb = SpecialTint.apply(GardenColors.get().rgb(look), look.special(), SpecialTint.shiftOf(worldPosition.asLong()));
		petalColor = genome.lastBloom() == null ? rgb : FitnessEffect.tint(rgb, genome.lastBloom().fitness());
	}

	@Override
	public Object getRenderData() {
		// 葉のつやは、咲いた所の記録の適合度で決める（設計書 4.5.3）
		GenomeData genome = genome();
		boolean glossy = genome != null && genome.lastBloom() != null && FitnessClass.of(genome.lastBloom().fitness()) == FitnessClass.GOOD;
		return new FlowerLook(petalColor, glossy);
	}

	/** 壊れた時：株を落とす。 */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null && !plant.isEmpty()) Block.popResource(level, pos, plant.copy());
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		plant = input.read("plant", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		int before = petalColor;
		updateColor();
		if (level != null && level.isClientSide() && before != petalColor) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!plant.isEmpty()) output.store("plant", ItemStack.CODEC, plant);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
