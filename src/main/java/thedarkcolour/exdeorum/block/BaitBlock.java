/*
 * Ex Deorum
 * Copyright (c) 2024 thedarkcolour
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package thedarkcolour.exdeorum.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import thedarkcolour.exdeorum.config.EConfig;
import thedarkcolour.exdeorum.recipe.BaitRecipe;
import thedarkcolour.exdeorum.recipe.RecipeUtil;

/**
 * A bait placed in the world. Once no player is nearby and the environment matches its
 * {@link BaitRecipe}, the bait is eaten and the mob from the recipe appears in its place.
 */
public class BaitBlock extends Block implements SimpleWaterloggedBlock {
    public static final MapCodec<BaitBlock> CODEC = simpleCodec(BaitBlock::new);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 2.0, 13.0);
    // How often (in ticks) a bait checks its surroundings
    public static final int CHECK_INTERVAL = 20;

    public BaitBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends BaitBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = defaultBlockState().setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return Block.canSupportCenter(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }

        return direction == Direction.DOWN && !state.canSurvive(level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(this)) {
            level.scheduleTick(pos, this, CHECK_INTERVAL);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (getStatus(level, pos, state) == Status.READY && random.nextDouble() < EConfig.SERVER.baitSpawnChance.get()) {
            var recipe = getRecipe();
            if (recipe != null && spawn(state, level, pos, random, recipe)) {
                return;
            }
        }

        level.scheduleTick(pos, this, CHECK_INTERVAL);
    }

    private boolean spawn(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, BaitRecipe recipe) {
        var entity = recipe.entity().create(level, EntitySpawnReason.TRIGGERED);
        if (entity == null) {
            return false;
        }

        double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
        entity.snapTo(x, y, z, random.nextFloat() * 360.0f, 0.0f);

        if (entity instanceof Mob mob) {
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.TRIGGERED, null);
            // Baited mobs (fish especially) should not despawn like natural ones
            mob.setPersistenceRequired();
        }
        if (entity instanceof AgeableMob ageable) {
            ageable.setBaby(random.nextDouble() < EConfig.SERVER.baitChildChance.get());
        }

        // Eat the bait before the mob appears, so the mob is not stuck inside it
        level.setBlock(pos, state.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.addFreshEntityWithPassengers(entity);

        level.sendParticles(ParticleTypes.HEART, x, y + 0.5, z, 5, 0.3, 0.3, 0.3, 0.0);
        level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.5f, 1.0f);
        return true;
    }

    /** @return The bait recipe for this bait, or {@code null} if no recipe (or no recipe cache) is loaded */
    public @Nullable BaitRecipe getRecipe() {
        return RecipeUtil.getBaitRecipe(asItem());
    }

    /**
     * Works on both sides, as long as recipes are loaded. Also used by Jade/TOP.
     */
    public Status getStatus(Level level, BlockPos pos, BlockState state) {
        if (!EConfig.SERVER.baitsEnabled.get()) {
            return Status.DISABLED;
        }
        var recipe = getRecipe();
        if (recipe == null) {
            return Status.NO_RECIPE;
        }
        if (recipe.requiresWater() && !state.getValue(WATERLOGGED)) {
            return Status.NEEDS_WATER;
        }
        if (!recipe.isValidEnvironment(level.getBlockState(pos.below()))) {
            return Status.WRONG_ENVIRONMENT;
        }
        if (level.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, EConfig.SERVER.baitPlayerRadius.get())) {
            return Status.PLAYER_NEARBY;
        }
        return Status.READY;
    }

    public enum Status {
        DISABLED,
        NO_RECIPE,
        NEEDS_WATER,
        WRONG_ENVIRONMENT,
        PLAYER_NEARBY,
        READY
    }
}
