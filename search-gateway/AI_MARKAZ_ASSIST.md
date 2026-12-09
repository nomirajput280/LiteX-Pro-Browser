# Optional AI Markaz query suggestions

Nexus Index, Wikipedia references, and configured web search are independent. AI is off unless an owner-approved HTTPS /assist URL on aimarkaz.xyz is configured. In a regular tab the user must tap a related-terms button and confirm before the current query is sent to AI Markaz. The AI feature sends no history, bookmark data, or account details, is unavailable in private tabs, and never opens links or edits results.

The Worker adapter is off by default. Before any deployment, agree the private AI Markaz Service Binding endpoint contract, connect the binding AIMARKAZ_PRIVATE and a Cloudflare ASSIST_RATE binding, verify that the model is free-only/no paid fallback, set a dedicated per-month usage reserve and use the bundled search_quota table. It has a hard cap of 200 additional requests per month once enabled. Do not put credentials in the Android build, source, chat or logs. Verify owner endpoint, notice, quota, availability and handling of private queries before a public rollout. No deployment or live AI request is included in this branch.

The proposed private service accepts POST JSON {query, limit:3} and responds with {suggestions:[...]}. The UI renders only suggested search phrases; there is no auto-retry through another provider and no AI answer is treated as a verified search result.
