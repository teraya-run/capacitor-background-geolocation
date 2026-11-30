package run.teraya.backgroundgeolocation;

import static org.junit.Assert.assertEquals;

import com.getcapacitor.annotation.CapacitorPlugin;
import org.junit.Test;

public class SkeletonTest {

    @Test
    public void pluginNameMatchesTheJavaScriptRegistration() {
        CapacitorPlugin annotation = TerayaBackgroundGeolocationPlugin.class.getAnnotation(CapacitorPlugin.class);
        assertEquals("TerayaBackgroundGeolocation", annotation.name());
    }
}
