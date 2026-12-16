/**
 * State of a runtime permission.
 */
export type PermissionState = 'granted' | 'denied' | 'prompt' | 'prompt-with-rationale';

export interface PermissionStatus {
  /** Location while the app is in use. Background location is never requested. */
  location: PermissionState;
}

export interface TerayaForegroundGeolocationPlugin {
  /** Current state of the location permission. */
  checkPermissions(): Promise<PermissionStatus>;
  /** Asks the user for the location permission. */
  requestPermissions(): Promise<PermissionStatus>;
}
