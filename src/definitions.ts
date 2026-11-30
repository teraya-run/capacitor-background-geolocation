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

export interface StartOptions {
  /**
   * Content of the persistent notification shown while recording.
   * The strings are provided by the host app (the plugin ships none), so they can be localised.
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
   * Maximum number of positions kept in the buffer. When reached, recording stops and
   * `overflow` is reported. Nothing is overwritten. @default 50000
   */
  maxStoredLocations?: number;
}

export interface Location {
  /** Strictly increasing sequence number. Use it as the cursor of {@link TerayaBackgroundGeolocationPlugin.getLocations}. */
  seq: number;
  sessionId: string;
  /**
   * Continuous run of positions. A new segment starts after a GPS interruption.
   * Never draw a line, or compute a distance, across two segments.
   */
  segment: number;
  /** Time of the GPS fix, in milliseconds since the Unix epoch (UTC), as reported by the GPS. */
  time: number;
  latitude: number;
  longitude: number;
  /** Horizontal accuracy, in meters. */
  accuracy: number;
  altitude: number | null;
  /** Speed in meters per second. */
  speed: number | null;
  /** Bearing in degrees, 0 to 360. */
  bearing: number | null;
}

export type TrackingState = 'idle' | 'running' | 'stopped' | 'interrupted';

export type StopReason = 'stop_call' | 'notification' | 'permission_revoked' | 'overflow';

export type GpsState = 'ok' | 'searching' | 'disabled';

export interface Status {
  /**
   * - `idle`: no session since the app data was last cleared.
   * - `running`: recording.
   * - `stopped`: stopped on purpose (see `stopReason`); the positions are still stored.
   * - `interrupted`: the system ended the process without a stop (`stopReason` is then null);
   *   the positions recorded so far are still stored.
   */
  state: TrackingState;
  sessionId: string | null;
  /** Milliseconds since the Unix epoch. */
  startedAt: number | null;
  stoppedAt: number | null;
  stopReason: StopReason | null;
  gps: GpsState;
  storedCount: number;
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
   * Only one session is stored at a time: **starting deletes the positions of the previous
   * session**, including an `interrupted` one that was never read. Read them with
   * {@link getLocations} first if you need them.
   *
   * Rejects when the app is not visible (Android forbids starting a location service from the background),
   * when the location permission is missing, or when a session is already running.
   */
  start(options: StartOptions): Promise<{ sessionId: string }>;

  /**
   * Stop recording. The stored positions are kept until {@link clear} is called or a new
   * session starts. Calling it when nothing is running resolves with the current status.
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
   * Delete the stored positions. `sessionId` is a guard: when given, it must match the stored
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
