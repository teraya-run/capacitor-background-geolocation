import { registerPlugin } from '@capacitor/core';

import type { TerayaBackgroundGeolocationPlugin } from './definitions';

const TerayaBackgroundGeolocation = registerPlugin<TerayaBackgroundGeolocationPlugin>('TerayaBackgroundGeolocation', {
  web: () => import('./web').then((m) => new m.TerayaBackgroundGeolocationWeb()),
});

export * from './definitions';
export { TerayaBackgroundGeolocation };
