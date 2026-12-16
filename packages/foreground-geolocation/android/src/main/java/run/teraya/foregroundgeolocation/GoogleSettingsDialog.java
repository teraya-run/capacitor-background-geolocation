package run.teraya.foregroundgeolocation;

import android.app.Activity;
import androidx.activity.result.IntentSenderRequest;
import com.google.android.gms.common.api.ResolvableApiException;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.LocationSettingsRequest;
import java.util.function.Consumer;

/** The system dialog of Google Play services that turns location on. */
final class GoogleSettingsDialog {

    private GoogleSettingsDialog() {}

    /**
     * @param launch shows the dialog; its outcome is read by the caller
     * @param done called when no dialog is shown: {@code true} if the settings already allow
     *     positions, {@code false} if no dialog can fix them
     */
    static void show(Activity activity, StartConfig config, Consumer<IntentSenderRequest> launch, Consumer<Boolean> done) {
        LocationSettingsRequest request = new LocationSettingsRequest.Builder()
            .addLocationRequest(GoogleFusedProvider.request(config))
            .build();
        LocationServices.getSettingsClient(activity)
            .checkLocationSettings(request)
            .addOnSuccessListener((response) -> done.accept(true))
            .addOnFailureListener((e) -> {
                if (e instanceof ResolvableApiException) {
                    launch.accept(new IntentSenderRequest.Builder(((ResolvableApiException) e).getResolution()).build());
                } else {
                    done.accept(false);
                }
            });
    }
}
