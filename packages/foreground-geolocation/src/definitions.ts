import type { PluginListenerHandle } from '@capacitor/core';

/**
 * State of a runtime permission.
 */
export type PermissionState = 'granted' | 'denied' | 'prompt' | 'prompt-with-rationale';

export interface PermissionStatus {
  /**
   * Precise location while the app is in use. `granted` means precise. With an approximate-only
   * grant it is never `granted`, and may be `denied`, `prompt` or `prompt-with-rationale`: read
   * `accuracy` to tell that case apart. Background location is never requested.
   */
  location: PermissionState;
  /** What the user actually granted. */
  accuracy: 'precise' | 'approximate' | 'none';
}

/** A source of positions. Only `google_fused` exists today; more may be added. */
export type ProviderId = 'google_fused' | (string & Record<never, never>);

export interface ProviderInfo {
  id: ProviderId;
  available: boolean;
  /**
   * Why it is not available. For `google_fused`: `services-missing`, `services-update-required`,
   * `services-disabled`, `services-invalid`, `services-updating` or `services-unavailable`.
   */
  reason?: string;
}

export interface StartOptions {
  /** @default 'google_fused' */
  provider?: ProviderId;
  /** @default 'high' */
  accuracy?: 'high' | 'balanced';
  /** Desired time between positions, in milliseconds, at least 100. @default 1000 */
  intervalMs?: number;
  /**
   * Fastest rate accepted, in milliseconds; not greater than `intervalMs`.
   * @default 500, or `intervalMs` if it is shorter
   */
  minIntervalMs?: number;
  /** Minimum movement between two positions, in metres. @default 0 */
  minDistanceMeters?: number;
  /** Maximum age of an already known first position, in milliseconds. Provider default when omitted. */
  maxInitialAgeMs?: number;
  /** Hold back the first positions until an accurate one is available. @default false */
  waitForAccurateLocation?: boolean;
}

/**
 * One position. A value the system did not provide is `null`: it is never replaced by zero.
 */
export interface Location {
  sessionId: string;
  /** The provider that actually produced the position. */
  provider: ProviderId;
  /** Time of the fix, in milliseconds since the Unix epoch (UTC). */
  time: number;
  /** Monotonic time of the fix, in milliseconds since boot: use it for intervals. */
  elapsedRealtimeMs: number;
  /** Age of the fix when it was sent to JavaScript, in milliseconds. */
  ageMs: number;
  latitude: number;
  longitude: number;
  /** Horizontal accuracy radius, in metres. */
  accuracy: number | null;
  /** Metres above the WGS84 ellipsoid. */
  altitude: number | null;
  /** Metres. Android 8+. */
  verticalAccuracy: number | null;
  /** Metres per second. */
  speed: number | null;
  /** Metres per second. Android 8+, when the provider supplies it. */
  speedAccuracy: number | null;
  /** Direction of travel, degrees clockwise from north. Never the compass. */
  bearing: number | null;
  /** Degrees. Android 8+, when the provider supplies it. */
  bearingAccuracy: number | null;
  /** Whether the position is simulated. It is reported, never filtered out. */
  isMock: boolean | null;
  /** Provider name Android attached to the position. Informative only. */
  androidProvider: string | null;
}

export interface Status {
  /**
   * - `searching`: started, waiting for a position.
   * - `active`: positions are arriving.
   * - `paused`: the app is in the background; it resumes by itself when visible again.
   * - `stopped`: no session.
   */
  state: 'searching' | 'active' | 'paused' | 'stopped';
  /**
   * `app-background`, `no-position`, `location-off`, `requested`, `permission-revoked`,
   * `provider-error`, or `null`.
   */
  reason: string | null;
  sessionId: string | null;
  /** The provider asked for in `start()`. */
  provider: ProviderId | null;
}

/**
 * Positions while the app is in use. Nothing is delivered once the app is hidden. Reloading the web
 * page ends the session.
 *
 * `start()` rejects with one of these codes: `INVALID_OPTION`, `ALREADY_RUNNING`,
 * `UNSUPPORTED_PROVIDER`, `PRECISE_PERMISSION_REQUIRED`, `PROVIDER_UNAVAILABLE` (with
 * `data.reason`) or `LOCATION_SETTINGS_OFF`.
 */
export interface TerayaForegroundGeolocationPlugin {
  /** Current state of the location permission. */
  checkPermissions(): Promise<PermissionStatus>;
  /** Asks the user for precise location. */
  requestPermissions(): Promise<PermissionStatus>;
  /** The providers known to this version and whether each can be used on this device. */
  getProviders(): Promise<{ providers: ProviderInfo[] }>;
  /** Starts a session. One session at a time. */
  start(options?: StartOptions): Promise<{ sessionId: string }>;
  /** Ends the session. Does nothing without one. */
  stop(): Promise<void>;
  getStatus(): Promise<Status>;
  /**
   * Shows the system dialog that turns location on, when needed. `enabled` is `false` when the
   * user declined or when no dialog can fix the settings. Only `google_fused` has such a dialog.
   * Rejects with `INVALID_OPTION`, `UNSUPPORTED_PROVIDER`, `PROVIDER_UNAVAILABLE` (with
   * `data.reason`) or `REQUEST_PENDING` while a dialog is already open.
   */
  requestLocationSettings(options?: StartOptions): Promise<{ enabled: boolean }>;
  addListener(eventName: 'location', listener: (location: Location) => void): Promise<PluginListenerHandle>;
  addListener(eventName: 'status', listener: (status: Status) => void): Promise<PluginListenerHandle>;
  removeAllListeners(): Promise<void>;
}
