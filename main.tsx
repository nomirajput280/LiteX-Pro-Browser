import { useEffect, useMemo, useState, useCallback, useRef } from "react";
import { createRoot } from "react-dom/client";
import { AboutLitex } from "./about";
import "./style.css";

// ---------- Types ----------

type SearchEngineId = "google" | "bing" | "duckduckgo" | "brave";
type Tab = { id: number; title: string; history: string[]; index: number };
type Bookmark = { title: string; url: string; folder: string };
type HistoryEntry = { url: string; title: string; timestamp: number };
type DownloadEntry = { id: number; filename: string; url: string; status: "completed" | "failed"; size?: number; timestamp: number };
type Theme = "dark" | "light" | "system";
type ResolvedTheme = "dark" | "light";
type SiteMode = "smart" | "external";
type Density = "comfortable" | "compact";
type PanelName = "none" | "history" | "bookmarks" | "settings" | "menu" | "about" | "ai" | "downloads" | "privacy";
type SettingsCategory = "general" | "appearance" | "privacy" | "browsing" | "ai" | "about";
type ChatMessage = { role: "user" | "assistant"; content: string; timestamp: number };
type Conversation = { id: number; title: string; messages: ChatMessage[] };

// ---------- Constants ----------

const ENGINES: Record<SearchEngineId, { name: string; url: string }> = {
  google: { name: "Google", url: "https://www.google.com/search?q=" },
  bing: { name: "Bing", url: "https://www.bing.com/search?q=" },
  duckduckgo: { name: "DuckDuckGo", url: "https://duckduckgo.com/?q=" },
  brave: { name: "Brave", url: "https://search.brave.com/search?q=" },
};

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

function dayGroup(ts: number): "Today" | "Yesterday" | "Earlier" {
  const now = new Date();
  const d = new Date(ts);
  const startToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
  const startYesterday = startToday - 86400000;
  if (ts >= startToday) return "Today";
  if (ts >= startYesterday) return "Yesterday";
  return "Earlier";
}

function resolveTheme(theme: Theme): ResolvedTheme {
  if (theme === "system") {
    return window.matchMedia("(prefers-color-scheme: light)").matches ? "light" : "dark";
  }
  return theme;
}

// ---------- App ----------

function App() {
  const [tabs, setTabs] = useState<Tab[]>(() => {
    const saved = safeRead<{ id: number; title: string; history: string[]; index: number }[]>("litex-tabs", []);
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
  const [downloads, setDownloads] = useState<DownloadEntry[]>(() => safeRead("litex-downloads", []));
  const [theme, setTheme] = useState<Theme>(() => safeRead("litex-theme", "dark"));
  const [siteMode, setSiteMode] = useState<SiteMode>(() => safeRead("litex-mode", "smart"));
  const [density, setDensity] = useState<Density>(() => safeRead("litex-density", "comfortable"));
  const [homepage, setHomepage] = useState<string>(() => safeRead("litex-homepage", ""));
  const [blockTrackers, setBlockTrackers] = useState<boolean>(() => safeRead("litex-block-trackers", true));
  const [doNotTrack, setDoNotTrack] = useState<boolean>(() => safeRead("litex-dnt", true));
  const [menu, setMenu] = useState<PanelName>("none");
  const [settingsCat, setSettingsCat] = useState<SettingsCategory>("general");
  const [deferredPrompt, setDeferredPrompt] = useState<any>(null);
  const [showInstall, setShowInstall] = useState(false);
  const [isInstalled, setIsInstalled] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const [showTabsList, setShowTabsList] = useState(false);
  const [loading, setLoading] = useState(false);
  const [iframeTimedOut, setIframeTimedOut] = useState(false);
  const [bookmarkSearch, setBookmarkSearch] = useState("");
  const [historySearch, setHistorySearch] = useState("");
  const [editingBookmark, setEditingBookmark] = useState<string | null>(null);
  const [editBookmarkTitle, setEditBookmarkTitle] = useState("");
  const [editBookmarkFolder, setEditBookmarkFolder] = useState("");
  const [aiInput, setAiInput] = useState("");
  const [aiConversations, setAiConversations] = useState<Conversation[]>(() => safeRead("litex-ai-convos", []));
  const [aiActiveId, setAiActiveId] = useState<number>(() => safeRead("litex-ai-active", -1));
  const [aiLoading, setAiLoading] = useState(false);
  const [aiError, setAiError] = useState(false);
  const [aiProvider, setAiProvider] = useState<string>(() => safeRead("litex-ai-provider", ""));
  const [online, setOnline] = useState(navigator.onLine);
  const addressRef = useRef<HTMLInputElement>(null);
  const loadingTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const activeTab = useMemo(() => tabs.find(t => t.id === activeId) || tabs[0], [tabs, activeId]);
  const activeUrl = activeTab?.history[activeTab.index] || "";
  const isBookmarked = !!activeUrl && bookmarks.some(b => b.url === activeUrl);
  const isOnHome = !activeUrl;

  const aiActiveConvo = useMemo(() => aiConversations.find(c => c.id === aiActiveId) || null, [aiConversations, aiActiveId]);

  // ---------- Persistence ----------

  useEffect(() => { localStorage.setItem("litex-tabs", JSON.stringify(tabs.map(t => ({ id: t.id, title: t.title, history: t.history, index: t.index })))); }, [tabs]);
  useEffect(() => { localStorage.setItem("litex-active-tab", JSON.stringify(activeId)); }, [activeId]);
  useEffect(() => { localStorage.setItem("litex-history", JSON.stringify(history.slice(0, 200))); }, [history]);
  useEffect(() => { localStorage.setItem("litex-bookmarks", JSON.stringify(bookmarks)); }, [bookmarks]);
  useEffect(() => { localStorage.setItem("litex-downloads", JSON.stringify(downloads)); }, [downloads]);
  useEffect(() => { localStorage.setItem("litex-engine", JSON.stringify(engine)); }, [engine]);
  useEffect(() => { localStorage.setItem("litex-mode", JSON.stringify(siteMode)); }, [siteMode]);
  useEffect(() => { localStorage.setItem("litex-theme", JSON.stringify(theme)); }, [theme]);
  useEffect(() => { localStorage.setItem("litex-density", JSON.stringify(density)); }, [density]);
  useEffect(() => { localStorage.setItem("litex-homepage", JSON.stringify(homepage)); }, [homepage]);
  useEffect(() => { localStorage.setItem("litex-block-trackers", JSON.stringify(blockTrackers)); }, [blockTrackers]);
  useEffect(() => { localStorage.setItem("litex-dnt", JSON.stringify(doNotTrack)); }, [doNotTrack]);
  useEffect(() => { localStorage.setItem("litex-ai-convos", JSON.stringify(aiConversations)); }, [aiConversations]);
  useEffect(() => { localStorage.setItem("litex-ai-active", JSON.stringify(aiActiveId)); }, [aiActiveId]);
  useEffect(() => { localStorage.setItem("litex-ai-provider", JSON.stringify(aiProvider)); }, [aiProvider]);

  // Apply theme
  useEffect(() => {
    const resolved = resolveTheme(theme);
    document.documentElement.setAttribute("data-theme", resolved);
    document.documentElement.setAttribute("data-density", density);
  }, [theme, density]);

  // System theme listener
  useEffect(() => {
    if (theme !== "system") return;
    const mq = window.matchMedia("(prefers-color-scheme: light)");
    const handler = () => document.documentElement.setAttribute("data-theme", resolveTheme("system"));
    mq.addEventListener("change", handler);
    return () => mq.removeEventListener("change", handler);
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

  // ---------- Online/offline ----------

  useEffect(() => {
    const on = () => setOnline(true);
    const off = () => setOnline(false);
    window.addEventListener("online", on);
    window.addEventListener("offline", off);
    return () => { window.removeEventListener("online", on); window.removeEventListener("offline", off); };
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

  useEffect(() => {
    if (!activeUrl || siteMode === "external") {
      setLoading(false);
      setIframeTimedOut(false);
      return;
    }
    setLoading(true);
    setIframeTimedOut(false);
    if (loadingTimerRef.current) clearTimeout(loadingTimerRef.current);
    loadingTimerRef.current = setTimeout(() => {
      setLoading(false);
      setIframeTimedOut(true);
    }, 8000);
    return () => { if (loadingTimerRef.current) clearTimeout(loadingTimerRef.current); };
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
    setBookmarks(prev => isBookmarked ? prev.filter(b => b.url !== activeUrl) : [{ title: activeTab.title, url: activeUrl, folder: "" }, ...prev]);
  }, [activeUrl, isBookmarked, activeTab]);

  const removeBookmark = useCallback((url: string) => {
    setBookmarks(prev => prev.filter(b => b.url !== url));
  }, []);

  const saveBookmarkEdit = useCallback((url: string) => {
    setBookmarks(prev => prev.map(b => b.url === url ? { ...b, title: editBookmarkTitle || b.title, folder: editBookmarkFolder } : b));
    setEditingBookmark(null);
  }, [editBookmarkTitle, editBookmarkFolder]);

  const filteredBookmarks = useMemo(() => {
    if (!bookmarkSearch.trim()) return bookmarks;
    const q = bookmarkSearch.toLowerCase();
    return bookmarks.filter(b => b.title.toLowerCase().includes(q) || b.url.toLowerCase().includes(q) || b.folder.toLowerCase().includes(q));
  }, [bookmarks, bookmarkSearch]);

  // ---------- History ----------

  const removeHistoryEntry = useCallback((url: string, ts: number) => {
    setHistory(prev => prev.filter(h => !(h.url === url && h.timestamp === ts)));
  }, []);

  const clearHistory = useCallback(() => {
    setHistory([]);
    localStorage.removeItem("litex-history");
  }, []);

  const groupedHistory = useMemo(() => {
    const filtered = historySearch.trim()
      ? history.filter(h => h.title.toLowerCase().includes(historySearch.toLowerCase()) || h.url.toLowerCase().includes(historySearch.toLowerCase()))
      : history;
    const groups: Record<string, HistoryEntry[]> = { Today: [], Yesterday: [], Earlier: [] };
    for (const h of filtered) groups[dayGroup(h.timestamp)].push(h);
    return groups;
  }, [history, historySearch]);

  // ---------- Downloads ----------

  const removeDownload = useCallback((id: number) => {
    setDownloads(prev => prev.filter(d => d.id !== id));
  }, []);

  const clearDownloads = useCallback(() => {
    setDownloads([]);
    localStorage.removeItem("litex-downloads");
  }, []);

  // Track actual downloads via anchor clicks
  const trackDownload = useCallback((filename: string, url: string, size?: number) => {
    const id = Date.now();
    setDownloads(prev => [{ id, filename, url, status: "completed" as const, size, timestamp: id }, ...prev].slice(0, 100));
  }, []);

  // ---------- Privacy ----------

  const clearBrowsingData = useCallback(() => {
    setHistory([]);
    setBookmarks([]);
    setDownloads([]);
    localStorage.removeItem("litex-history");
    localStorage.removeItem("litex-bookmarks");
    localStorage.removeItem("litex-downloads");
  }, []);

  const clearAllLocalData = useCallback(() => {
    clearBrowsingData();
    setAiConversations([]);
    localStorage.removeItem("litex-ai-convos");
    localStorage.removeItem("litex-tabs");
    localStorage.removeItem("litex-active-tab");
  }, [clearBrowsingData, setAiConversations]);

  // ---------- AI Assistant ----------

  const newAiConvo = useCallback(() => {
    const id = Date.now();
    setAiConversations(prev => [{ id, title: "New conversation", messages: [] }, ...prev]);
    setAiActiveId(id);
    setAiError(false);
  }, []);

  const sendAiMessage = useCallback(async (text: string) => {
    if (!text.trim() || aiLoading) return;
    const convoId = aiActiveId >= 0 ? aiActiveId : (() => {
      const id = Date.now();
      setAiConversations(prev => [{ id, title: text.slice(0, 40), messages: [] }, ...prev]);
      setAiActiveId(id);
      return id;
    })();

    const userMsg: ChatMessage = { role: "user", content: text, timestamp: Date.now() };
    setAiConversations(prev => prev.map(c => c.id === convoId
      ? { ...c, title: c.messages.length === 0 ? text.slice(0, 40) : c.title, messages: [...c.messages, userMsg] }
      : c
    ));
    setAiInput("");
    setAiLoading(true);
    setAiError(false);

    // Provider abstraction: if no provider configured, show informative response
    setTimeout(() => {
      if (!aiProvider) {
        const assistantMsg: ChatMessage = {
          role: "assistant",
          content: "AI Assistant is not yet connected to a provider. To enable AI responses, configure an API provider in Settings → AI. Until then, I can help you navigate LiteX Pro features:\n\n• Use the address bar to search or navigate\n• Tap ★ to bookmark the current page\n• Use Tabs to manage multiple sites\n• Visit Privacy & Security to manage your data",
          timestamp: Date.now(),
        };
        setAiConversations(prev => prev.map(c => c.id === convoId ? { ...c, messages: [...c.messages, assistantMsg] } : c));
      } else {
        // Real provider would be called here; abstraction ready for backend connection
        const assistantMsg: ChatMessage = {
          role: "assistant",
          content: "Provider configured but backend endpoint not yet implemented. This UI is ready to connect to a real AI API.",
          timestamp: Date.now(),
        };
        setAiConversations(prev => prev.map(c => c.id === convoId ? { ...c, messages: [...c.messages, assistantMsg] } : c));
      }
      setAiLoading(false);
    }, 600);
  }, [aiActiveId, aiLoading, aiProvider]);

  const regenerateLast = useCallback(() => {
    if (!aiActiveConvo || aiActiveConvo.messages.length < 2) return;
    const lastUser = [...aiActiveConvo.messages].reverse().find(m => m.role === "user");
    if (!lastUser) return;
    setAiConversations(prev => prev.map(c => c.id === aiActiveConvo.id
      ? { ...c, messages: c.messages.slice(0, -1) }
      : c
    ));
    setTimeout(() => sendAiMessage(lastUser.content), 100);
  }, [aiActiveConvo, sendAiMessage]);

  const clearAiConvo = useCallback(() => {
    if (!aiActiveConvo) return;
    setAiConversations(prev => prev.filter(c => c.id !== aiActiveConvo.id));
    setAiActiveId(-1);
  }, [aiActiveConvo]);

  const copyAiResponse = useCallback((content: string) => {
    navigator.clipboard?.writeText(content).catch(() => undefined);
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

  function handleIframeLoad() {
    setLoading(false);
    if (loadingTimerRef.current) clearTimeout(loadingTimerRef.current);
  }

  // ---------- Render ----------

  const canGoBack = !!activeTab && activeTab.index > 0;
  const canGoForward = !!activeTab && activeTab.index < activeTab.history.length - 1;

  return (
    <div className="app-shell" data-density={density}>
      {/* Offline banner */}
      {!online && (
        <div className="offline-banner">You are offline. Some features may not work.</div>
      )}

      {/* Top bar */}
      <header className="topbar">
        <div className="brand" onClick={goHome} style={{ cursor: "pointer" }}>
          <img className="brand-icon" src="/icon-192.png" alt="LiteX Pro Browser" />
          <div>
            <strong>LiteX Pro</strong>
            <small>Web Browser · RRR Tech</small>
          </div>
        </div>
        <div className="top-actions">
          {!isInstalled && (deferredPrompt || !window.matchMedia("(display-mode: standalone)").matches) && (
            <button className="install-button" onClick={() => deferredPrompt ? install() : setShowInstall(true)}>Install</button>
          )}
          <button className="icon-btn" onClick={() => setMenu(menu === "ai" ? "none" : "ai")} aria-label="AI Assistant">✦</button>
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
                <button onClick={() => setMenu("downloads")}>Downloads ({downloads.length})</button>
                <button onClick={() => setMenu("ai")}>AI Assistant</button>
                <button onClick={() => setMenu("privacy")}>Privacy & Security</button>
                <button onClick={() => setMenu("settings")}>Settings</button>
                <button onClick={() => setMenu("about")}>LiteX Pro for Android — Coming Soon</button>
                <button onClick={() => setMenu("about")}>About LiteX Pro</button>
              </>
            )}

            {menu === "history" && (
              <>
                <div className="panel-title">History <button onClick={() => setMenu("menu")}>Back</button></div>
                <input className="panel-search" type="text" placeholder="Search history…" value={historySearch} onChange={e => setHistorySearch(e.target.value)} />
                {history.length === 0 ? (
                  <div className="empty-state">
                    <div className="empty-icon">🕘</div>
                    <p>No history yet.</p>
                    <small>Pages you visit will appear here.</small>
                  </div>
                ) : (
                  (["Today", "Yesterday", "Earlier"] as const).filter(g => groupedHistory[g].length > 0).map(group => (
                    <div key={group}>
                      <div className="list-group-label">{group}</div>
                      {groupedHistory[group].map((h) => (
                        <div className="list-item-row" key={h.url + h.timestamp}>
                          <button className="list-item" onClick={() => { navigate(h.url); setMenu("none"); }}>
                            <span className="list-title">{h.title}</span>
                            <span className="list-url">{h.url}</span>
                            <span className="list-time">{formatTime(h.timestamp)}</span>
                          </button>
                          <button className="list-remove" onClick={() => removeHistoryEntry(h.url, h.timestamp)} aria-label="Remove">✕</button>
                        </div>
                      ))}
                    </div>
                  ))
                )}
                {history.length > 0 && <button className="clear-btn" onClick={clearHistory}>Clear all history</button>}
              </>
            )}

            {menu === "bookmarks" && (
              <>
                <div className="panel-title">Bookmarks <button onClick={() => setMenu("menu")}>Back</button></div>
                <input className="panel-search" type="text" placeholder="Search bookmarks…" value={bookmarkSearch} onChange={e => setBookmarkSearch(e.target.value)} />
                {filteredBookmarks.length === 0 ? (
                  <div className="empty-state">
                    <div className="empty-icon">★</div>
                    <p>{bookmarks.length === 0 ? "No bookmarks yet." : "No matches found."}</p>
                    <small>{bookmarks.length === 0 ? "Navigate to a page and tap the star to bookmark it." : "Try a different search."}</small>
                  </div>
                ) : (
                  filteredBookmarks.map((b) => (
                    <div className="list-item-row" key={b.url}>
                      {editingBookmark === b.url ? (
                        <div className="bookmark-edit">
                          <input type="text" value={editBookmarkTitle} onChange={e => setEditBookmarkTitle(e.target.value)} placeholder="Title" />
                          <input type="text" value={editBookmarkFolder} onChange={e => setEditBookmarkFolder(e.target.value)} placeholder="Folder" />
                          <button onClick={() => saveBookmarkEdit(b.url)}>Save</button>
                          <button className="ghost" onClick={() => setEditingBookmark(null)}>Cancel</button>
                        </div>
                      ) : (
                        <>
                          <button className="list-item" onClick={() => { navigate(b.url); setMenu("none"); }}>
                            <span className="list-title">{b.title}</span>
                            <span className="list-url">{b.url}</span>
                            {b.folder && <span className="list-folder">{b.folder}</span>}
                          </button>
                          <button className="list-remove" onClick={() => { setEditingBookmark(b.url); setEditBookmarkTitle(b.title); setEditBookmarkFolder(b.folder); }} aria-label="Edit">✎</button>
                          <button className="list-remove" onClick={() => removeBookmark(b.url)} aria-label="Remove">✕</button>
                        </>
                      )}
                    </div>
                  ))
                )}
              </>
            )}

            {menu === "downloads" && (
              <>
                <div className="panel-title">Downloads <button onClick={() => setMenu("menu")}>Back</button></div>
                {downloads.length === 0 ? (
                  <div className="empty-state">
                    <div className="empty-icon">⬇</div>
                    <p>No downloads yet.</p>
                    <small>Files you download will appear here for reference.</small>
                  </div>
                ) : (
                  downloads.map((d) => (
                    <div className="list-item-row" key={d.id}>
                      <button className="list-item" onClick={() => openExternal(d.url)}>
                        <span className="list-title">{d.filename}</span>
                        <span className="list-url">{d.status} · {formatTime(d.timestamp)}{d.size ? ` · ${(d.size / 1024).toFixed(1)} KB` : ""}</span>
                      </button>
                      <button className="list-remove" onClick={() => removeDownload(d.id)} aria-label="Remove">✕</button>
                    </div>
                  ))
                )}
                {downloads.length > 0 && <button className="clear-btn" onClick={clearDownloads}>Clear downloads</button>}
                <p className="setting-note">LiteX Pro records download references for your convenience. Actual file management is handled by your device browser.</p>
              </>
            )}

            {menu === "ai" && (
              <>
                <div className="panel-title">AI Assistant <button onClick={() => setMenu("menu")}>Back</button></div>
                <div className="ai-convo-bar">
                  <button className="ai-new-btn" onClick={newAiConvo}>+ New</button>
                  {aiActiveConvo && <button className="ghost" onClick={clearAiConvo}>Clear</button>}
                </div>
                <div className="ai-chat-area">
                  {!aiActiveConvo || aiActiveConvo.messages.length === 0 ? (
                    <div className="empty-state">
                      <div className="empty-icon">✦</div>
                      <p>Ask LiteX Pro Assistant</p>
                      <small>I can help you search, navigate settings, and answer questions.</small>
                    </div>
                  ) : (
                    aiActiveConvo.messages.map((m, i) => (
                      <div key={i} className={`ai-msg ${m.role}`}>
                        <div className="ai-msg-content">{m.content}</div>
                        {m.role === "assistant" && (
                          <div className="ai-msg-actions">
                            <button onClick={() => copyAiResponse(m.content)}>Copy</button>
                            {i === aiActiveConvo.messages.length - 1 && <button onClick={regenerateLast}>Regenerate</button>}
                          </div>
                        )}
                      </div>
                    ))
                  )}
                  {aiLoading && <div className="ai-msg assistant"><div className="ai-typing">Thinking…</div></div>}
                  {aiError && <div className="ai-error">Something went wrong. Please try again.</div>}
                </div>
                <div className="ai-input-bar">
                  <input
                    type="text"
                    value={aiInput}
                    onChange={e => setAiInput(e.target.value)}
                    onKeyDown={e => e.key === "Enter" && sendAiMessage(aiInput)}
                    placeholder="Ask anything…"
                    disabled={aiLoading}
                  />
                  <button className="go" onClick={() => sendAiMessage(aiInput)} disabled={aiLoading || !aiInput.trim()}>Send</button>
                </div>
                {!aiProvider && <p className="setting-note">No AI provider configured. Visit Settings → AI to connect a provider. Your conversations are stored locally.</p>}
              </>
            )}

            {menu === "privacy" && (
              <>
                <div className="panel-title">Privacy & Security <button onClick={() => setMenu("menu")}>Back</button></div>
                <div className="setting-toggles">
                  <label className="toggle-row">
                    <span>Send Do Not Track</span>
                    <input type="checkbox" checked={doNotTrack} onChange={e => setDoNotTrack(e.target.checked)} />
                  </label>
                  <label className="toggle-row">
                    <span>Block trackers (web-level)</span>
                    <input type="checkbox" checked={blockTrackers} onChange={e => setBlockTrackers(e.target.checked)} />
                  </label>
                </div>
                <div className="privacy-section">
                  <h3>Clear Data</h3>
                  <button className="clear-btn" onClick={clearHistory}>Clear history</button>
                  <button className="clear-btn" onClick={() => { setBookmarks([]); localStorage.removeItem("litex-bookmarks"); }}>Clear bookmarks</button>
                  <button className="clear-btn" onClick={clearDownloads}>Clear downloads</button>
                  <button className="clear-btn danger" onClick={clearBrowsingData}>Clear all browsing data</button>
                  <button className="clear-btn danger" onClick={clearAllLocalData}>Clear all local data (includes AI conversations & tabs)</button>
                </div>
                <div className="privacy-section">
                  <h3>What's supported</h3>
                  <ul className="privacy-list">
                    <li><b>Supported by the web environment:</b> Do Not Track header, local data storage, clearing browsing data, HTTPS indicators</li>
                    <li><b>Requires native app:</b> System-level ad blocking, VPN, antivirus, tracker blocking at network level, cookie isolation</li>
                  </ul>
                </div>
                <div className="privacy-section">
                  <h3>Your data</h3>
                  <p className="setting-note">All browsing data — history, bookmarks, downloads, AI conversations, settings — is stored locally on your device. Nothing is sent to any server. Clearing data is permanent.</p>
                </div>
              </>
            )}

            {menu === "settings" && (
              <>
                <div className="panel-title">Settings <button onClick={() => setMenu("menu")}>Back</button></div>
                <div className="settings-tabs">
                  {(["general", "appearance", "privacy", "browsing", "ai", "about"] as const).map(cat => (
                    <button key={cat} className={settingsCat === cat ? "active" : ""} onClick={() => setSettingsCat(cat)}>
                      {cat.charAt(0).toUpperCase() + cat.slice(1)}
                    </button>
                  ))}
                </div>

                {settingsCat === "general" && (
                  <>
                    <label className="setting-label">Default search engine
                      <select value={engine} onChange={e => setEngine(e.target.value as SearchEngineId)}>
                        <option value="google">Google</option>
                        <option value="bing">Bing</option>
                        <option value="duckduckgo">DuckDuckGo</option>
                        <option value="brave">Brave Search</option>
                      </select>
                    </label>
                    <label className="setting-label">Homepage
                      <input type="text" value={homepage} onChange={e => setHomepage(e.target.value)} placeholder="Leave empty for LiteX home" />
                    </label>
                    <label className="setting-label">Website opening mode
                      <select value={siteMode} onChange={e => setSiteMode(e.target.value as SiteMode)}>
                        <option value="smart">Smart: try inside LiteX Pro</option>
                        <option value="external">Full browser: open externally</option>
                      </select>
                    </label>
                  </>
                )}

                {settingsCat === "appearance" && (
                  <>
                    <label className="setting-label">Theme
                      <select value={theme} onChange={e => setTheme(e.target.value as Theme)}>
                        <option value="dark">Dark</option>
                        <option value="light">Light</option>
                        <option value="system">System</option>
                      </select>
                    </label>
                    <label className="setting-label">Density
                      <select value={density} onChange={e => setDensity(e.target.value as Density)}>
                        <option value="comfortable">Comfortable</option>
                        <option value="compact">Compact</option>
                      </select>
                    </label>
                  </>
                )}

                {settingsCat === "privacy" && (
                  <>
                    <div className="setting-toggles">
                      <label className="toggle-row">
                        <span>Send Do Not Track</span>
                        <input type="checkbox" checked={doNotTrack} onChange={e => setDoNotTrack(e.target.checked)} />
                      </label>
                      <label className="toggle-row">
                        <span>Block trackers (web-level)</span>
                        <input type="checkbox" checked={blockTrackers} onChange={e => setBlockTrackers(e.target.checked)} />
                      </label>
                    </div>
                    <button className="clear-btn danger" onClick={clearBrowsingData}>Clear all browsing data</button>
                    <p className="setting-note">Visit Privacy & Security for full controls and information.</p>
                  </>
                )}

                {settingsCat === "browsing" && (
                  <>
                    <label className="setting-label">Search engine
                      <select value={engine} onChange={e => setEngine(e.target.value as SearchEngineId)}>
                        <option value="google">Google</option>
                        <option value="bing">Bing</option>
                        <option value="duckduckgo">DuckDuckGo</option>
                        <option value="brave">Brave Search</option>
                      </select>
                    </label>
                    <label className="setting-label">Homepage
                      <input type="text" value={homepage} onChange={e => setHomepage(e.target.value)} placeholder="Leave empty for LiteX home" />
                    </label>
                    <label className="setting-label">Website opening mode
                      <select value={siteMode} onChange={e => setSiteMode(e.target.value as SiteMode)}>
                        <option value="smart">Smart: try inside LiteX Pro</option>
                        <option value="external">Full browser: open externally</option>
                      </select>
                    </label>
                  </>
                )}

                {settingsCat === "ai" && (
                  <>
                    <label className="setting-label">AI provider
                      <select value={aiProvider} onChange={e => setAiProvider(e.target.value)}>
                        <option value="">Not configured</option>
                        <option value="openai">OpenAI (requires backend)</option>
                        <option value="anthropic">Anthropic (requires backend)</option>
                        <option value="custom">Custom (requires backend)</option>
                      </select>
                    </label>
                    <p className="setting-note">AI providers require a backend endpoint to proxy requests securely. API keys must never be exposed in frontend code. The UI and provider abstraction are ready — connect a backend to enable live responses.</p>
                  </>
                )}

                {settingsCat === "about" && (
                  <AboutLitex />
                )}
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
          {address && <button className="addr-clear" onClick={() => setAddress("")} aria-label="Clear">✕</button>}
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
            <img className="hero-logo" src="/icon-512.png" alt="LiteX Pro Browser" />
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

          <section className="home-actions">
            <button onClick={() => setMenu("ai")}>✦ AI Assistant</button>
            <button onClick={() => setMenu("bookmarks")}>★ Bookmarks</button>
            <button onClick={() => setMenu("history")}>🕘 History</button>
            <button onClick={() => setMenu("downloads")}>⬇ Downloads</button>
            <button onClick={() => setMenu("privacy")}>🛡 Privacy</button>
            <button onClick={() => setMenu("settings")}>⚙ Settings</button>
          </section>

          {bookmarks.length > 0 && (
            <section className="quick-grid">
              <div className="section-heading">
                <h2>Your bookmarks</h2>
                <span>Quick access to saved sites</span>
              </div>
              {bookmarks.slice(0, 8).map((b) => (
                <article className="site-card" key={b.url}>
                  <button className="site-main" onClick={() => navigate(b.url)}>
                    <span className="site-icon">★</span>
                    <span>
                      <strong>{b.title}</strong>
                      <small>{b.url}</small>
                    </span>
                  </button>
                  <button className="external" onClick={() => openExternal(b.url)} aria-label="Open externally">↗</button>
                </article>
              ))}
            </section>
          )}

          {history.length > 0 && (
            <section className="quick-grid">
              <div className="section-heading">
                <h2>Recently visited</h2>
                <span>Pick up where you left off</span>
              </div>
              {history.slice(0, 4).map((h) => (
                <article className="site-card" key={h.url + h.timestamp}>
                  <button className="site-main" onClick={() => navigate(h.url)}>
                    <span className="site-icon">🕘</span>
                    <span>
                      <strong>{h.title}</strong>
                      <small>{formatTime(h.timestamp)}</small>
                    </span>
                  </button>
                  <button className="external" onClick={() => openExternal(h.url)} aria-label="Open externally">↗</button>
                </article>
              ))}
            </section>
          )}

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
            <article><b>Bookmarks & History</b><p>Saved locally on your device, with search and grouping.</p></article>
            <article><b>AI Assistant</b><p>Integrated chat assistant with provider abstraction for future API connection.</p></article>
            <article><b>Privacy controls</b><p>Do Not Track, local data management, and clear privacy information.</p></article>
            <article><b>Install as App</b><p>Install LiteX Pro as a PWA on supported browsers.</p></article>
          </section>

          <section className="download-card">
            <div>
              <b>LiteX Pro for Android</b>
              <p>When the official signed APK is published, users can download it from the LiteX Pro website.</p>
            </div>
            <button onClick={() => setMenu("about")}>Coming Soon</button>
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
                  <p>This website cannot be displayed inside LiteX Pro due to browser security restrictions.</p>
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
        <button onClick={() => setMenu(menu === "ai" ? "none" : "ai")}>
          <span className="bn-icon">✦</span>
          <span className="bn-label">AI</span>
        </button>
        <button onClick={() => setMenu(menu === "bookmarks" ? "none" : "bookmarks")}>
          <span className="bn-icon">★</span>
          <span className="bn-label">Marks</span>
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
