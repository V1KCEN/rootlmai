package com.example.examplemod.rootimpact.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** Брошенный порошок разоблачения: при любом столкновении создаёт облако и исчезает (только на сервере). */
public class RevelationPowderEntity extends ThrowableItemProjectile {

    public RevelationPowderEntity(EntityType<? extends RevelationPowderEntity> type, Level level) {
        super(type, level);
    }

    public RevelationPowderEntity(Level level, LivingEntity owner) {
        super(ModContent.REVELATION_POWDER_ENTITY.get(), owner, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModContent.REVELATION_POWDER.get();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (this.level() instanceof ServerLevel serverLevel) {
            RevelationClouds.spawn(serverLevel, result.getLocation());
            this.discard();
        }
    }
}
