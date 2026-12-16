import { WebPlugin } from '@capacitor/core';

import type { PermissionStatus, TerayaForegroundGeolocationPlugin } from './definitions';

/** Android only: in a browser, use the standard `navigator.geolocation` API. */
export class TerayaForegroundGeolocationWeb extends WebPlugin implements TerayaForegroundGeolocationPlugin {
  async checkPermissions(): Promise<PermissionStatus> {
    throw this.unimplemented('Android only');
  }

  async requestPermissions(): Promise<PermissionStatus> {
    throw this.unimplemented('Android only');
  }
}
