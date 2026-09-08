import React, { useEffect, useMemo, useState } from "react";
import { createRoot } from "react-dom/client";
import { AboutLitex } from "./about";
import "./style.css";

type SearchEngine = "google" | "bing";
type Tab = { id: number; title: string; history: string[]; index: number };
type Bookmark = { title: string; url: string };

const ENGINES: Record<SearchEngine, { name: string; url: string }> = {
  google: { name: "Google", url: "https://www.google.com/search?q=" },
  bing: { name: "Bing", url: "https://www.bing.com/search?q=" },
};
const APK_URL = import.meta.env.VITE_LITEX_APK_URL || "";
const SITE_URL = import.meta.env.VITE_LITEX_SITE_URL || window.location.origin;
const HOME_URL = "";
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

function safeRead<T>(key: string, fallback: T): T {
  try { return JSON.parse(localStorage.getItem(key) || "") as T; } catch { return fallback; }
}
function isUrl(value: string) {
  return /^(https?:\/\/|ftp:\/\/)/i.test(value);
}
function normalizeInput(value: string, engine: SearchEngine) {
  const input = value.trim();
  if (!input) return HOME_URL;
  if (/^[a-z][a-z0-9+.-]*:\/\//i.test(input)) return input;
  if (/^localhost(?::\d+)?(?:\/.*)?$/i.test(input)) return `http://${input}`;
  if (/^(www\.)?[\w.-]+\.[a-z]{2,}(?::\d+)?(?:\/.*)?$/i.test(input)) return `https://${input}`;
  return `${ENGINES[engine].url}${encodeURIComponent(input)}`;
}
function titleFor(url: string) {
  if (!url) return "New Tab";
  try { return new URL(url).hostname.replace(/^www\./, ""); } catch { return "Search"; }
}
function createTab(id = Date.now()): Tab { return { id, title: "New Tab", history: [], index: -1 }; }

function App() {
  const [tabs, setTabs] = useState<Tab[]>([createTab(1)]);
  const [activeId, setActiveId] = useState(1);
  const [address, setAddress] = useState("");
  const [engine, setEngine] = useState<SearchEngine>(() => safeRead("litex-engine", "google"));
  const [history, setHistory] = useState<string[]>(() => safeRead("litex-history", []));
  const [bookmarks, setBookmarks] = useState<Bookmark[]>(() => safeRead("litex-bookmarks", []));
  const [deferredPrompt, setDeferredPrompt] = useState<any>(null);
  const [showInstall, setShowInstall] = useState(false);
  const [menu, setMenu] = useState<"none" | "history" | "bookmarks" | "settings" | "menu" | "about">("none");
  const [siteMode, setSiteMode] = useState<"smart" | "external">(() => safeRead("litex-mode", "smart"));
  const [isInstalled, setIsInstalled] = useState(false);

  const activeTab = useMemo(() => tabs.find(t => t.id === activeId) || tabs[0], [tabs, activeId]);
  const activeUrl = activeTab?.history[activeTab.index] || "";
  const isBookmarked = !!activeUrl && bookmarks.some(b => b.url === activeUrl);

  useEffect(() => { setAddress(activeUrl); }, [activeId, activeUrl]);
  useEffect(() => { localStorage.setItem("litex-history", JSON.stringify(history.slice(0, 200))); }, [history]);
  useEffect(() => { localStorage.setItem("litex-bookmarks", JSON.stringify(bookmarks)); }, [bookmarks]);
  useEffect(() => { localStorage.setItem("litex-engine", JSON.stringify(engine)); }, [engine]);
  useEffect(() => { localStorage.setItem("litex-mode", JSON.stringify(siteMode)); }, [siteMode]);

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

  useEffect(() => {
    const key = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "l") { e.preventDefault(); document.getElementById("address")?.focus(); }
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "t") { e.preventDefault(); newTab(); }
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "w") { e.preventDefault(); closeTab(activeId); }
      if (e.altKey && e.key === "ArrowLeft") { e.preventDefault(); goBack(); }
      if (e.altKey && e.key === "ArrowRight") { e.preventDefault(); goForward(); }
    };
    window.addEventListener("keydown", key);
    return () => window.removeEventListener("keydown", key);
  });

  function navigate(raw: string, id = activeId) {
    const target = normalizeInput(raw, engine);
    if (!target) return;
    setTabs(prev => prev.map(t => {
      if (t.id !== id) return t;
      const next = t.history.slice(0, t.index + 1);
      next.push(target);
      return { ...t, history: next.slice(-50), index: Math.min(next.length - 1, 49), title: titleFor(target) };
    }));
    setHistory(prev => [target, ...prev.filter(x => x !== target)].slice(0, 200));
    setAddress(target);
  }
  function goBack() { setTabs(prev => prev.map(t => t.id === activeId && t.index > 0 ? { ...t, index: t.index - 1, title: titleFor(t.history[t.index - 1]) } : t)); }
  function goForward() { setTabs(prev => prev.map(t => t.id === activeId && t.index < t.history.length - 1 ? { ...t, index: t.index + 1, title: titleFor(t.history[t.index + 1]) } : t)); }
  function reload() { if (activeUrl) setTabs(prev => prev.map(t => t.id === activeId ? { ...t, history: [...t.history] } : t)); }
  function goHome() { setTabs(prev => prev.map(t => t.id === activeId ? { ...t, history: [], index: -1, title: "New Tab" } : t)); setAddress(""); }
  function newTab() { const id = Date.now(); setTabs(prev => [...prev, createTab(id)]); setActiveId(id); setMenu("none"); }
  function closeTab(id: number) {
    if (tabs.length === 1) return;
    const i = tabs.findIndex(t => t.id === id); const rest = tabs.filter(t => t.id !== id);
    setTabs(rest); if (id === activeId) setActiveId(rest[Math.max(0, i - 1)].id);
  }
  function toggleBookmark() {
    if (!activeUrl) return;
    setBookmarks(prev => isBookmarked ? prev.filter(b => b.url !== activeUrl) : [{ title: activeTab.title, url: activeUrl }, ...prev]);
  }
  async function install() {
    if (!deferredPrompt) return;
    deferredPrompt.prompt();
    await deferredPrompt.userChoice;
    setDeferredPrompt(null); setShowInstall(false);
  }
  function openExternal(url: string) { window.open(url, "_blank", "noopener,noreferrer"); }
  function downloadApk() { openExternal(APK_URL || `${SITE_URL}/download`); }
  function clearHistory() { setHistory([]); localStorage.removeItem("litex-history"); }

  return <div className="app-shell">
    <header className="topbar">
      <div className="brand"><div className="brand-mark">LX</div><div><strong>LiteX Pro</strong><small>Web Browser · RRR Tech</small></div></div>
      <div className="top-actions">
        {!isInstalled && (deferredPrompt || !window.matchMedia("(display-mode: standalone)").matches) && <button className="install-button" onClick={() => deferredPrompt ? install() : setShowInstall(true)}>⌂ Install</button>}
        <button className="icon-btn" onClick={() => setMenu(menu === "menu" ? "none" : "menu")} aria-label="Menu">☰</button>
      </div>
    </header>

    {showInstall && <div className="install-banner">
      <div><strong>Install LiteX Pro</strong><span>{deferredPrompt ? "Install LiteX Pro directly on your device." : "For Chrome/Edge: use the browser menu and choose Install app / Add to Home screen."}</span></div>
      {deferredPrompt && <button onClick={install}>Install now</button>}
      <button className="ghost" onClick={() => setShowInstall(false)}>Later</button>
    </div>}

    {menu !== "none" && <div className="panel">
      {menu === "menu" && <>
        <button onClick={() => setMenu("history")}>🕘 History ({history.length})</button>
        <button onClick={() => setMenu("bookmarks")}>⭐ Bookmarks ({bookmarks.length})</button>
        <button onClick={() => setMenu("settings")}>⚙ Settings</button>
        <button onClick={downloadApk}>📥 Download Android APK</button>
        <button onClick={() => setMenu("about")}>ℹ About LiteX Pro</button>
      </>}
      {menu === "history" && <><div className="panel-title">History <button onClick={() => setMenu("menu")}>←</button></div>{history.length ? history.map((u, i) => <button className="list-item" key={u + i} onClick={() => { navigate(u); setMenu("none"); }}>{u}</button>) : <p className="empty">No history yet.</p>}<button onClick={clearHistory}>Clear history</button></>}
      {menu === "bookmarks" && <><div className="panel-title">Bookmarks <button onClick={() => setMenu("menu")}>←</button></div>{bookmarks.length ? bookmarks.map((b, i) => <button className="list-item" key={b.url + i} onClick={() => { navigate(b.url); setMenu("none"); }}>⭐ {b.title}<small>{b.url}</small></button>) : <p className="empty">No bookmarks yet.</p>}</>}
      {menu === "settings" && <><div className="panel-title">Settings <button onClick={() => setMenu("menu")}>←</button></div><label>Search engine<select value={engine} onChange={e => setEngine(e.target.value as SearchEngine)}><option value="google">Google</option><option value="bing">Bing</option></select></label><label>Website opening mode<select value={siteMode} onChange={e => setSiteMode(e.target.value as "smart" | "external")}><option value="smart">Smart: try inside LiteX Pro</option><option value="external">Full browser: open externally</option></select></label><p className="setting-note">Web security rules can prevent some sites, sign-in pages, video platforms and banking pages from being embedded. External mode uses the device browser for maximum compatibility.</p></>}
      {menu === "about" && <><div className="panel-title">About <button onClick={() => setMenu("menu")}>←</button></div><AboutLitex /></>}
    </div>}

    <div className="browserbar">
      <button onClick={goHome} aria-label="Home">⌂</button><button onClick={goBack} disabled={!activeTab || activeTab.index <= 0} aria-label="Back">←</button><button onClick={goForward} disabled={!activeTab || activeTab.index >= activeTab.history.length - 1} aria-label="Forward">→</button><button onClick={reload} disabled={!activeUrl} aria-label="Reload">↻</button>
      <div className="address-wrap"><span>🔒</span><input id="address" value={address} onChange={e => setAddress(e.target.value)} onKeyDown={e => e.key === "Enter" && navigate(address)} placeholder={`Search ${ENGINES[engine].name} or enter a web address`} autoCapitalize="none" autoCorrect="off" spellCheck={false}/></div>
      <select className="engine" value={engine} onChange={e => setEngine(e.target.value as SearchEngine)} aria-label="Search engine"><option value="google">Google</option><option value="bing">Bing</option></select>
      <button onClick={toggleBookmark} aria-label="Bookmark">{isBookmarked ? "★" : "☆"}</button><button className="go" onClick={() => navigate(address)}>Go</button>
    </div>

    <nav className="tabs">{tabs.map(tab => <button className={`tab ${tab.id === activeId ? "active" : ""}`} key={tab.id} onClick={() => setActiveId(tab.id)}><span>{tab.title}</span>{tabs.length > 1 && <b onClick={e => { e.stopPropagation(); closeTab(tab.id); }}>×</b>}</button>)}<button className="new-tab" onClick={newTab}>＋</button></nav>

    {!activeUrl ? <main className="home">
      <section className="hero"><div className="hero-logo">LX</div><div className="eyebrow">FAST · PRIVATE · MODERN</div><h1>LiteX Pro Browser</h1><p>One web browser for search, websites, video and social media.</p>
        <div className="home-search"><input value={address} onChange={e => setAddress(e.target.value)} onKeyDown={e => e.key === "Enter" && navigate(address)} placeholder={`Search with ${ENGINES[engine].name} or enter a URL`}/><select value={engine} onChange={e => setEngine(e.target.value as SearchEngine)}><option value="google">Google</option><option value="bing">Bing</option></select><button onClick={() => navigate(address)}>Search</button></div>
      </section>
      <section className="quick-grid"><div className="section-heading"><h2>Popular on the web</h2><span>Open inside LiteX Pro when allowed, or use Full browser.</span></div>{QUICK_SITES.map(([icon, name, url]) => <article className="site-card" key={url}><button className="site-main" onClick={() => navigate(url)}><span className="site-icon">{icon}</span><span><strong>{name}</strong><small>{new URL(url).hostname}</small></span></button><button className="external" onClick={() => openExternal(url)}>↗</button></article>)}</section>
      <section className="feature-grid"><article><b>🔎 Dual search</b><p>Google and Bing built into the address bar.</p></article><article><b>📑 Tabs</b><p>Open multiple websites and switch quickly.</p></article><article><b>⭐ Bookmarks & History</b><p>Saved locally on your device.</p></article><article><b>🔐 Login support</b><p>Social, Google and other sign-ins can use the external full browser when embedding is blocked.</p></article><article><b>▶ YouTube</b><p>Open YouTube directly; embedded playback depends on YouTube's web security policies.</p></article><article><b>📲 Install as App</b><p>Install LiteX Pro as a PWA on supported browsers.</p></article></section>
      <section className="download-card"><div><b>LiteX Pro for Android</b><p>When the official signed APK is published, users can download it from the LiteX Pro website.</p></div><button onClick={downloadApk}>Download APK</button></section>
      <footer>© 2026 RRR Tech Limited · A product of RRR Tech Limited · Developed by RRR Tech · Powered by RRR Tech</footer>
    </main> : <main className="web-view">
      <div className="web-toolbar"><span>🌐 {activeTab.title}</span><span className="compatibility">{siteMode === "smart" ? "Smart mode" : "Full browser mode"}</span><button onClick={() => openExternal(activeUrl)}>Open in Full Browser ↗</button></div>
      {siteMode === "external" ? <div className="external-state"><div>🌐</div><h2>Open in your full browser</h2><p>LiteX Pro cannot replace the device's Chromium/WebView engine from a normal website. This mode gives sites their native browser environment for sign-in, video, payments and other protected features.</p><button onClick={() => openExternal(activeUrl)}>Continue to {activeTab.title} ↗</button></div> : <iframe key={`${activeTab.id}:${activeUrl}:${activeTab.index}`} title={activeTab.title} src={activeUrl} referrerPolicy="strict-origin-when-cross-origin" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen" allowFullScreen />}
    </main>}
  </div>;
}

createRoot(document.getElementById("root")!).render(<App />);
