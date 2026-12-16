import { WebPlugin } from '@capacitor/core';

import type { PermissionStatus, ProviderInfo, Status, TerayaForegroundGeolocationPlugin } from './definitions';

/** Android only: in a browser, use the standard `navigator.geolocation` API. */
export class TerayaForegroundGeolocationWeb extends WebPlugin implements TerayaForegroundGeolocationPlugin {
  async checkPermissions(): Promise<PermissionStatus> {
    throw this.unimplemented('Android only');
  }

  async requestPermissions(): Promise<PermissionStatus> {
    throw this.unimplemented('Android only');
  }

  async getProviders(): Promise<{ providers: ProviderInfo[] }> {
    throw this.unimplemented('Android only');
  }

  async start(): Promise<{ sessionId: string }> {
    throw this.unimplemented('Android only');
  }

  async stop(): Promise<void> {
    throw this.unimplemented('Android only');
  }

  async getStatus(): Promise<Status> {
    throw this.unimplemented('Android only');
  }

  async requestLocationSettings(): Promise<{ enabled: boolean }> {
    throw this.unimplemented('Android only');
  }
}
