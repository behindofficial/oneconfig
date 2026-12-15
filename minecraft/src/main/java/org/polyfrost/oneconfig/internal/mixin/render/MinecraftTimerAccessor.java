package org.polyfrost.oneconfig.internal.mixin.render;

//? if > 1.8.9 && < 1.21.4 {
import net.minecraft.client.Minecraft;
import net.minecraft.client.Timer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftTimerAccessor {
    @Accessor("timer")
    Timer oneconfig$timer();
}
//? }
