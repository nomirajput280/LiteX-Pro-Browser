export function AboutLitex() {
  return (
    <section aria-label="About LiteX Pro" className="about-section">
      <img className="about-logo" src="/icon-192.png" alt="LiteX Pro Browser" />
      <h2>LiteX Pro Browser</h2>
      <p className="about-tagline">Fast · Private · Modern</p>

      <div className="about-info">
        <p>LiteX Pro Browser is an installable web browser experience that runs directly in your browser. It provides multi-engine search, tabbed browsing, bookmarks, history, downloads tracking, and an integrated AI assistant — all in a premium, privacy-focused interface.</p>

        <h3>Key Features</h3>
        <ul>
          <li>Multi-engine search: Google, Bing, DuckDuckGo, and Brave</li>
          <li>Tabbed browsing with persistent state across refreshes</li>
          <li>Bookmarks and history with search and grouping</li>
          <li>Downloads tracking</li>
          <li>Built-in AI Assistant with conversation history</li>
          <li>Dark and light themes</li>
          <li>Installable as a Progressive Web App (PWA)</li>
        </ul>

        <h3>Privacy Approach</h3>
        <p>All browsing data — history, bookmarks, downloads, AI conversations, and settings — is stored locally on your device using browser storage. No data is ever sent to an external server. Do Not Track signals can be enabled in Privacy settings.</p>

        <h3>Web & PWA Nature</h3>
        <p>LiteX Pro runs as a web application inside your browser. Some websites cannot be embedded due to browser security restrictions (X-Frame-Options, CSP, CORS). For those sites, LiteX Pro provides an "Open in Full Browser" option to open them in your device's native browser.</p>

        <h3>AI Capabilities</h3>
        <p>The AI Assistant provides a complete chat interface with conversation history. A clean provider abstraction is built in so a real AI API can be connected. Currently, the assistant uses a local placeholder provider until an API key is configured server-side.</p>

        <h3>Native App Direction</h3>
        <p>A native Android application is in development. It will bring full browser-engine capabilities including system-level ad blocking, VPN integration, and native download management. No APK is available yet.</p>
      </div>

      <div className="about-brand">
        <p><strong>A product of RRR Tech Limited</strong></p>
        <p>Developed by RRR Tech</p>
        <p>Powered by RRR Tech</p>
        <small>© 2026 RRR Tech Limited</small>
      </div>
    </section>
  );
}
