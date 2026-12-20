# GX Browser beta privacy notice — draft
Normal browsing uses a persistent Qt WebEngine profile. The app keeps its history, bookmarks and scratchpad notes in a local SQLite database. Clearing history in Browser removes entries from that database. Cookies, cached pages, downloads, notes and bookmarks have separate lifetimes.

Private tabs share an in-memory browser profile during the process lifetime. Explicit saves, bookmarks, screenshots and downloaded files can remain on disk. Websites and network providers can still see connections. An HTTP proxy, if configured, receives traffic routed through it.

Address-bar and Speed Dial searches are sent to the selected search service. Google is the initial default. Speed Dial badges are bundled locally. WhatsApp and Nexora AI connect to their respective services when opened. The application code includes no publisher analytics or automatic crash uploader. Website requests and third-party services are subject to their own policies.
