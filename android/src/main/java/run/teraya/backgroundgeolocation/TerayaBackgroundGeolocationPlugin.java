package run.teraya.backgroundgeolocation;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Skeleton of the plugin: the public API is declared, the recording is not implemented yet.
 * Every method answers "unimplemented" until the native service is written.
 */
@CapacitorPlugin(name = "TerayaBackgroundGeolocation")
public class TerayaBackgroundGeolocationPlugin extends Plugin {

    @PluginMethod
    public void checkPermissions(PluginCall call) {
        call.unimplemented("Not implemented yet");
    }

    @PluginMethod
    public void requestPermissions(PluginCall call) {
        call.unimplemented("Not implemented yet");
    }

    @PluginMethod
    public void start(PluginCall call) {
        call.unimplemented("Not implemented yet");
    }

    @PluginMethod
    public void stop(PluginCall call) {
        call.unimplemented("Not implemented yet");
    }

    @PluginMethod
    public void getStatus(PluginCall call) {
        call.unimplemented("Not implemented yet");
    }

    @PluginMethod
    public void getLocations(PluginCall call) {
        call.unimplemented("Not implemented yet");
    }

    @PluginMethod
    public void clear(PluginCall call) {
        call.unimplemented("Not implemented yet");
    }
}
