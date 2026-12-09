# Nexus web search pilot

Nexus renders general web and news links inside its Android results screen. Media links are search results, not a streaming or download service. In the pilot, the Media view uses the general web index and does not guarantee playable files or label every result by media type. Wikipedia remains a separate reference source, not the general web index. No Google redirect is required.

This branch is not deployed. The Android app ships without a backend URL or Tavily secret. A SearXNG server approved by the operator is an alternative that uses the compatible JSON format. Do not point the app at an arbitrary public community instance.

## A free-first worker pilot
1. Verify that the search provider terms and user notice cover the intended result display and regional launch. Use a dedicated free, no-card Tavily account with pay-as-you-go disabled. Never put its API key in the app, repository or chat. [Tavily pricing](https://docs.tavily.com/documentation/api-credits) and [Search API](https://docs.tavily.com/documentation/api-reference/endpoint/search).
2. Provision a dedicated Cloudflare Workers pilot via the authorized account, with D1 bound as QUOTA and a rate limit binding named SEARCH_RATE (e.g. 6 requests per 60 seconds per connecting IP). Apply schema.sql once to the pilot D1 database. The only stored value is the global monthly usage count. If the binding is missing, search is unavailable.
3. Store TAVILY_API_KEY as an encrypted Worker secret in Cloudflare. Review and disable request-body logging; never log search phrases, API keys or IPs. The worker takes a POST form, never puts the query string into its own URL, sends the query to Tavily, and returns only bounded HTTPS result links and short snippets. Cloudflare handles the connection for rate limiting.
4. Enable PUBLIC_SEARCH_ENABLED=true only after authorization and a closed test. The Worker reserves a credit before calling Tavily, and stops at 800 requests per UTC calendar month. Use a dedicated no-card account for the pilot; the hard cap is not a guarantee of provider availability or a replacement for quota monitoring.
5. Add the authorized HTTPS /search endpoint in Android Settings > Web search provider. Verify the exact media regression phrase, English/Roman Urdu and Urdu examples, plus quota/timeout handling and results opening. Do not promote to public until the privacy notice, permissions, and rate/abuse controls are reviewed.
 
Run `node --test search-gateway/worker.test.mjs` for mock-provider checks. Passing it does not establish live provider coverage.
