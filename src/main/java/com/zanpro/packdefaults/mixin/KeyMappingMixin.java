package com.zanpro.packdefaults.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.zanpro.packdefaults.PackDefaults;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({KeyMapping.class})
public abstract class KeyMappingMixin {
    @Inject(
        method = {"<init>*"},
        at = {@At("RETURN")}
    )
    private void zanprospackdefaults$replaceDefaultKey(CallbackInfo callback) {
        KeyMapping self = (KeyMapping)(Object)this;
        String newDefault = PackDefaults.newDefaultKeyFor(self.getName());
        if (newDefault != null) {
            Key key = InputConstants.getKey(newDefault);
            ((KeyMappingAccessor)self).zanprospackdefaults$setDefaultKey(key);
            self.setKey(key);
        }
    }
}
