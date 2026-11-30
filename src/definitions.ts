import type { PluginListenerHandle } from '@capacitor/core';

/**
 * State of a runtime permission.
 */
export type PermissionState = 'granted' | 'denied' | 'prompt' | 'prompt-with-rationale';

export interface PermissionStatus {
  /** Precise location while the app is in use. Background location is never requested. */
  location: PermissionState;
  /** Notifications (Android 13+). Needed for the foreground service notification to be visible. */
  notifications: PermissionState;
}

/**
 * Options of `start()`. Every numeric option must be a finite number greater than zero, and
 * `maxStoredLocations` must be within its range; otherwise `start()` rejects with `INVALID_OPTION`.
 */
export interface StartOptions {
  /**
   * Content of the persistent notification shown while recording.
   * The strings are provided by the host app (the plugin ships none), so they can be localised.
   * Tapping the notification brings the host app back to the foreground (its launcher activity).
   */
  notification: {
    title: string;
    text: string;
    /** Label of the action button that stops the recording from the notification. */
    stopActionLabel: string;
    /**
     * Name of a drawable resource of the host app, used as the notification small icon
     * (Android requires one). When omitted, the plugin's generic default icon is used.
     */
    smallIcon?: string;
    /**
     * Name of the notification channel, as shown in the Android system settings
     * (Android 8+). The plugin ships no localised text, so pass a translated name.
     * @default 'Location recording'
     */
    channelName?: string;
    /** Description of the notification channel, shown in the system settings. Optional. */
    channelDescription?: string;
  };
  /** Minimum time between two recorded positions, in milliseconds. @default 1000 */
  minIntervalMs?: number;
  /** Minimum distance between two recorded positions, in meters. @default 5 */
  minDistanceMeters?: number;
  /**
   * A silence longer than this starts a new segment instead of continuing the current one,
   * in milliseconds. @default 15000
   */
  gapThresholdMs?: number;
  /**
   * Positions whose horizontal accuracy is worse (greater) than this value, in meters, are
   * not stored; they are only counted in {@link Status.discardedCount}. No filter when omitted.
   * A position rejected for its accuracy is not GPS contact: it does not reset `gapThresholdMs`.
   * A position skipped by `minIntervalMs` or `minDistanceMeters` is contact (standing still never
   * starts a segment); distances are measured from the last stored position. Simulated (mock)
   * positions are never filtered out by the plugin: see {@link Location.isMock}.
   */
  maxAccuracyMeters?: number;
  /**
   * Maximum number of positions kept in the buffer, from 1 to 500000 (out-of-range values
   * reject `start()`). When reached, recording stops and `overflow` is reported. Nothing is
   * overwritten. At 1 position per second, 100000 positions cover about 28 hours and use about
   * 11 MB of storage. @default 50000
   */
  maxStoredLocations?: number;
}

export interface Location {
  /** Strictly increasing sequence number, never reused for the data of this app installation (not even across sessions). Clearing the app data, or the replacement of a corrupt database (the old file is kept aside and its positions are no longer readable through the API), restarts it: key your cursors by `sessionId` too. Use it as the cursor of {@link TerayaBackgroundGeolocationPlugin.getLocations}. */
  seq: number;
  sessionId: string;
  /**
   * Continuous run of positions. A new segment starts after a GPS interruption.
   * Never draw a line, or compute a distance, across two segments.
   */
  segment: number;
  /** Time of the GPS fix, in milliseconds since the Unix epoch (UTC) (`Location.getTime()`). Not guaranteed increasing: only `seq` is. */
  time: number;
  latitude: number;
  longitude: number;
  /**
   * Monotonic time of the fix, in milliseconds since the device booted (Android
   * `elapsedRealtimeNanos`). Unlike `time`, it is not affected by clock changes: use it to
   * compute intervals and speeds between two positions of the same session. Reset at reboot, but a
   * session never spans a reboot: compare values within one session only.
   */
  elapsedRealtimeMs: number;
  /** Horizontal accuracy, in meters. */
  accuracy: number;
  altitude: number | null;
  /** Speed in meters per second. */
  speed: number | null;
  /** Bearing in degrees, 0 to 360. */
  bearing: number | null;
  /**
   * `true` when Android reports the fix as coming from a mock location provider
   * (`isFromMockProvider()` on Android 7-11, `isMock()` on Android 12+). `false` only means
   * Android did not flag it: it is **not** proof that the position is genuine (rooted or hooked
   * devices are not detected). `null` if the platform gave no information. The plugin records
   * mock positions like any other: the host app decides what to do with them.
   */
  isMock: boolean | null;
}

/**
 * Codes of rejected calls, in `error.code` (Capacitor `call.reject(message, code)`). On the web
 * every method rejects with Capacitor's `UNAVAILABLE`.
 * - `start()`: SESSION_EXISTS, ALREADY_RUNNING, NOT_VISIBLE, PERMISSION_DENIED, INVALID_OPTION.
 * - `getLocations()`: UNKNOWN_SESSION; INVALID_OPTION for an empty `sessionId` or an `after` that is negative or not a whole number.
 * - `requestPermissions()`: INVALID_OPTION for an unknown permission name.
 * - any method that reads or writes the stored positions (`start`, `stop`, `getStatus`, `getLocations`, `clear`): STORAGE_ERROR when the local database cannot be read or written.
 * - `clear()`: SESSION_MISMATCH, RUNNING. Clearing when nothing is stored succeeds, even with a `sessionId`.
 *   `RUNNING` is a refused `clear()`; `ALREADY_RUNNING` is a refused `start()`.
 */
export type ErrorCode =
  | 'SESSION_EXISTS'
  | 'ALREADY_RUNNING'
  | 'NOT_VISIBLE'
  | 'PERMISSION_DENIED'
  | 'INVALID_OPTION'
  | 'UNKNOWN_SESSION'
  | 'SESSION_MISMATCH'
  | 'RUNNING'
  | 'STORAGE_ERROR';

export type TrackingState = 'idle' | 'running' | 'stopped' | 'interrupted';

export type StopReason = 'stop_call' | 'notification' | 'permission_revoked' | 'overflow' | 'storage_error';

/**
 * GPS reception of the recording.
 * - `ok`: acceptable fixes are arriving.
 * - `searching`: recording, but no acceptable fix for `gapThresholdMs` (at least 5 s), or none yet.
 * - `disabled`: recording, but the GPS is switched off in the device settings.
 * - `inactive`: no recording is running (`state` is `idle`, `stopped` or `interrupted`); the plugin
 *   is not listening to the GPS and does not report the device's location setting.
 */
export type GpsState = 'ok' | 'searching' | 'disabled' | 'inactive';

export interface Status {
  /**
   * - `idle`: no session is stored (never started, or deleted by `clear()`).
   * - `running`: recording.
   * - `stopped`: stopped on purpose (see `stopReason`); the positions are still stored.
   * - `interrupted`: the process ended while recording (force stop, system kill, crash, reboot).
   *   Detected when the plugin is loaded again, never reported as `running` unless the service is
   *   alive in the current process. `stopReason` and `stoppedAt` are null; the positions recorded
   *   so far are still stored. The system never restarts the service by itself. No event is emitted
   *   for it: read {@link getStatus} when the app starts.
   */
  state: TrackingState;
  sessionId: string | null;
  /** Milliseconds since the Unix epoch. */
  startedAt: number | null;
  stoppedAt: number | null;
  stopReason: StopReason | null;
  /** See {@link GpsState}. Always `inactive` unless `state` is `running`. */
  gps: GpsState;
  storedCount: number;
  /** Positions not stored because of {@link StartOptions.maxAccuracyMeters}. */
  discardedCount: number;
  /** Time of the last stored fix, in milliseconds since the Unix epoch. */
  lastLocationTime: number | null;
  /** True when the buffer limit was reached and recording stopped (same as `stopReason === 'overflow'`). */
  overflow: boolean;
}

export interface GetLocationsOptions {
  sessionId: string;
  /** Return only positions whose `seq` is greater than this value. @default 0 */
  after?: number;
  /** Maximum batch size. Out-of-range values are clamped to 1..1000. @default 500 */
  limit?: number;
}

export interface LocationBatch {
  locations: Location[];
  /** Pass this value as `after` to get the next batch. Equals `after` when the batch is empty. */
  nextCursor: number;
  hasMore: boolean;
}

/**
 * Records GPS positions in a foreground service, into a local buffer that survives a suspended WebView.
 *
 * Positions are delivered at least once, in order. De-duplicate on `seq`.
 * The plugin performs no network access.
 */
export interface TerayaBackgroundGeolocationPlugin {
  /** Check the location and notification permissions. */
  checkPermissions(): Promise<PermissionStatus>;

  /** Ask for the location and notification permissions. Background location is never requested. */
  requestPermissions(options?: { permissions?: ('location' | 'notifications')[] }): Promise<PermissionStatus>;

  /**
   * Start a recording session.
   *
   * Only one session is stored at a time, and **starting never deletes stored positions**:
   * while a previous session is still stored (stopped, interrupted or full), the call rejects
   * with the code `SESSION_EXISTS`. The host app must read it with {@link getLocations}, then
   * delete it with {@link clear}.
   *
   * Rejects (see {@link ErrorCode}) when the app is not visible (Android forbids starting a
   * location service from the background), when the location permission is missing, when a
   * session is already running or stored, or when an option is out of range.
   */
  start(options: StartOptions): Promise<{ sessionId: string }>;

  /**
   * Stop recording. The stored positions are kept until {@link clear} is called. Calling it when nothing is running resolves with the current status.
   */
  stop(): Promise<Status>;

  /** Current state of the recording. */
  getStatus(): Promise<Status>;

  /**
   * Read stored positions in order, by batches. An unknown `sessionId` rejects. When no
   * position follows `after`, the batch is empty, `nextCursor` equals `after` and `hasMore`
   * is false.
   */
  getLocations(options: GetLocationsOptions): Promise<LocationBatch>;

  /**
   * Delete the stored positions. Nothing else ever deletes them (except uninstalling the app). `sessionId` is a guard: when given, it must match the stored
   * session, otherwise the call rejects. Rejects while a session is running.
   */
  clear(options?: { sessionId?: string }): Promise<void>;

  /** A position was recorded. Emitted only while the app is in the foreground. */
  addListener(eventName: 'location', listener: (location: Location) => void): Promise<PluginListenerHandle>;

  /**
   * The status changed (started, stopped, GPS lost or recovered, overflow). Like `location`,
   * emitted only while the app is in the foreground: read {@link getStatus} when coming back.
   */
  addListener(eventName: 'status', listener: (status: Status) => void): Promise<PluginListenerHandle>;

  removeAllListeners(): Promise<void>;
}
