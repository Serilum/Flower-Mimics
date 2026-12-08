package com.serilum.flowermimics.util;

import com.natamus.collective.functions.HashMapFunctions;
import com.serilum.flowermimics.config.ConfigHandler;
import com.serilum.flowermimics.data.MimicData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.TallFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.WeakHashMap;

public class Util {
	public static final WeakHashMap<Level, List<BlockPos>> flowersChecked = new WeakHashMap<>();
	public static final WeakHashMap<Level, List<BlockPos>> flowerIsAMimic = new WeakHashMap<>();

	public static boolean isFlowerAMimic(Level level, BlockPos blockPos) {
		if (HashMapFunctions.computeIfAbsent(flowersChecked, level, k -> new ArrayList<>()).contains(blockPos)) {
			return false;
		}
		if (HashMapFunctions.computeIfAbsent(flowerIsAMimic, level, k -> new ArrayList<>()).contains(blockPos)) {
			return true;
		}
		flowersChecked.get(level).add(blockPos);

		boolean isMimic = Math.random() <= ConfigHandler.flowerIsMimicChance;
		if (isMimic) {
			flowerIsAMimic.get(level).add(blockPos);
		}

		return isMimic;
	}

	// SHOULD TRANSFORM FUNCTION

	public static boolean isFlower(Block block) {
		return block instanceof FlowerBlock || block instanceof TallFlowerBlock;
	}

	public static void transformFlower(Level level, Player player, BlockPos flowerPos, Block flowerBlock) {
		if (!flowerIsAMimic.get(level).contains(flowerPos)) {
			return;
		}

		EntityType<?> mimicEntityType = MimicData.getMimicFromFlower(flowerBlock);
		if (mimicEntityType == null) {
			flowerIsAMimic.get(level).remove(flowerPos);
			return;
		}

		Entity mimic = mimicEntityType.create(level, EntitySpawnReason.EVENT);
		if (mimic == null) {
			return;
		}

		mimic.setPos(flowerPos.getX()+0.5, flowerPos.getY(), flowerPos.getZ()+0.5);
		mimic.addTag(Reference.MOD_ID + ".mimic");

		MutableComponent mimicNameComponent = flowerBlock.getName().append(" Mimic");
		mimic.setCustomName(mimicNameComponent.withStyle(ChatFormatting.GOLD));

		Identifier resourceLocation = level.registryAccess().lookupOrThrow(Registries.BLOCK).getKey(flowerBlock);
		mimic.addTag(Reference.MOD_ID + ".flower." + resourceLocation);

		if (ConfigHandler.removeFlowerBlockOnMimicSpawn) {
			mimic.addTag(Reference.MOD_ID + ".location." + flowerPos.getX() + "," + flowerPos.getY() + "," + flowerPos.getZ());

			if (flowerBlock instanceof TallFlowerBlock) {
				level.setBlock(flowerPos.immutable().above(), Blocks.AIR.defaultBlockState(), 3);
			}
			level.setBlock(flowerPos, Blocks.AIR.defaultBlockState(), 3);
		}

		if (ConfigHandler.showLightningOnMimicSpawn) {
			spawnLightning(level, flowerPos, player);
		}

		level.addFreshEntity(mimic);
	}

	public static Block getFlowerBlockFromTag(Level level, String flowerTag) {
		String flowerTagPrefix = Reference.MOD_ID + ".flower.";
		if (!flowerTag.startsWith(flowerTagPrefix)) {
			return null;
		}

		Identifier flowerBlockIdentifier = Identifier.tryParse(flowerTag.substring(flowerTagPrefix.length()));
		if (flowerBlockIdentifier == null) {
			return null;
		}

		Optional<Holder.Reference<Block>> flowerBlockOptionalReference = level.registryAccess().lookupOrThrow(Registries.BLOCK).get(flowerBlockIdentifier);
		if (flowerBlockOptionalReference.isEmpty()) {
			return null;
		}

		return flowerBlockOptionalReference.get().value();
	}

	public static void dropMimicItems(Level level, Vec3 mimicVec, Block flowerBlock, boolean flowerWasRemoved) {
		if (ConfigHandler.dropExtraItemsOnMimicDeath) {
			ItemStack mimicItemDropStack = MimicData.getFlowerMimicDrop(flowerBlock);
			if (!mimicItemDropStack.getItem().equals(Items.AIR)) {
				level.addFreshEntity(new ItemEntity(level, mimicVec.x, mimicVec.y + 1, mimicVec.z, mimicItemDropStack));
			}
		}

		if (ConfigHandler.dropFlowerItemOnMimicDeath && flowerWasRemoved) {
			ItemStack flowerItemStack = new ItemStack(flowerBlock, 1);
			level.addFreshEntity(new ItemEntity(level, mimicVec.x, mimicVec.y+1, mimicVec.z, flowerItemStack));
		}
	}

	public static void placeFlowerBlockOnMimicDeath(Level level, Vec3 mimicVec, Block flowerBlock, String locationTag) {
		if (ConfigHandler.placeFlowerBlockWhereMimicDies) {
			placeFlowerBlock(level, BlockPos.containing(mimicVec), flowerBlock);
		}

		if (ConfigHandler.replaceOriginalFlowerBlockOnMimicDeath) {
			BlockPos mimicSpawnBlockPos = getBlockPosFromLocationTag(locationTag);
			if (mimicSpawnBlockPos != null) {
				placeFlowerBlock(level, mimicSpawnBlockPos, flowerBlock);
			}
		}
	}

	public static BlockPos getBlockPosFromLocationTag(String locationTag) {
		String locationTagPrefix = Reference.MOD_ID + ".location.";
		if (!locationTag.startsWith(locationTagPrefix)) {
			return null;
		}

		String[] coordinates = locationTag.substring(locationTagPrefix.length()).split(",");
		if (coordinates.length != 3) {
			return null;
		}

		try {
			return new BlockPos(Integer.parseInt(coordinates[0]), Integer.parseInt(coordinates[1]), Integer.parseInt(coordinates[2]));
		}
		catch (NumberFormatException ignored) {
			return null;
		}
	}

	public static void placeFlowerBlock(Level level, BlockPos pos, Block flowerBlock) {
		if (!level.getBlockState(pos).getBlock().equals(Blocks.AIR)) {
			return;
		}

		HashMapFunctions.computeIfAbsent(flowersChecked, level, k -> new ArrayList<>()).add(pos.immutable());
		HashMapFunctions.computeIfAbsent(flowerIsAMimic, level, k -> new ArrayList<>()).remove(pos);

		BlockState flowerBlockState = flowerBlock.defaultBlockState();
		if (flowerBlock instanceof TallFlowerBlock) {
			TallFlowerBlock.placeAt(level, flowerBlockState, pos, 3);
		}
		else {
			level.setBlock(pos, flowerBlockState, 3);
		}

		if (ConfigHandler.showLightningOnFlowerBlockReturn) {
			spawnLightning(level, pos, null);
		}
	}

	public static void spawnLightning(Level level, BlockPos pos, Player player) {
		LightningBolt lightningBolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
		if (lightningBolt == null) {
			return;
		}

		lightningBolt.setPos(Vec3.atBottomCenterOf(pos));
		lightningBolt.entityTags().add("visualonly");
		level.addFreshEntity(lightningBolt);

		if (player != null) {
			player.playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 5.0F, 1.0F);
		}
	}

	public static void resetFlowerMimics(Level level) {
		flowersChecked.put(level, new ArrayList<>());
		flowerIsAMimic.put(level, new ArrayList<>());
	}
}