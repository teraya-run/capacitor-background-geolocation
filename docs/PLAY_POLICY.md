# Google Play requirements

> This page is guidance, not legal advice. Google's policies change: check the current Play
> Console help before publishing. Declaring and justifying permissions is **your**
> responsibility as the publisher of the app that uses this plugin.

What an app using a location foreground service typically has to do:

- Declare the **foreground service permission** for type `location` in the Play Console
  ("App content" > foreground service declaration), with a description of the user-facing
  feature and a link to a short video that shows the user starting the feature, the persistent
  notification, and stopping it.
- Keep the feature **user-initiated and visible**: the plugin refuses to start from the
  background, shows a persistent notification and offers a stop action.
- Update your **privacy policy** and the Play **Data safety** form to describe the location
  processing (what is recorded, where it is stored, whether you send it to a server, how long
  you keep it).
- Because the plugin does not request `ACCESS_BACKGROUND_LOCATION`, the separate "background
  location" declaration should not apply. Verify this against the current policy for your case, and test on a real device that the service keeps its "while in use" access with the screen off.
- Show a clear in-app explanation before the first start (prominent disclosure), and request
  permissions at the moment they are needed.
