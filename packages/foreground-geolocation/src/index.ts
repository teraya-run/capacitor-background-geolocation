import { registerPlugin } from '@capacitor/core';

import type { TerayaForegroundGeolocationPlugin } from './definitions';

const TerayaForegroundGeolocation = registerPlugin<TerayaForegroundGeolocationPlugin>('TerayaForegroundGeolocation', {
  web: () => import('./web').then((m) => new m.TerayaForegroundGeolocationWeb()),
});

export * from './definitions';
export { TerayaForegroundGeolocation };
