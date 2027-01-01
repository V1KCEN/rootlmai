package com.example.examplemod.mixin.avatar;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Corrects Tunneling's position context without changing its eligibility checks or six-direction Tier IV traversal.
 * All drops, post-break processing, block replacement and particles use the actual processed BlockPos.
 */
@Pseudo
@Mixin(targets = "com.avatarmod.bending.earth.Tunneling$Action", remap = false)
public abstract class TunnelingActionMixin {
    @Unique
    private static final Logger ROOT$LOGGER = LoggerFactory.getLogger("RootImpact/Tunneling");

    @Unique
    private final Set<BlockPos> root$processedOrePositions = new HashSet<>();

    @Inject(method = "part", at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void root$processTunnelBlock(BlockPos pos, BlockState state, CallbackInfo ci) {
        try {
            ServerPlayer player = root$player();
            ServerLevel world = player.serverLevel();

            if (root$isOre(state)) {
                if (!root$processedOrePositions.add(pos.immutable())) {
                    ci.cancel();
                    return;
                }

                ItemStack tool = root$pick();
                List<ItemStack> generated = Block.getDrops(state, world, pos, null, player, tool);
                ItemStack oneDrop = root$singleDrop(generated, state);

                state.spawnAfterBreak(world, pos, tool, true);
                Block.popResource(world, pos, oneDrop);
                root$awardWorkXp(player, 0.4F);
            } else {
                ItemStack blockItem = new ItemStack(root$solid(state).getBlock());
                if (world.getRandom().nextFloat() < 0.20F) {
                    Block.popResource(world, pos, blockItem);
                } else if (!root$stow(player, blockItem)) {
                    // A failed roll still preserves the block: store it or drop one item if no pouch can accept it.
                    Block.popResource(world, pos, blockItem);
                }
            }

            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            root$sendBlockParticles(world, pos, state, 8, 0.32D, 0.12D);
            ci.cancel();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            ROOT$LOGGER.error("Tunneling.Action.part failed; keeping the original block rather than risking duplicate drops.", error);
            ci.cancel();
        }
    }

    @Inject(method = "drawVeins", at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void root$processVeins(BlockPos center, Set<BlockPos> initialSet, CallbackInfo ci) {
        try {
            ServerPlayer player = root$player();
            ServerLevel world = player.serverLevel();

            // Preserve Avatar's original seed traversal: six adjacent directions, independent 16-block cap per seed.
            for (Direction direction : Direction.values()) {
                BlockPos start = center.relative(direction);
                BlockState firstOre = world.getBlockState(start);
                if (initialSet.contains(start) || root$processedOrePositions.contains(start) || !root$isOre(firstOre)) {
                    continue;
                }

                ArrayDeque<BlockPos> queue = new ArrayDeque<>();
                Set<BlockPos> seen = new HashSet<>();
                queue.add(start);
                seen.add(start);

                int processed = 0;
                while (!queue.isEmpty() && processed < 16) {
                    BlockPos orePos = queue.poll();
                    if (root$processedOrePositions.contains(orePos)) continue;

                    BlockState oreState = world.getBlockState(orePos);
                    if (!oreState.is(firstOre.getBlock())) continue;

                    // Call Avatar's original private eligibility method: tier/depth/metal/AirDebris checks remain intact.
                    if (!root$diggable(orePos, oreState)) continue;

                    ItemStack tool = root$pick();
                    List<ItemStack> generated = Block.getDrops(oreState, world, orePos, null, player, tool);
                    ItemStack oneDrop = root$singleDrop(generated, oreState);
                    BlockState hostRock = root$rockOf(oreState);

                    // Claim the position before any side effects so adjacent seeds cannot process it twice.
                    if (!root$processedOrePositions.add(orePos.immutable())) continue;

                    oreState.spawnAfterBreak(world, orePos, tool, true);
                    Block.popResource(world, orePos, oneDrop);
                    world.setBlock(orePos, hostRock, 3);
                    root$sendBlockParticles(world, orePos, oreState, 6, 0.3D, 0.1D);
                    root$awardWorkXp(player, 0.4F);
                    processed++;

                    for (Direction nextDirection : Direction.values()) {
                        BlockPos next = orePos.relative(nextDirection);
                        if (!initialSet.contains(next)
                                && !root$processedOrePositions.contains(next)
                                && next.distManhattan(center) <= 6
                                && seen.add(next)) {
                            queue.add(next);
                        }
                    }
                }
            }
            ci.cancel();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            ROOT$LOGGER.error("Tunneling.Action.drawVeins failed; any unprocessed ore is left in place.", error);
            ci.cancel();
        }
    }

    @Unique
    private static void root$sendBlockParticles(ServerLevel world, BlockPos pos, BlockState state,
                                                 int count, double spread, double speed) {
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                count, spread, spread, spread, speed);
    }

    @Unique
    private ServerPlayer root$player() throws ReflectiveOperationException {
        for (Class<?> type = getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField("player");
                field.setAccessible(true);
                return (ServerPlayer) field.get(this);
            } catch (NoSuchFieldException ignored) {
                // BendingAction owns the inherited protected player field.
            }
        }
        throw new NoSuchFieldException("BendingAction.player");
    }

    @Unique
    private boolean root$isOre(BlockState state) throws ReflectiveOperationException {
        Class<?> tunneling = Class.forName("com.avatarmod.bending.earth.Tunneling", false, getClass().getClassLoader());
        return (boolean) tunneling.getMethod("ore", BlockState.class).invoke(null, state);
    }

    @Unique
    private BlockState root$rockOf(BlockState state) throws ReflectiveOperationException {
        Class<?> tunneling = Class.forName("com.avatarmod.bending.earth.Tunneling", false, getClass().getClassLoader());
        Method method = tunneling.getDeclaredMethod("rockOf", BlockState.class);
        method.setAccessible(true);
        return (BlockState) method.invoke(null, state);
    }

    @Unique
    private BlockState root$solid(BlockState state) throws ReflectiveOperationException {
        Class<?> earth = Class.forName("com.avatarmod.bending.earth.Earth", false, getClass().getClassLoader());
        return (BlockState) earth.getMethod("solid", BlockState.class).invoke(null, state);
    }

    @Unique
    private boolean root$stow(ServerPlayer player, ItemStack stack) throws ReflectiveOperationException {
        Class<?> pouch = Class.forName("com.avatarmod.item.EarthPouchItem", false, getClass().getClassLoader());
        return (boolean) pouch.getMethod("stow", Player.class, ItemStack.class).invoke(null, player, stack);
    }

    @Unique
    private boolean root$diggable(BlockPos pos, BlockState state) throws ReflectiveOperationException {
        Method method = getClass().getDeclaredMethod("diggable", BlockPos.class, BlockState.class);
        method.setAccessible(true);
        return (boolean) method.invoke(this, pos, state);
    }

    @Unique
    private ItemStack root$pick() throws ReflectiveOperationException {
        Method method = getClass().getDeclaredMethod("pick");
        method.setAccessible(true);
        return (ItemStack) method.invoke(this);
    }

    @Unique
    private void root$awardWorkXp(ServerPlayer player, float amount) throws ReflectiveOperationException {
        ClassLoader loader = getClass().getClassLoader();
        Class<?> progression = Class.forName("com.avatarmod.bending.Progression", false, loader);
        Class<?> element = Class.forName("com.avatarmod.bending.Element", false, loader);
        Class<?> elements = Class.forName("com.avatarmod.bending.Elements", false, loader);
        Object earth = elements.getField("EARTH").get(null);
        progression.getMethod("addWorkXp", ServerPlayer.class, element, float.class).invoke(null, player, earth, amount);
    }

    @Unique
    private static ItemStack root$singleDrop(List<ItemStack> generated, BlockState state) {
        for (ItemStack stack : generated) {
            if (!stack.isEmpty()) {
                ItemStack one = stack.copy();
                one.setCount(1);
                return one;
            }
        }
        // A registered ore whose loot table returns no stack still yields one deterministic item.
        return new ItemStack(state.getBlock());
    }
}
