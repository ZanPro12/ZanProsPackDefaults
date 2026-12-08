import org.spongepowered.asm.mixin.MixinEnvironment;

/** Test-only: applies every client-side mixin; a missing target throws. */
public final class ClientChecks {
    public static void main(String[] args) {
        MixinEnvironment.getCurrentEnvironment().audit();
        System.out.println("CHECK client mixin audit complete");
    }
}
