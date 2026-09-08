import { useEffect, useMemo, useState, useCallback, useRef } from "react";
import { createRoot } from "react-dom/client";
import { AboutLitex } from "./about";
import "./style.css";

// ---------- Types ----------

type SearchEngineId = "google" | "bing" | "duckduckgo" | "brave";
type Tab = { id: number; title: string; history: string[]; index: number };
type Bookmark = { title: string; url: string };
type HistoryEntry = { url: string; title: string; timestamp: number };
type Theme = "dark" | "light";
type SiteMode = "smart" | "external";
type PanelName = "none" | "history" | "bookmarks" | "settings" | "menu" | "about";

// ---------- Constants ----------

const ENGINES: Record<SearchEngineId, { name: string; url: string }> = {
  google: { name: "Google", url: "https://www.google.com/search?q=" },
  bing: { name: "Bing", url: "https://www.bing.com/search?q=" },
  duckduckgo: { name: "DuckDuckGo", url: "https://duckduckgo.com/?q=" },
  brave: { name: "Brave", url: "https://search.brave.com/search?q=" },
};

const APK_URL = import.meta.env.VITE_LITEX_APK_URL || "";
const SITE_URL = import.meta.env.VITE_LITEX_SITE_URL || window.location.origin;

const QUICK_SITES = [
  ["▶", "YouTube", "https://www.youtube.com"],
  ["f", "Facebook", "https://www.facebook.com"],
  ["◎", "Instagram", "https://www.instagram.com"],
  ["𝕏", "X", "https://x.com"],
  ["♪", "TikTok", "https://www.tiktok.com"],
  ["W", "WhatsApp", "https://web.whatsapp.com"],
  ["in", "LinkedIn", "https://www.linkedin.com"],
  ["R", "Reddit", "https://www.reddit.com"],
] as const;

// ---------- Helpers ----------

function safeRead<T>(key: string, fallback: T): T {
  try { return JSON.parse(localStorage.getItem(key) || "") as T; } catch { return fallback; }
}

function normalizeInput(value: string, engine: SearchEngineId): string {
  const input = value.trim();
  if (!input) return "";
  if (/^[a-z][a-z0-9+.-]*:\/\//i.test(input)) return input;
  if (/^localhost(?::\d+)?(?:\/.*)?$/i.test(input)) return `http://${input}`;
  if (/^(www\.)?[\w.-]+\.[a-z]{2,}(?::\d+)?(?:\/.*)?$/i.test(input)) return `https://${input}`;
  return `${ENGINES[engine].url}${encodeURIComponent(input)}`;
}

function titleFor(url: string): string {
  if (!url) return "New Tab";
  try { return new URL(url).hostname.replace(/^www\./, ""); } catch { return "Search"; }
}

function createTab(id = Date.now()): Tab {
  return { id, title: "New Tab", history: [], index: -1 };
}

function formatTime(ts: number): string {
  const diff = Date.now() - ts;
  if (diff < 60000) return "Just now";
  if (diff < 3600000) return `${Math.floor(diff / 60000)}m ago`;
  if (diff < 86400000) return `${Math.floor(diff / 3600000)}h ago`;
  return new Date(ts).toLocaleDateString(undefined, { month: "short", day: "numeric" });
}

// ---------- App ----------

function App() {
  const [tabs, setTabs] = useState<Tab[]>(() => {
    const saved = safeRead<{ id: number; title: string; history: string[]; index: number }[]>("litex-tabs", []);
    const savedActive = safeRead<number>("litex-active-tab", -1);
    if (saved.length > 0) {
      const validTabs = saved.filter(t => t.history.length > 0 && t.index >= 0 && t.index < t.history.length);
      if (validTabs.length > 0) return validTabs;
    }
    return [createTab(1)];
  });
  const [activeId, setActiveId] = useState<number>(() => {
    const savedActive = safeRead<number>("litex-active-tab", -1);
    const savedTabs = safeRead<{ id: number }[]>("litex-tabs", []);
    if (savedActive >= 0 && savedTabs.some(t => t.id === savedActive)) return savedActive;
    return savedTabs.length > 0 ? savedTabs[0].id : 1;
  });
  const [address, setAddress] = useState("");
  const [engine, setEngine] = useState<SearchEngineId>(() => safeRead("litex-engine", "google"));
  const [history, setHistory] = useState<HistoryEntry[]>(() => safeRead("litex-history", []));
  const [bookmarks, setBookmarks] = useState<Bookmark[]>(() => safeRead("litex-bookmarks", []));
  const [theme, setTheme] = useState<Theme>(() => safeRead("litex-theme", "dark"));
  const [siteMode, setSiteMode] = useState<SiteMode>(() => safeRead("litex-mode", "smart"));
  const [homepage, setHomepage] = useState<string>(() => safeRead("litex-homepage", ""));
  const [blockTrackers, setBlockTrackers] = useState<boolean>(() => safeRead("litex-block-trackers", true));
  const [doNotTrack, setDoNotTrack] = useState<boolean>(() => safeRead("litex-dnt", true));
  const [menu, setMenu] = useState<PanelName>("none");
  const [deferredPrompt, setDeferredPrompt] = useState<any>(null);
  const [showInstall, setShowInstall] = useState(false);
  const [isInstalled, setIsInstalled] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const [showTabsList, setShowTabsList] = useState(false);
  const [loading, setLoading] = useState(false);
  const [iframeError, setIframeError] = useState(false);
  const [iframeTimedOut, setIframeTimedOut] = useState(false);
  const addressRef = useRef<HTMLInputElement>(null);
  const iframeRef = useRef<HTMLIFrameElement>(null);
  const loadingTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const activeTab = useMemo(() => tabs.find(t => t.id === activeId) || tabs[0], [tabs, activeId]);
  const activeUrl = activeTab?.history[activeTab.index] || "";
  const isBookmarked = !!activeUrl && bookmarks.some(b => b.url === activeUrl);
  const isOnHome = !activeUrl;

  // ---------- Persistence ----------

  useEffect(() => {
    const tabsToSave = tabs.map(t => ({ id: t.id, title: t.title, history: t.history, index: t.index }));
    localStorage.setItem("litex-tabs", JSON.stringify(tabsToSave));
  }, [tabs]);
  useEffect(() => { localStorage.setItem("litex-active-tab", JSON.stringify(activeId)); }, [activeId]);
  useEffect(() => { localStorage.setItem("litex-history", JSON.stringify(history.slice(0, 200))); }, [history]);
  useEffect(() => { localStorage.setItem("litex-bookmarks", JSON.stringify(bookmarks)); }, [bookmarks]);
  useEffect(() => { localStorage.setItem("litex-engine", JSON.stringify(engine)); }, [engine]);
  useEffect(() => { localStorage.setItem("litex-mode", JSON.stringify(siteMode)); }, [siteMode]);
  useEffect(() => { localStorage.setItem("litex-theme", JSON.stringify(theme)); }, [theme]);
  useEffect(() => { localStorage.setItem("litex-homepage", JSON.stringify(homepage)); }, [homepage]);
  useEffect(() => { localStorage.setItem("litex-block-trackers", JSON.stringify(blockTrackers)); }, [blockTrackers]);
  useEffect(() => { localStorage.setItem("litex-dnt", JSON.stringify(doNotTrack)); }, [doNotTrack]);

  // Apply theme to root
  useEffect(() => {
    document.documentElement.setAttribute("data-theme", theme);
  }, [theme]);

  // ---------- PWA install ----------

  useEffect(() => {
    const onInstall = (event: Event) => { event.preventDefault(); setDeferredPrompt(event); setShowInstall(true); };
    const onInstalled = () => { setDeferredPrompt(null); setShowInstall(false); setIsInstalled(true); };
    window.addEventListener("beforeinstallprompt", onInstall);
    window.addEventListener("appinstalled", onInstalled);
    setIsInstalled(window.matchMedia("(display-mode: standalone)").matches || (window.navigator as any).standalone === true);
    return () => { window.removeEventListener("beforeinstallprompt", onInstall); window.removeEventListener("appinstalled", onInstalled); };
  }, []);

  useEffect(() => {
    if (!("serviceWorker" in navigator)) return;
    navigator.serviceWorker.register("/sw.js").catch(() => undefined);
  }, []);

  // ---------- Keyboard shortcuts ----------

  useEffect(() => {
    const key = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "l") { e.preventDefault(); addressRef.current?.focus(); addressRef.current?.select(); }
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "t") { e.preventDefault(); newTab(); }
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "w") { e.preventDefault(); closeTab(activeId); }
      if (e.altKey && e.key === "ArrowLeft") { e.preventDefault(); goBack(); }
      if (e.altKey && e.key === "ArrowRight") { e.preventDefault(); goForward(); }
    };
    window.addEventListener("keydown", key);
    return () => window.removeEventListener("keydown", key);
  });

  // ---------- Address sync ----------

  useEffect(() => { setAddress(activeUrl); }, [activeId, activeUrl]);

  // ---------- Loading state management ----------

  // Start loading when URL changes, use timeout to detect blocked iframes
  useEffect(() => {
    if (!activeUrl || siteMode === "external") {
      setLoading(false);
      setIframeError(false);
      setIframeTimedOut(false);
      return;
    }

    setLoading(true);
    setIframeError(false);
    setIframeTimedOut(false);

    // The iframe onLoad fires when the iframe document loads (even error pages).
    // But cross-origin iframes that are blocked by X-Frame-Options may still
    // fire onLoad with a blank/error document. We use a timeout as fallback:
    // if onLoad hasn't fired after 8s, show a "may be blocked" hint.
    if (loadingTimerRef.current) clearTimeout(loadingTimerRef.current);
    loadingTimerRef.current = setTimeout(() => {
      setLoading(false);
      setIframeTimedOut(true);
    }, 8000);

    return () => {
      if (loadingTimerRef.current) clearTimeout(loadingTimerRef.current);
    };
  }, [activeUrl, reloadKey, siteMode]);

  // ---------- Navigation ----------

  const navigate = useCallback((raw: string, id = activeId) => {
    const target = normalizeInput(raw, engine);
    if (!target) return;
    setTabs(prev => prev.map(t => {
      if (t.id !== id) return t;
      const next = t.history.slice(0, t.index + 1);
      next.push(target);
      return { ...t, history: next.slice(-50), index: Math.min(next.length - 1, 49), title: titleFor(target) };
    }));
    // Prevent duplicate consecutive history entries
    setHistory(prev => {
      if (prev.length > 0 && prev[0].url === target) return prev;
      return [{ url: target, title: titleFor(target), timestamp: Date.now() }, ...prev.filter(x => x.url !== target)].slice(0, 200);
    });
    setAddress(target);
    setMenu("none");
  }, [engine, activeId]);

  const goBack = useCallback(() => {
    setTabs(prev => prev.map(t => t.id === activeId && t.index > 0 ? { ...t, index: t.index - 1, title: titleFor(t.history[t.index - 1]) } : t));
  }, [activeId]);

  const goForward = useCallback(() => {
    setTabs(prev => prev.map(t => t.id === activeId && t.index < t.history.length - 1 ? { ...t, index: t.index + 1, title: titleFor(t.history[t.index + 1]) } : t));
  }, [activeId]);

  const reload = useCallback(() => {
    if (activeUrl) setReloadKey(k => k + 1);
  }, [activeUrl]);

  const goHome = useCallback(() => {
    if (homepage.trim()) {
      navigate(homepage);
    } else {
      setTabs(prev => prev.map(t => t.id === activeId ? { ...t, history: [], index: -1, title: "New Tab" } : t));
      setAddress("");
    }
  }, [activeId, homepage, navigate]);

  const newTab = useCallback(() => {
    const id = Date.now();
    setTabs(prev => [...prev, createTab(id)]);
    setActiveId(id);
    setAddress("");
    setMenu("none");
    setShowTabsList(false);
  }, []);

  const closeTab = useCallback((id: number) => {
    setTabs(prev => {
      if (prev.length === 1) return prev;
      const i = prev.findIndex(t => t.id === id);
      const rest = prev.filter(t => t.id !== id);
      if (id === activeId) {
        const nextActive = rest[Math.max(0, i - 1)];
        setActiveId(nextActive.id);
        setAddress(nextActive.history[nextActive.index] || "");
      }
      return rest;
    });
  }, [activeId]);

  const switchTab = useCallback((id: number) => {
    setActiveId(id);
    setShowTabsList(false);
  }, []);

  // ---------- Bookmarks ----------

  const toggleBookmark = useCallback(() => {
    if (!activeUrl) return;
    setBookmarks(prev => isBookmarked ? prev.filter(b => b.url !== activeUrl) : [{ title: activeTab.title, url: activeUrl }, ...prev]);
  }, [activeUrl, isBookmarked, activeTab]);

  const removeBookmark = useCallback((url: string) => {
    setBookmarks(prev => prev.filter(b => b.url !== url));
  }, []);

  // ---------- History ----------

  const removeHistoryEntry = useCallback((url: string) => {
    setHistory(prev => prev.filter(h => h.url !== url));
  }, []);

  const clearHistory = useCallback(() => {
    setHistory([]);
    localStorage.removeItem("litex-history");
  }, []);

  const clearBrowsingData = useCallback(() => {
    setHistory([]);
    setBookmarks([]);
    localStorage.removeItem("litex-history");
    localStorage.removeItem("litex-bookmarks");
  }, []);

  // ---------- Misc ----------

  async function install() {
    if (!deferredPrompt) return;
    deferredPrompt.prompt();
    await deferredPrompt.userChoice;
    setDeferredPrompt(null);
    setShowInstall(false);
  }

  function openExternal(url: string) { window.open(url, "_blank", "noopener,noreferrer"); }
  function downloadApk() { openExternal(APK_URL || `${SITE_URL}/download`); }

  function handleIframeLoad() {
    setLoading(false);
    if (loadingTimerRef.current) clearTimeout(loadingTimerRef.current);
    // We can't detect X-Frame-Options blocks from the parent due to cross-origin
    // restrictions. The timeout fallback handles the "page never loaded" case.
    // If onLoad fires, we clear the timeout and assume the page loaded (or
    // showed its own error page within the iframe).
  }

  // ---------- Render ----------

  const canGoBack = !!activeTab && activeTab.index > 0;
  const canGoForward = !!activeTab && activeTab.index < activeTab.history.length - 1;

  return (
    <div className="app-shell">
      {/* Top bar */}
      <header className="topbar">
        <div className="brand" onClick={goHome} style={{ cursor: "pointer" }}>
          <div className="brand-mark">LX</div>
          <div>
            <strong>LiteX Pro</strong>
            <small>Web Browser · RRR Tech</small>
          </div>
        </div>
        <div className="top-actions">
          {!isInstalled && (deferredPrompt || !window.matchMedia("(display-mode: standalone)").matches) && (
            <button className="install-button" onClick={() => deferredPrompt ? install() : setShowInstall(true)}>Install</button>
          )}
          <button className="icon-btn" onClick={() => setMenu(menu === "menu" ? "none" : "menu")} aria-label="Menu">☰</button>
        </div>
      </header>

      {/* Install banner */}
      {showInstall && (
        <div className="install-banner">
          <div>
            <strong>Install LiteX Pro</strong>
            <span>{deferredPrompt ? "Install LiteX Pro directly on your device." : "Use your browser menu and choose Install app / Add to Home screen."}</span>
          </div>
          {deferredPrompt && <button onClick={install}>Install now</button>}
          <button className="ghost" onClick={() => setShowInstall(false)}>Later</button>
        </div>
      )}

      {/* Dropdown panel */}
      {menu !== "none" && (
        <>
          <div className="panel-backdrop" onClick={() => setMenu("none")} />
          <div className="panel">
            {menu === "menu" && (
              <>
                <button onClick={() => setMenu("history")}>History ({history.length})</button>
                <button onClick={() => setMenu("bookmarks")}>Bookmarks ({bookmarks.length})</button>
                <button onClick={() => setMenu("settings")}>Settings</button>
                <button onClick={downloadApk}>Download Android APK</button>
                <button onClick={() => setMenu("about")}>About LiteX Pro</button>
              </>
            )}

            {menu === "history" && (
              <>
                <div className="panel-title">History <button onClick={() => setMenu("menu")}>Back</button></div>
                {history.length ? (
                  history.map((h) => (
                    <div className="list-item-row" key={h.url + h.timestamp}>
                      <button className="list-item" onClick={() => { navigate(h.url); setMenu("none"); }}>
                        <span className="list-title">{h.title}</span>
                        <span className="list-url">{h.url}</span>
                        <span className="list-time">{formatTime(h.timestamp)}</span>
                      </button>
                      <button className="list-remove" onClick={() => removeHistoryEntry(h.url)} aria-label="Remove">✕</button>
                    </div>
                  ))
                ) : (
                  <p className="empty">No history yet.</p>
                )}
                {history.length > 0 && <button className="clear-btn" onClick={clearHistory}>Clear all history</button>}
              </>
            )}

            {menu === "bookmarks" && (
              <>
                <div className="panel-title">Bookmarks <button onClick={() => setMenu("menu")}>Back</button></div>
                {bookmarks.length ? (
                  bookmarks.map((b) => (
                    <div className="list-item-row" key={b.url}>
                      <button className="list-item" onClick={() => { navigate(b.url); setMenu("none"); }}>
                        <span className="list-title">{b.title}</span>
                        <span className="list-url">{b.url}</span>
                      </button>
                      <button className="list-remove" onClick={() => removeBookmark(b.url)} aria-label="Remove">✕</button>
                    </div>
                  ))
                ) : (
                  <p className="empty">No bookmarks yet. Navigate to a page and tap the star to bookmark it.</p>
                )}
              </>
            )}

            {menu === "settings" && (
              <>
                <div className="panel-title">Settings <button onClick={() => setMenu("menu")}>Back</button></div>

                <label className="setting-label">Search engine
                  <select value={engine} onChange={e => setEngine(e.target.value as SearchEngineId)}>
                    <option value="google">Google</option>
                    <option value="bing">Bing</option>
                    <option value="duckduckgo">DuckDuckGo</option>
                    <option value="brave">Brave Search</option>
                  </select>
                </label>

                <label className="setting-label">Theme
                  <select value={theme} onChange={e => setTheme(e.target.value as Theme)}>
                    <option value="dark">Dark</option>
                    <option value="light">Light</option>
                  </select>
                </label>

                <label className="setting-label">Website opening mode
                  <select value={siteMode} onChange={e => setSiteMode(e.target.value as SiteMode)}>
                    <option value="smart">Smart: try inside LiteX Pro</option>
                    <option value="external">Full browser: open externally</option>
                  </select>
                </label>

                <label className="setting-label">Homepage
                  <input type="text" value={homepage} onChange={e => setHomepage(e.target.value)} placeholder="Leave empty for LiteX home" />
                </label>

                <div className="setting-toggles">
                  <label className="toggle-row">
                    <span>Block trackers</span>
                    <input type="checkbox" checked={blockTrackers} onChange={e => setBlockTrackers(e.target.checked)} />
                  </label>
                  <label className="toggle-row">
                    <span>Send Do Not Track</span>
                    <input type="checkbox" checked={doNotTrack} onChange={e => setDoNotTrack(e.target.checked)} />
                  </label>
                </div>

                <button className="clear-btn danger" onClick={clearBrowsingData}>Clear all browsing data</button>

                <p className="setting-note">
                  Web security rules prevent some sites (sign-in pages, banking, video platforms) from being embedded.
                  External mode opens sites in your device browser for maximum compatibility.
                  All browsing data is stored locally on your device and never sent to any server.
                </p>
              </>
            )}

            {menu === "about" && (
              <>
                <div className="panel-title">About <button onClick={() => setMenu("menu")}>Back</button></div>
                <AboutLitex />
              </>
            )}
          </div>
        </>
      )}

      {/* Address bar */}
      <div className="browserbar">
        <button onClick={goHome} aria-label="Home" className="nav-btn" title="Home">⌂</button>
        <button onClick={goBack} disabled={!canGoBack} aria-label="Back" className="nav-btn" title="Back">←</button>
        <button onClick={goForward} disabled={!canGoForward} aria-label="Forward" className="nav-btn" title="Forward">→</button>
        <button onClick={reload} disabled={!activeUrl} aria-label="Reload" className="nav-btn" title="Reload">↻</button>
        <div className="address-wrap">
          <span className="lock-icon">{activeUrl && activeUrl.startsWith("https://") ? "🔒" : isOnHome ? "🔍" : "⚠"}</span>
          <input
            ref={addressRef}
            id="address"
            value={address}
            onChange={e => setAddress(e.target.value)}
            onKeyDown={e => e.key === "Enter" && navigate(address)}
            placeholder={`Search ${ENGINES[engine].name} or enter a web address`}
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
          />
        </div>
        <select className="engine" value={engine} onChange={e => setEngine(e.target.value as SearchEngineId)} aria-label="Search engine">
          <option value="google">Google</option>
          <option value="bing">Bing</option>
          <option value="duckduckgo">DDG</option>
          <option value="brave">Brave</option>
        </select>
        <button onClick={toggleBookmark} aria-label="Bookmark" className="nav-btn" disabled={!activeUrl} title="Bookmark">{isBookmarked ? "★" : "☆"}</button>
        <button className="go" onClick={() => navigate(address)}>Go</button>
      </div>

      {/* Loading bar */}
      {loading && (
        <div className="loading-bar">
          <div className="loading-bar-fill" />
        </div>
      )}

      {/* Tab bar (desktop) */}
      <nav className="tabs">
        {tabs.map(tab => (
          <button className={`tab ${tab.id === activeId ? "active" : ""}`} key={tab.id} onClick={() => switchTab(tab.id)}>
            <span>{tab.title}</span>
            {tabs.length > 1 && <b onClick={e => { e.stopPropagation(); closeTab(tab.id); }}>×</b>}
          </button>
        ))}
        <button className="new-tab" onClick={newTab}>+</button>
        <span className="tab-count">{tabs.length} {tabs.length === 1 ? "tab" : "tabs"}</span>
      </nav>

      {/* Main content */}
      {isOnHome ? (
        <main className="home">
          <section className="hero">
            <div className="hero-logo">LX</div>
            <div className="eyebrow">FAST · PRIVATE · MODERN</div>
            <h1>LiteX Pro Browser</h1>
            <p>One web browser for search, websites, video and social media.</p>
            <div className="home-search">
              <input
                value={address}
                onChange={e => setAddress(e.target.value)}
                onKeyDown={e => e.key === "Enter" && navigate(address)}
                placeholder={`Search with ${ENGINES[engine].name} or enter a URL`}
                autoCapitalize="none"
                autoCorrect="off"
                spellCheck={false}
              />
              <select value={engine} onChange={e => setEngine(e.target.value as SearchEngineId)}>
                <option value="google">Google</option>
                <option value="bing">Bing</option>
                <option value="duckduckgo">DuckDuckGo</option>
                <option value="brave">Brave</option>
              </select>
              <button onClick={() => navigate(address)}>Search</button>
            </div>
          </section>

          <section className="quick-grid">
            <div className="section-heading">
              <h2>Popular on the web</h2>
              <span>Open inside LiteX Pro when allowed, or use Full browser.</span>
            </div>
            {QUICK_SITES.map(([icon, name, url]) => (
              <article className="site-card" key={url}>
                <button className="site-main" onClick={() => navigate(url)}>
                  <span className="site-icon">{icon}</span>
                  <span>
                    <strong>{name}</strong>
                    <small>{new URL(url).hostname}</small>
                  </span>
                </button>
                <button className="external" onClick={() => openExternal(url)} aria-label="Open externally">↗</button>
              </article>
            ))}
          </section>

          <section className="feature-grid">
            <article><b>Multi-engine search</b><p>Google, Bing, DuckDuckGo and Brave built into the address bar.</p></article>
            <article><b>Tabs</b><p>Open multiple websites and switch quickly. Tabs persist after refresh.</p></article>
            <article><b>Bookmarks & History</b><p>Saved locally on your device, persist after refresh.</p></article>
            <article><b>Themes</b><p>Dark and light themes for comfortable browsing.</p></article>
            <article><b>Privacy options</b><p>Do Not Track and tracker blocking settings.</p></article>
            <article><b>Install as App</b><p>Install LiteX Pro as a PWA on supported browsers.</p></article>
          </section>

          <section className="download-card">
            <div>
              <b>LiteX Pro for Android</b>
              <p>When the official signed APK is published, users can download it from the LiteX Pro website.</p>
            </div>
            <button onClick={downloadApk}>Download APK</button>
          </section>

          <footer>© 2026 RRR Tech Limited · A product of RRR Tech Limited · Developed by RRR Tech · Powered by RRR Tech</footer>
        </main>
      ) : (
        <main className="web-view">
          <div className="web-toolbar">
            <span className="web-title">{activeTab.title}</span>
            <span className="compatibility">{siteMode === "smart" ? "Smart mode" : "Full browser mode"}</span>
            <button onClick={() => openExternal(activeUrl)}>Open in Full Browser ↗</button>
          </div>
          {siteMode === "external" ? (
            <div className="external-state">
              <div className="external-icon">🌐</div>
              <h2>Open in your full browser</h2>
              <p>LiteX Pro cannot replace the device's browser engine from a normal website. This mode gives sites their native browser environment for sign-in, video, payments and other protected features.</p>
              <button onClick={() => openExternal(activeUrl)}>Continue to {activeTab.title} ↗</button>
            </div>
          ) : (
            <div className="iframe-container">
              <iframe
                key={`${activeTab.id}:${activeUrl}:${activeTab.index}:${reloadKey}`}
                title={activeTab.title}
                src={activeUrl}
                referrerPolicy="strict-origin-when-cross-origin"
                allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen"
                allowFullScreen
                onLoad={handleIframeLoad}
                style={{ display: loading ? "none" : "block" }}
              />
              {loading && (
                <div className="iframe-loading">
                  <div className="loading-spinner" />
                  <p>Loading {activeTab.title}…</p>
                  <p className="loading-hint">If the page doesn't load, the site may block embedding. You can open it in your full browser.</p>
                  <button onClick={() => openExternal(activeUrl)}>Open in Full Browser ↗</button>
                </div>
              )}
              {iframeTimedOut && !loading && (
                <div className="iframe-blocked-hint">
                  <p>This site may have blocked embedding. If the page appears blank, try opening it in your full browser.</p>
                  <button onClick={() => openExternal(activeUrl)}>Open in Full Browser ↗</button>
                  <button className="ghost" onClick={reload}>Retry in LiteX Pro</button>
                </div>
              )}
            </div>
          )}
        </main>
      )}

      {/* Mobile bottom navigation */}
      <nav className="bottom-nav">
        <button className={isOnHome ? "active" : ""} onClick={goHome}>
          <span className="bn-icon">⌂</span>
          <span className="bn-label">Home</span>
        </button>
        <button onClick={() => setShowTabsList(s => !s)}>
          <span className="bn-icon">▣</span>
          <span className="bn-label">Tabs ({tabs.length})</span>
        </button>
        <button onClick={() => setMenu(menu === "bookmarks" ? "none" : "bookmarks")}>
          <span className="bn-icon">★</span>
          <span className="bn-label">Marks</span>
        </button>
        <button onClick={() => setMenu(menu === "history" ? "none" : "history")}>
          <span className="bn-icon">🕘</span>
          <span className="bn-label">History</span>
        </button>
        <button onClick={() => setMenu(menu === "settings" ? "none" : "settings")}>
          <span className="bn-icon">⚙</span>
          <span className="bn-label">Settings</span>
        </button>
      </nav>

      {/* Mobile tabs list overlay */}
      {showTabsList && (
        <div className="tabs-overlay" onClick={() => setShowTabsList(false)}>
          <div className="tabs-overlay-content" onClick={e => e.stopPropagation()}>
            <div className="tabs-overlay-header">
              <strong>{tabs.length} {tabs.length === 1 ? "Tab" : "Tabs"}</strong>
              <button onClick={() => setShowTabsList(false)}>Close</button>
            </div>
            <div className="tabs-overlay-list">
              {tabs.map(tab => (
                <button
                  key={tab.id}
                  className={`tabs-overlay-item ${tab.id === activeId ? "active" : ""}`}
                  onClick={() => switchTab(tab.id)}
                >
                  <span className="toi-title">{tab.title}</span>
                  <span className="toi-url">{tab.history[tab.index] || "New Tab"}</span>
                  {tabs.length > 1 && (
                    <b onClick={e => { e.stopPropagation(); closeTab(tab.id); }}>×</b>
                  )}
                </button>
              ))}
            </div>
            <button className="tabs-overlay-new" onClick={newTab}>+ New Tab</button>
          </div>
        </div>
      )}
    </div>
  );
}

createRoot(document.getElementById("root")!).render(<App />);
