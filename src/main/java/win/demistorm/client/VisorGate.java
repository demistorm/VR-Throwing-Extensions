package win.demistorm.client;

// Reflection only check so no Visor classes load here
public final class VisorGate {
    private VisorGate() {}

    private static final boolean VISOR_PRESENT = checkPresent();

    private static boolean checkPresent() {
        try {
            Class.forName("org.vmstudio.visor.api.VisorAPI");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public static boolean isVisorPresent() {
        return VISOR_PRESENT;
    }
}
