package run.teraya.backgroundgeolocation;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

/**
 * Foreground service (type location) that records GPS fixes into the local store, independently
 * of the WebView. Started from the visible app by the plugin; never restarted by the system
 * (START_NOT_STICKY); never started at boot.
 */
public class LocationService extends Service implements LocationListener {

    static final String ACTION_STOP = "run.teraya.backgroundgeolocation.STOP";
    private static final String CHANNEL_ID = "teraya_bg_geolocation";
    private static final int NOTIFICATION_ID = 7296;
    private static final long TICK_MS = 5000;

    private static volatile boolean active;
    private static volatile LocationService instance;
    private static volatile String gpsState = "searching";

    /** True from the moment a session is being started until it ended, in this process. */
    static boolean isActive() {
        return active;
    }

    static void setActive(boolean value) {
        active = value;
        if (!value) {
            gpsState = "searching";
        }
    }

    static String gpsState() {
        return gpsState;
    }

    static int discardedCount(int stored) {
        LocationService s = instance;
        Recorder r = s == null ? null : s.recorder;
        return r == null ? stored : r.discarded();
    }

    /** Stops the recording service of this process, if any. Returns false when none was alive. */
    static boolean stopRecording(String reason) {
        LocationService s = instance;
        if (s == null) {
            return false;
        }
        s.finish(reason);
        return true;
    }

    private final Object lock = new Object();
    private LocationStore store;
    private LocationManager locationManager;
    private HandlerThread thread;
    private Handler handler;
    private SessionInfo session;
    private Recorder recorder;
    private boolean finished;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            synchronized (lock) {
                if (finished) {
                    return;
                }
                if (
                    ContextCompat.checkSelfPermission(LocationService.this, Manifest.permission.ACCESS_FINE_LOCATION) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    finishLocked("permission_revoked");
                    return;
                }
                store.saveDiscardedCount(session.sessionId, recorder.discarded());
                refreshGpsState();
                handler.postDelayed(this, TICK_MS);
            }
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        store = LocationStore.get(this);
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            if (!stopRecording("notification")) {
                stopSelf();
            }
            return START_NOT_STICKY;
        }
        if (recorder != null) {
            return START_NOT_STICKY; // already recording
        }
        SessionInfo s = null;
        try {
            s = store.getSession();
        } catch (StorageException e) {
            // handled below as "nothing to record"
        }
        boolean valid = s != null && SessionInfo.RUNNING.equals(s.state) && active;
        // startForeground must always be called after startForegroundService, even to give up.
        showForeground(valid ? s.config : null);
        if (!valid) {
            stopSelf();
            return START_NOT_STICKY;
        }
        begin(s);
        return START_NOT_STICKY;
    }

    private void begin(SessionInfo s) {
        session = s;
        int already = store.count(s.sessionId);
        recorder = new Recorder(s.config, store, s.sessionId, already);
        thread = new HandlerThread("teraya-bg-geolocation");
        thread.start();
        handler = new Handler(thread.getLooper());
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        instance = this;
        synchronized (lock) {
            try {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    s.config.providerIntervalMs(),
                    0f,
                    this,
                    thread.getLooper()
                );
            } catch (SecurityException e) {
                finishLocked("permission_revoked");
                return;
            } catch (IllegalArgumentException e) {
                // No GPS provider on this device: the state stays "disabled", nothing is recorded.
            }
            refreshGpsState();
            handler.postDelayed(tick, TICK_MS);
        }
        EventBridge.emitStatus(this);
    }

    private void showForeground(StartConfig config) {
        String title = config == null ? "Location recording" : config.title;
        String text = config == null ? "" : config.text;
        String stopLabel = config == null ? "Stop" : config.stopActionLabel;
        String channelName = config == null ? StartConfig.DEFAULT_CHANNEL_NAME : config.channelName;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, channelName, NotificationManager.IMPORTANCE_LOW);
            if (config != null && config.channelDescription != null) {
                channel.setDescription(config.channelDescription);
            }
            channel.setShowBadge(false);
            nm.createNotificationChannel(channel);
        }
        int icon = R_icon(config == null ? null : config.smallIcon);
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE);
        Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (launch != null) {
            launch.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            b.setContentIntent(
                PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)
            );
        }
        Intent stop = new Intent(this, LocationService.class).setAction(ACTION_STOP);
        b.addAction(
            0,
            stopLabel,
            PendingIntent.getService(this, 1, stop, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)
        );
        Notification n = b.build();
        ServiceCompat.startForeground(this, NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
    }

    /** The host app's drawable named {@code name}, else the plugin's generic icon. */
    private int R_icon(String name) {
        if (name != null) {
            int id = getResources().getIdentifier(name, "drawable", getPackageName());
            if (id == 0) {
                id = getResources().getIdentifier(name, "mipmap", getPackageName());
            }
            if (id != 0) {
                return id;
            }
        }
        return R.drawable.teraya_bg_geolocation_icon;
    }

    @Override
    public void onLocationChanged(Location l) {
        synchronized (lock) {
            if (finished || recorder == null) {
                return;
            }
            Recorder.Outcome outcome = recorder.onFix(toFix(l));
            if (outcome == Recorder.Outcome.STORED || outcome == Recorder.Outcome.STORED_THEN_FULL) {
                EventBridge.emitLocation(recorder.lastStored);
            }
            if (outcome == Recorder.Outcome.STORAGE_ERROR) {
                finishLocked("storage_error");
            } else if (outcome == Recorder.Outcome.STORED_THEN_FULL) {
                finishLocked("overflow");
            } else {
                refreshGpsState();
            }
        }
    }

    private static Fix toFix(Location l) {
        Boolean mock;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            mock = l.isMock();
        } else {
            mock = l.isFromMockProvider();
        }
        return new Fix(
            l.getTime(),
            l.getElapsedRealtimeNanos() / 1_000_000L,
            l.getLatitude(),
            l.getLongitude(),
            l.getAccuracy(),
            l.hasAltitude() ? (Double) l.getAltitude() : null,
            l.hasSpeed() ? (Double) (double) l.getSpeed() : null,
            l.hasBearing() ? (Double) (double) l.getBearing() : null,
            mock
        );
    }

    /** Recomputes the GPS state and emits a status event when it changed. */
    private void refreshGpsState() {
        String next;
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            next = "disabled";
        } else {
            Long contact = recorder == null ? null : recorder.lastContactElapsedMs();
            boolean fresh = contact != null && SystemClock.elapsedRealtime() - contact <= Math.max(session.config.gapThresholdMs, 5000);
            next = fresh ? "ok" : "searching";
        }
        if (!next.equals(gpsState)) {
            gpsState = next;
            final Context context = this;
            if (handler != null) {
                handler.post(() -> EventBridge.emitStatus(context));
            }
        }
    }

    void finish(String reason) {
        synchronized (lock) {
            finishLocked(reason);
        }
    }

    /** Ends the session: persists the end state first, then releases the GPS and the notification. */
    private void finishLocked(String reason) {
        if (finished) {
            return;
        }
        finished = true;
        try {
            locationManager.removeUpdates(this);
        } catch (RuntimeException e) {
            // already released
        }
        if (handler != null) {
            handler.removeCallbacks(tick);
        }
        try {
            store.markStopped(session.sessionId, reason, System.currentTimeMillis(), recorder.discarded());
        } catch (RuntimeException e) {
            try {
                store.markInterrupted(session.sessionId);
            } catch (RuntimeException ignored) {
                // The stored state stays "running": it will be reported as interrupted.
            }
        }
        setActive(false);
        instance = null;
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
        stopSelf();
        EventBridge.emitStatus(this);
    }

    @Override
    public void onDestroy() {
        synchronized (lock) {
            if (!finished && session != null) {
                finished = true;
                try {
                    locationManager.removeUpdates(this);
                    store.markInterrupted(session.sessionId);
                } catch (RuntimeException e) {
                    // nothing more can be done
                }
                setActive(false);
                instance = null;
                EventBridge.emitStatus(this);
            }
        }
        if (thread != null) {
            thread.quitSafely();
        }
        super.onDestroy();
    }

    @Override
    public void onProviderEnabled(String provider) {
        synchronized (lock) {
            if (!finished && recorder != null) {
                refreshGpsState();
            }
        }
    }

    @Override
    public void onProviderDisabled(String provider) {
        synchronized (lock) {
            if (!finished && recorder != null) {
                refreshGpsState();
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onStatusChanged(String provider, int status, Bundle extras) {
        // Required on Android before 10 (the method is abstract there); nothing to do.
    }
}
