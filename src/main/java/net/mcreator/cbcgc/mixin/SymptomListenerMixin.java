package net.mcreator.cbcgc.mixin;

import com.mojang.blaze3d.audio.Listener;
import net.mcreator.cbcgc.client.CbcGcSymptomClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Scale final master gain once, including MASTER/UI/music; never modifies any saved volume option. */
@Mixin(Listener.class)
public abstract class SymptomListenerMixin {
    @ModifyVariable(method="setGain",at=@At("HEAD"),argsOnly=true)
    private float cbcGc$hearing(float volume) { return volume*CbcGcSymptomClient.hearingGain(); }
}
