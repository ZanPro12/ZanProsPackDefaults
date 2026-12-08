package zanprotest;

import net.fabricmc.api.ModInitializer;
import org.spongepowered.asm.mixin.MixinEnvironment;

/** Test-only helper mod (never shipped): forces every registered mixin to apply at startup, so a broken target fails the test. */
public class MixinAudit implements ModInitializer {
    @Override
    public void onInitialize() {
        System.out.println("[MixinAudit] auditing all mixin targets...");
        MixinEnvironment.getCurrentEnvironment().audit();
        System.out.println("[MixinAudit] AUDIT COMPLETE");
    }
}
