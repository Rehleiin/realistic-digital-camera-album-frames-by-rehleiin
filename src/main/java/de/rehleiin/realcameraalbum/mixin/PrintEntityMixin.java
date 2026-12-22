package de.rehleiin.realcameraalbum.mixin;

import com.itsthejimjam.realcamera.print.PrintEntity;
import de.rehleiin.realcameraalbum.PhotoFrames;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(PrintEntity.class)
public abstract class PrintEntityMixin extends HangingEntity {
    private PrintEntityMixin(EntityType<? extends HangingEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return PhotoFrames.isIndestructible(((PrintEntity) (Object) this).print()) || super.ignoreExplosion(explosion);
    }
}
