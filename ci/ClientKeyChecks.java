import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

/** Pack Defaults only: creates the Autofish key the way XPlus Autofish does and checks the new default. */
public final class ClientKeyChecks {
    public static void main(String[] args) {
        ClientChecks.main(args);
        int v = InputConstants.getKey("key.keyboard.v").getValue();
        KeyMapping autofish = new KeyMapping("key.autofish.open_gui", InputConstants.Type.KEYBOARD, v, KeyMapping.Category.MISC);
        KeyMapping other = new KeyMapping("key.test.other", InputConstants.Type.KEYBOARD, v, KeyMapping.Category.MISC);
        System.out.println("CHECK autofish default = " + autofish.getDefaultKey().getName() + ", other = " + other.getDefaultKey().getName());
        boolean ok = autofish.getDefaultKey().getName().equals("key.keyboard.grave.accent")
                && autofish.saveString().equals("key.keyboard.grave.accent")
                && other.getDefaultKey().getName().equals("key.keyboard.v");
        System.out.println(ok ? "CHECK KEYS PASS" : "CHECK KEYS FAIL");
    }
}
