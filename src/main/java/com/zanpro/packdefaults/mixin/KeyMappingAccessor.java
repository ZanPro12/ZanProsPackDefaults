package com.zanpro.packdefaults.mixin;

import com.mojang.blaze3d.platform.InputConstants.Key;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({KeyMapping.class})
public interface KeyMappingAccessor {
    @Mutable
    @Accessor("defaultKey")
    void zanprospackdefaults$setDefaultKey(Key key);
}
