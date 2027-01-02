package com.example.examplemod.rootimpact.sigil;

import com.example.examplemod.ExampleMod;
import com.example.examplemod.rootimpact.compat.avatar.GnosisContent;
import com.example.examplemod.rootimpact.content.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Returns a lost bound sigil to its configured monolith pedestal without cloning the stack. */
public final class SigilReturnService {
    private SigilReturnService() {}

    public static boolean returnToPedestal(ItemEntity original) {
        if (!(original.level() instanceof ServerLevel sourceLevel)) return false;

        ItemStack originalStack = original.getItem();
        if (!GnosisContent.isBoundSigil(originalStack)) return false;
        var element = GnosisContent.elementOf(originalStack);
        if (element == null) return false;

        SigilAnchorData.Anchor anchor = SigilAnchorData.get(sourceLevel).getAnchor(element);
        if (anchor == null) {
            ExampleMod.LOGGER.error("Root Impact: у сигила {} нет сохранённой точки возврата; предмет оставлен неуничтожаемым.", element);
            return false;
        }

        ResourceKey<Level> dimensionKey = ResourceKey.create(Registries.DIMENSION, anchor.dimension());
        ServerLevel destination = sourceLevel.getServer().getLevel(dimensionKey);
        if (destination == null) {
            ExampleMod.LOGGER.error("Root Impact: измерение {} для возврата сигила {} сейчас недоступно.", anchor.dimension(), element);
            return false;
        }

        BlockPos pedestalPos = anchor.position();
        destination.getChunkAt(pedestalPos);
        var pedestalState = destination.getBlockState(pedestalPos);
        if (pedestalState.isAir()) {
            destination.setBlockAndUpdate(pedestalPos, ModContent.SIGIL_PEDESTAL.get().defaultBlockState());
        }
        // Never overwrite a block placed at the configured coordinate after setup.
        // If the pedestal was removed and the position occupied, the sigil rests above that block.
        double displayY = pedestalPos.getY() + 1.18;
        ItemEntity returned = new ItemEntity(destination,
                pedestalPos.getX() + 0.5,
                displayY,
                pedestalPos.getZ() + 0.5,
                originalStack.copy());
        returned.setDefaultPickUpDelay();

        if (!destination.addFreshEntity(returned)) {
            returned.discard();
            return false;
        }

        original.discard();
        ExampleMod.LOGGER.info("Root Impact: сигил {} возвращён на пьедестал {} в {}.",
                element, pedestalPos, anchor.dimension());
        return true;
    }
}
