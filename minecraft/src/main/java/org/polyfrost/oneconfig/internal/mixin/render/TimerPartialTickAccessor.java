package org.polyfrost.oneconfig.internal.mixin.render;

//? if > 1.8.9 && < 1.21.4 {
import net.minecraft.client.Timer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Timer.class)
public interface TimerPartialTickAccessor {
    @Accessor("partialTick")
    float oneconfig$partialTick();
}
//? }
