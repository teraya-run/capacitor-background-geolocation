package run.teraya.foregroundgeolocation;

import static org.junit.Assert.assertEquals;

import com.getcapacitor.annotation.CapacitorPlugin;
import org.junit.Test;

public class PluginRegistrationTest {

    @Test
    public void pluginNameMatchesTheJavaScriptRegistration() {
        CapacitorPlugin annotation = TerayaForegroundGeolocationPlugin.class.getAnnotation(CapacitorPlugin.class);
        assertEquals("TerayaForegroundGeolocation", annotation.name());
    }
}
