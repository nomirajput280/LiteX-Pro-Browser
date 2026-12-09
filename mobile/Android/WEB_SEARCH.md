# Nexus Search: optional web provider

Nexus still starts with built-in site shortcuts and Wikipedia references. It has no crawler of its own. An optional SearXNG integration adds general web results to the same native page. This branch does not deploy a provider or enable the feature for users by default.

1. Use an operator-approved HTTPS SearXNG instance. Prefer one you control. Enable `json` in its `search.formats` configuration and select only upstream search providers whose terms permit your usage. Disable Google's engine there if no queries may be sent to Google; Nexus does not control the server's upstream choices. Do not use arbitrary public instances as an app backend.
2. In Nexus, open **Settings → Web search provider**, enter the instance's full HTTPS endpoint ending in `/search`, and tap **Save provider**. No credentials, query string or fragment is allowed.
3. Run a Nexus search and explicitly tap **Search web via [domain]**. Only then does Nexus POST the query to that provider. No browser history, cookies, or API keys are sent by design. The instance can see the submitted query and IP address; its own logging and terms apply. No opt-in Web button is shown in private tabs. Wikipedia behavior is unchanged.
4. **Settings → Web search provider → Disable** clears the configuration. An unavailable provider leaves the local and reference search usable.

The request follows the [SearXNG Search API](https://docs.searxng.org/dev/search_api.html), general category, requested moderate safe search (actual filtering depends on provider and upstream), bounded HTTPS response, no redirects. Up to ten distinct HTTPS results are rendered as plain text with destination hosts. No image/news search, production SLA, or broad coverage is promised by this integration. Hosting, operation, and potential costs are separate.

To run the endpoint validation and parser fixture checks with a connected Android emulator, run `bash gradlew connectedDebugAndroidTest` from `mobile/Android`. No tests make any provider request.
