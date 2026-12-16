package run.teraya.foregroundgeolocation;

import android.Manifest;
import com.getcapacitor.Plugin;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;

/** Capacitor entry point. {@code checkPermissions} and {@code requestPermissions} come from {@link Plugin}. */
@CapacitorPlugin(
    name = "TerayaForegroundGeolocation",
    permissions = {
        @Permission(alias = "location", strings = { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION })
    }
)
public class TerayaForegroundGeolocationPlugin extends Plugin {}
