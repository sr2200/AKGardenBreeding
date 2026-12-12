package com.akf.garden.block;

import com.akf.garden.component.BouquetData;
import com.akf.garden.core.appearance.SpecialTint;
import com.akf.garden.core.show.BouquetScoring;
import com.akf.garden.item.Bouquets;
import com.akf.garden.registry.ModBlockEntities;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 花瓶のブロックエンティティ（設計書 5.10・10章）：中身 {@code items}（切り花 1〜5つか、花束 1つ）。付加情報を変えずに戻すので、アイテムのまま持つ。
 * 花の頭の色（5つ）を描画用のデータにする。
 */
public class FlowerVaseBlockEntity extends BlockEntity implements RenderDataBlockEntity {
	private final List<ItemStack> items = new ArrayList<>();
	private int[] colors = new int[BouquetScoring.MAX_FLOWERS];

	public FlowerVaseBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.FLOWER_VASE, pos, state);
		Arrays.fill(colors, -1);
	}

	/** 中身（読むだけ）。 */
	public List<ItemStack> items() {
		return List.copyOf(items);
	}

	/** 花束が挿してあるか。 */
	public boolean hasBouquet() {
		return items.size() == 1 && items.getFirst().is(ModItems.BOUQUET);
	}

	/** 挿してある花の並び（花束なら花束の花、切り花ならその並び）。 */
	public BouquetData flowers() {
		if (hasBouquet()) {
			BouquetData data = items.getFirst().get(ModDataComponents.BOUQUET);
			return data == null ? new BouquetData(List.of()) : data;
		}
		return Bouquets.of(items);
	}

	/** 花の本数。 */
	public int flowerCount() {
		return flowers().flowers().size();
	}

	/** 切り花か花束を1つ挿せるか。 */
	public boolean canAdd(ItemStack stack) {
		if (stack.is(ModItems.BOUQUET)) return items.isEmpty() && stack.get(ModDataComponents.BOUQUET) != null;
		if (!stack.is(ModItems.CUT_FLOWER) || stack.get(ModDataComponents.VARIETY) == null) return false;
		return !hasBouquet() && items.size() < BouquetScoring.MAX_FLOWERS;
	}

	/** 1つ挿す（{@link #canAdd} を先に見る）。 */
	public void add(ItemStack stack) {
		items.add(stack.copyWithCount(1));
		changed();
	}

	/** 最後に挿したものを取り出す。空なら空の品。 */
	public ItemStack takeLast() {
		if (items.isEmpty()) return ItemStack.EMPTY;
		ItemStack out = items.removeLast();
		changed();
		return out;
	}

	/** 中身を全部取り出す（壊した時。二重に落ちないように空にする）。 */
	public List<ItemStack> takeAll() {
		List<ItemStack> out = new ArrayList<>(items);
		items.clear();
		setChanged();
		return out;
	}

	private void changed() {
		updateColors();
		setChanged();
		if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	private void updateColors() {
		BouquetData data = flowers();
		int[] next = new int[BouquetScoring.MAX_FLOWERS];
		for (int i = 0; i < next.length; i++) next[i] = Bouquets.petalColor(data, i, SpecialTint.shiftOf(worldPosition.asLong() + i));
		colors = next;
	}

	/** 描画用のデータ：花の頭の色（0xRRGGBB、無い所は -1）。 */
	@Override
	public Object getRenderData() {
		return colors.clone();
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null) for (ItemStack stack : takeAll()) Block.popResource(level, pos, stack);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items.clear();
		input.read("items", ItemStack.CODEC.listOf()).ifPresent(items::addAll);
		int[] before = colors;
		updateColors();
		if (level != null && level.isClientSide() && !Arrays.equals(before, colors)) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!items.isEmpty()) output.store("items", ItemStack.CODEC.listOf(), List.copyOf(items));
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
