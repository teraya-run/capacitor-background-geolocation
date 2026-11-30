import { WebPlugin } from '@capacitor/core';

import type { LocationBatch, PermissionStatus, Status, TerayaBackgroundGeolocationPlugin } from './definitions';

/**
 * There is no web implementation: a browser cannot record positions in the background.
 * Every method of the plugin rejects with an "unavailable" error, so a host app can fall back
 * to `navigator.geolocation`. (Listener registration is inherited from `WebPlugin` and does
 * not reject; no event is ever emitted.)
 */
export class TerayaBackgroundGeolocationWeb extends WebPlugin implements TerayaBackgroundGeolocationPlugin {
  private unsupported(): never {
    throw this.unavailable('Background geolocation is only available on Android.');
  }

  async checkPermissions(): Promise<PermissionStatus> {
    return this.unsupported();
  }

  async requestPermissions(): Promise<PermissionStatus> {
    return this.unsupported();
  }

  async start(): Promise<{ sessionId: string }> {
    return this.unsupported();
  }

  async stop(): Promise<Status> {
    return this.unsupported();
  }

  async getStatus(): Promise<Status> {
    return this.unsupported();
  }

  async getLocations(): Promise<LocationBatch> {
    return this.unsupported();
  }

  async clear(): Promise<void> {
    return this.unsupported();
  }
}
