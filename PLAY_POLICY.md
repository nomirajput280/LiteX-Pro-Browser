# LiteX Pro — Play Console / Privacy Release Notes

## VPN service justification
LiteX Pro is a browser with an optional, user-initiated VPN feature. The VPN is started only after the user explicitly chooses a VPN profile and grants Android VPN consent. The foreground service keeps the encrypted WireGuard tunnel alive while the user is connected. The tunnel carries routed device traffic and therefore cannot be deferred without interrupting the connection.

## Free VPN disclosure
The Free VPN option uses Cloudflare WARP registration/configuration. The app should present provider attribution and link to the provider's current terms/privacy notice in the final public UI. Provider APIs can change; production QA must verify registration before each release.

## Premium VPN disclosure
Premium VPN is a bring-your-provider-profile feature. LiteX Pro does not claim to sell a VPN subscription unless a real LiteX billing/provider backend is added. Users provide a WireGuard configuration from their own paid VPN provider.

## Data safety review
Before Play publication, document exactly what is sent to:
- the selected AI provider when the user enables an API provider;
- Cloudflare when the user creates a Free VPN profile;
- any external website the user visits through the browser.

Do not claim that LiteX Pro itself collects no data until the production privacy policy, analytics configuration and server infrastructure have been reviewed.
