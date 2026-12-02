package net.tangotek.tektopia.items;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.tangotek.tektopia.ModSoundEvents;

public class ItemHeart extends Item {
    public ItemHeart(Item.Properties props) {
        super(props);
    }

    @Override
    public int getEntityLifespan(ItemStack itemStack, Level level) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        Level level = entity.level();
        if (level.isClientSide) {
            if (level.random.nextInt(17) == 0) {
                level.playLocalSound(entity.getX() + 0.5, entity.getY() + 0.5, entity.getZ() + 0.5,
                        ModSoundEvents.twinkle.get(), SoundSource.BLOCKS,
                        Mth.nextFloat(level.random, 0.8F, 1.1F), Mth.nextFloat(level.random, 0.7F, 1.3F), false);
            }
            if (level.random.nextInt(4) == 0) {
                double x = entity.getX() + Mth.nextDouble(level.random, -3.0, 3.0);
                double y = entity.getY() + Mth.nextDouble(level.random, 0.5, 2.0);
                double z = entity.getZ() + Mth.nextDouble(level.random, -3.0, 3.0);
                level.addParticle(ParticleTypes.HEART, x, y, z, 0.0, level.random.nextDouble() * 0.2, 0.0);
            }
        }
        return false;
    }

    // TODO: right-click on a bed spawns a child (needs EntityChild, sounds)
}
