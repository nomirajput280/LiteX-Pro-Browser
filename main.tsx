import { useEffect, useMemo, useState, useCallback, useRef } from "react";
import { createRoot } from "react-dom/client";
import { AboutLitex } from "./about";
import "./style.css";

// ---------- Types ----------

type SearchEngineId = "google" | "bing" | "duckduckgo" | "brave";
type Tab = { id: number; title: string; history: string[]; index: number };
type Bookmark = { title: string; url: string };
type HistoryEntry = { url: string; title: string; timestamp: number };
type DownloadEntry = { id: number; filename: string; url: string; size: number; timestamp: number; status: "completed" | "failed" };
type Theme = "dark" | "light";
type SiteMode = "smart" | "external";
type PanelName = "none" | "history" | "bookmarks" | "downloads" | "ai" | "privacy" | "settings" | "menu" | "about" | "android";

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

function dayLabel(ts: number): string {
  const d = new Date(ts);
  const today = new Date(); today.setHours(0, 0, 0, 0);
  const yesterday = new Date(today); yesterday.setDate(yesterday.getDate() - 1);
  const entryDay = new Date(d); entryDay.setHours(0, 0, 0, 0);
  if (entryDay.getTime() === today.getTime()) return "Today";
  if (entryDay.getTime() === yesterday.getTime()) return "Yesterday";
  return "Earlier";
}

function formatBytes(bytes: number): string {
  if (!bytes) return "—";
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1048576) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / 1048576).toFixed(1)} MB`;
}

// ---------- AI Provider Abstraction ----------

interface AIProvider {
  name: string;
  generateResponse(prompt: string): Promise<string>;
}

class LocalEchoProvider implements AIProvider {
  name = "Local Echo (no API configured)";
  async generateResponse(prompt: string): Promise<string> {
    await new Promise(r => setTimeout(r, 600));
    return `This is a placeholder response. No AI API is currently configured.\n\nYou asked: "${prompt}"\n\nTo enable real AI responses, connect an AI provider in Settings → AI. The UI, conversation history, and provider abstraction are all ready — only the backend API call needs to be wired up.`;
  }
}

const aiProvider: AIProvider = new LocalEchoProvider();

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
  const [homepage, setHomepage] = useState<string>(() => safeRead("litex-homepage", ""));
  const [doNotTrack, setDoNotTrack] = useState<boolean>(() => safeRead("litex-dnt", true));
  const [menu, setMenu] = useState<PanelName>("none");
  const [deferredPrompt, setDeferredPrompt] = useState<any>(null);
  const [showInstall, setShowInstall] = useState(false);
  const [isInstalled, setIsInstalled] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const [showTabsList, setShowTabsList] = useState(false);
  const [loading, setLoading] = useState(false);
  const [iframeTimedOut, setIframeTimedOut] = useState(false);
  const [bookmarkSearch, setBookmarkSearch] = useState("");
  const [editingBookmark, setEditingBookmark] = useState<string | null>(null);
  const [editBookmarkTitle, setEditBookmarkTitle] = useState("");
  const [historySearch, setHistorySearch] = useState("");
  const [aiMessages, setAiMessages] = useState<{ role: "user" | "assistant"; content: string }[]>(() => safeRead("litex-ai-messages", []));
  const [aiInput, setAiInput] = useState("");
  const [aiLoading, setAiLoading] = useState(false);
  const [aiError, setAiError] = useState(false);
  const addressRef = useRef<HTMLInputElement>(null);
  const loadingTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const activeTab = useMemo(() => tabs.find(t => t.id === activeId) || tabs[0], [tabs, activeId]);
  const activeUrl = activeTab?.history[activeTab.index] || "";
  const isBookmarked = !!activeUrl && bookmarks.some(b => b.url === activeUrl);
  const isOnHome = !activeUrl;

  const filteredBookmarks = useMemo(() => {
    if (!bookmarkSearch.trim()) return bookmarks;
    const q = bookmarkSearch.toLowerCase();
    return bookmarks.filter(b => b.title.toLowerCase().includes(q) || b.url.toLowerCase().includes(q));
  }, [bookmarks, bookmarkSearch]);

  const groupedHistory = useMemo(() => {
    const filtered = historySearch.trim()
      ? history.filter(h => h.title.toLowerCase().includes(historySearch.toLowerCase()) || h.url.toLowerCase().includes(historySearch.toLowerCase()))
      : history;
    const groups: Record<string, HistoryEntry[]> = {};
    for (const h of filtered) {
      const label = dayLabel(h.timestamp);
      if (!groups[label]) groups[label] = [];
      groups[label].push(h);
    }
    return groups;
  }, [history, historySearch]);

  // ---------- Persistence ----------

  useEffect(() => {
    const tabsToSave = tabs.map(t => ({ id: t.id, title: t.title, history: t.history, index: t.index }));
    localStorage.setItem("litex-tabs", JSON.stringify(tabsToSave));
  }, [tabs]);
  useEffect(() => { localStorage.setItem("litex-active-tab", JSON.stringify(activeId)); }, [activeId]);
  useEffect(() => { localStorage.setItem("litex-history", JSON.stringify(history.slice(0, 200))); }, [history]);
  useEffect(() => { localStorage.setItem("litex-bookmarks", JSON.stringify(bookmarks)); }, [bookmarks]);
  useEffect(() => { localStorage.setItem("litex-downloads", JSON.stringify(downloads)); }, [downloads]);
  useEffect(() => { localStorage.setItem("litex-engine", JSON.stringify(engine)); }, [engine]);
  useEffect(() => { localStorage.setItem("litex-mode", JSON.stringify(siteMode)); }, [siteMode]);
  useEffect(() => { localStorage.setItem("litex-theme", JSON.stringify(theme)); }, [theme]);
  useEffect(() => { localStorage.setItem("litex-homepage", JSON.stringify(homepage)); }, [homepage]);
  useEffect(() => { localStorage.setItem("litex-dnt", JSON.stringify(doNotTrack)); }, [doNotTrack]);
  useEffect(() => { localStorage.setItem("litex-ai-messages", JSON.stringify(aiMessages.slice(0, 100))); }, [aiMessages]);

  useEffect(() => { document.documentElement.setAttribute("data-theme", theme); }, [theme]);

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

  const reload = useCallback(() => { if (activeUrl) setReloadKey(k => k + 1); }, [activeUrl]);
  const stopLoading = useCallback(() => { setLoading(false); if (loadingTimerRef.current) clearTimeout(loadingTimerRef.current); }, []);

  const goHome = useCallback(() => {
    if (homepage.trim()) { navigate(homepage); }
    else {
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

  const switchTab = useCallback((id: number) => { setActiveId(id); setShowTabsList(false); }, []);

  // ---------- Bookmarks ----------

  const toggleBookmark = useCallback(() => {
    if (!activeUrl) return;
    setBookmarks(prev => isBookmarked ? prev.filter(b => b.url !== activeUrl) : [{ title: activeTab.title, url: activeUrl }, ...prev]);
  }, [activeUrl, isBookmarked, activeTab]);

  const removeBookmark = useCallback((url: string) => { setBookmarks(prev => prev.filter(b => b.url !== url)); }, []);

  const saveBookmarkEdit = useCallback((url: string) => {
    setBookmarks(prev => prev.map(b => b.url === url ? { ...b, title: editBookmarkTitle.trim() || b.title } : b));
    setEditingBookmark(null);
  }, []);

  // ---------- History ----------

  const removeHistoryEntry = useCallback((url: string) => { setHistory(prev => prev.filter(h => h.url !== url)); }, []);
  const clearHistory = useCallback(() => { setHistory([]); localStorage.removeItem("litex-history"); }, []);

  const clearBrowsingData = useCallback(() => {
    setHistory([]); setBookmarks([]); setDownloads([]);
    localStorage.removeItem("litex-history");
    localStorage.removeItem("litex-bookmarks");
    localStorage.removeItem("litex-downloads");
  }, []);

  // ---------- Downloads ----------

  const removeDownload = useCallback((id: number) => { setDownloads(prev => prev.filter(d => d.id !== id)); }, []);
  const clearDownloads = useCallback(() => { setDownloads([]); localStorage.removeItem("litex-downloads"); }, []);

  // ---------- AI ----------

  const sendAiMessage = useCallback(async () => {
    const prompt = aiInput.trim();
    if (!prompt || aiLoading) return;
    setAiInput("");
    setAiError(false);
    setAiMessages(prev => [...prev, { role: "user", content: prompt }]);
    setAiLoading(true);
    try {
      const response = await aiProvider.generateResponse(prompt);
      setAiMessages(prev => [...prev, { role: "assistant", content: response }]);
    } catch {
      setAiError(true);
      setAiMessages(prev => [...prev, { role: "assistant", content: "Sorry, I couldn't generate a response. Please try again." }]);
    } finally {
      setAiLoading(false);
    }
  }, [aiInput, aiLoading]);

  const clearAiConversation = useCallback(() => { setAiMessages([]); localStorage.removeItem("litex-ai-messages"); }, []);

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

  const canGoBack = !!activeTab && activeTab.index > 0;
  const canGoForward = !!activeTab && activeTab.index < activeTab.history.length - 1;
  const historyGroupKeys = Object.keys(groupedHistory);

  return (
    <div className="app-shell">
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
          <button className="icon-btn" onClick={() => setMenu(menu === "menu" ? "none" : "menu")} aria-label="Menu">☰</button>
        </div>
      </header>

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
                <button onClick={() => setMenu("android")}>LiteX Pro for Android</button>
                <button onClick={() => setMenu("about")}>About LiteX Pro</button>
              </>
            )}

            {menu === "history" && (
              <>
                <div className="panel-title">History <button onClick={() => setMenu("menu")}>Back</button></div>
                <input className="panel-search" type="text" placeholder="Search history…" value={historySearch} onChange={e => setHistorySearch(e.target.value)} />
                {historyGroupKeys.length ? (
                  historyGroupKeys.map(group => (
                    <div key={group} className="history-group">
                      <div className="history-group-label">{group}</div>
                      {groupedHistory[group].map(h => (
                        <div className="list-item-row" key={h.url + h.timestamp}>
                          <button className="list-item" onClick={() => { navigate(h.url); setMenu("none"); }}>
                            <span className="list-title">{h.title}</span>
                            <span className="list-url">{h.url}</span>
                            <span className="list-time">{formatTime(h.timestamp)}</span>
                          </button>
                          <button className="list-remove" onClick={() => removeHistoryEntry(h.url)} aria-label="Remove">✕</button>
                        </div>
                      ))}
                    </div>
                  ))
                ) : (
                  <p className="empty">{historySearch ? "No matching history." : "No history yet."}</p>
                )}
                {history.length > 0 && <button className="clear-btn" onClick={clearHistory}>Clear all history</button>}
              </>
            )}

            {menu === "bookmarks" && (
              <>
                <div className="panel-title">Bookmarks <button onClick={() => setMenu("menu")}>Back</button></div>
                <input className="panel-search" type="text" placeholder="Search bookmarks…" value={bookmarkSearch} onChange={e => setBookmarkSearch(e.target.value)} />
                {filteredBookmarks.length ? (
                  filteredBookmarks.map(b => (
                    <div className="list-item-row" key={b.url}>
                      {editingBookmark === b.url ? (
                        <div className="bookmark-edit">
                          <input type="text" value={editBookmarkTitle} onChange={e => setEditBookmarkTitle(e.target.value)} onKeyDown={e => e.key === "Enter" && saveBookmarkEdit(b.url)} autoFocus />
                          <button className="small-btn" onClick={() => saveBookmarkEdit(b.url)}>Save</button>
                          <button className="small-btn ghost" onClick={() => setEditingBookmark(null)}>Cancel</button>
                        </div>
                      ) : (
                        <>
                          <button className="list-item" onClick={() => { navigate(b.url); setMenu("none"); }}>
                            <span className="list-title">{b.title}</span>
                            <span className="list-url">{b.url}</span>
                          </button>
                          <button className="list-remove" onClick={() => { setEditingBookmark(b.url); setEditBookmarkTitle(b.title); }} aria-label="Edit">✎</button>
                          <button className="list-remove" onClick={() => removeBookmark(b.url)} aria-label="Remove">✕</button>
                        </>
                      )}
                    </div>
                  ))
                ) : (
                  <p className="empty">{bookmarkSearch ? "No matching bookmarks." : "No bookmarks yet. Navigate to a page and tap the star to bookmark it."}</p>
                )}
              </>
            )}

            {menu === "downloads" && (
              <>
                <div className="panel-title">Downloads <button onClick={() => setMenu("menu")}>Back</button></div>
                {downloads.length ? (
                  <>
                    {downloads.map(d => (
                      <div className="list-item-row" key={d.id}>
                        <button className="list-item" onClick={() => openExternal(d.url)}>
                          <span className="list-title">{d.filename}</span>
                          <span className="list-url">{formatBytes(d.size)} · {formatTime(d.timestamp)}</span>
                          <span className="list-time">{d.status}</span>
                        </button>
                        <button className="list-remove" onClick={() => removeDownload(d.id)} aria-label="Remove">✕</button>
                      </div>
                    ))}
                    <button className="clear-btn" onClick={clearDownloads}>Clear all downloads</button>
                  </>
                ) : (
                  <p className="empty">No downloads tracked. Files you download through links will appear here when the browser exposes download metadata.</p>
                )}
                <p className="setting-note">Downloads are tracked when the browser provides download metadata. Some downloads may open directly in your device browser depending on the site and browser settings.</p>
              </>
            )}

            {menu === "ai" && (
              <>
                <div className="panel-title">AI Assistant <button onClick={() => setMenu("menu")}>Back</button></div>
                <div className="ai-provider-badge">{aiProvider.name}</div>
                <div className="ai-chat">
                  {aiMessages.length === 0 ? (
                    <p className="empty">Ask me anything — I can help with search queries, browser settings, or general questions.</p>
                  ) : (
                    aiMessages.map((m, i) => (
                      <div key={i} className={`ai-msg ${m.role}`}>
                        <div className="ai-msg-content">{m.content}</div>
                        {m.role === "assistant" && !aiLoading && i === aiMessages.length - 1 && (
                          <button className="ai-msg-action" onClick={() => navigator.clipboard?.writeText(m.content)}>Copy</button>
                        )}
                      </div>
                    ))
                  )}
                  {aiLoading && <div className="ai-msg assistant"><div className="ai-msg-content"><div className="loading-spinner small" /> Thinking…</div></div>}
                  {aiError && <p className="empty">Unable to reach the AI provider. Please try again.</p>}
                </div>
                <div className="ai-input-row">
                  <input type="text" placeholder="Ask LiteX AI…" value={aiInput} onChange={e => setAiInput(e.target.value)} onKeyDown={e => e.key === "Enter" && sendAiMessage()} disabled={aiLoading} />
                  <button className="go" onClick={sendAiMessage} disabled={aiLoading || !aiInput.trim()}>Send</button>
                </div>
                {aiMessages.length > 0 && <button className="clear-btn" onClick={clearAiConversation}>Clear conversation</button>}
              </>
            )}

            {menu === "privacy" && (
              <>
                <div className="panel-title">Privacy & Security <button onClick={() => setMenu("menu")}>Back</button></div>
                <label className="toggle-row">
                  <span>Send Do Not Track</span>
                  <input type="checkbox" checked={doNotTrack} onChange={e => setDoNotTrack(e.target.checked)} />
                </label>
                <div className="privacy-section">
                  <b>Clear Data</b>
                  <button className="clear-btn" onClick={clearHistory}>Clear history</button>
                  <button className="clear-btn" onClick={() => setBookmarks([])}>Clear bookmarks</button>
                  <button className="clear-btn" onClick={clearDownloads}>Clear downloads</button>
                  <button className="clear-btn danger" onClick={clearBrowsingData}>Clear all browsing data</button>
                </div>
                <div className="privacy-section">
                  <b>Privacy Information</b>
                  <p className="setting-note">All browsing data — history, bookmarks, downloads, and settings — is stored locally on your device using browser storage. It is never sent to any external server.</p>
                  <p className="setting-note">Do Not Track sends a signal to websites requesting they not track your activity. Not all sites honor this request.</p>
                  <p className="setting-note">System-level ad blocking, VPN, and antivirus protection require the native Android application. The web version cannot provide these capabilities.</p>
                </div>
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
                    <span>Send Do Not Track</span>
                    <input type="checkbox" checked={doNotTrack} onChange={e => setDoNotTrack(e.target.checked)} />
                  </label>
                </div>
                <button className="clear-btn danger" onClick={clearBrowsingData}>Clear all browsing data</button>
                <p className="setting-note">Web security rules prevent some sites from being embedded. External mode opens sites in your device browser. All data is stored locally.</p>
              </>
            )}

            {menu === "android" && (
              <>
                <div className="panel-title">Android <button onClick={() => setMenu("menu")}>Back</button></div>
                <div className="coming-soon-card">
                  <div className="coming-soon-icon">📱</div>
                  <h2>LiteX Pro for Android</h2>
                  <p>The native Android application is currently in development. It will bring full browser-engine capabilities including system-level ad blocking, VPN integration, and native download management.</p>
                  <p className="setting-note">Release date: To be announced. No APK is available for download at this time.</p>
                </div>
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

      <div className="browserbar">
        <button onClick={goHome} aria-label="Home" className="nav-btn" title="Home">⌂</button>
        <button onClick={goBack} disabled={!canGoBack} aria-label="Back" className="nav-btn" title="Back">←</button>
        <button onClick={goForward} disabled={!canGoForward} aria-label="Forward" className="nav-btn" title="Forward">→</button>
        {loading ? (
          <button onClick={stopLoading} aria-label="Stop" className="nav-btn" title="Stop loading">✕</button>
        ) : (
          <button onClick={reload} disabled={!activeUrl} aria-label="Reload" className="nav-btn" title="Reload">↻</button>
        )}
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
          {address && (
            <button className="address-clear" onClick={() => { setAddress(""); addressRef.current?.focus(); }} aria-label="Clear">✕</button>
          )}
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

      {loading && (
        <div className="loading-bar"><div className="loading-bar-fill" /></div>
      )}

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
            <article><b>AI Assistant</b><p>Built-in assistant for search help and browser guidance.</p></article>
            <article><b>Privacy controls</b><p>Do Not Track and local-only data storage.</p></article>
            <article><b>Install as App</b><p>Install LiteX Pro as a PWA on supported browsers.</p></article>
          </section>

          <section className="download-card">
            <div>
              <b>LiteX Pro for Android</b>
              <p>The native Android app is in development. Coming soon with full browser-engine capabilities.</p>
            </div>
            <button onClick={() => setMenu("android")}>Coming Soon</button>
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
              <p>This website cannot be displayed inside LiteX Pro due to browser security restrictions. Open it in your device's full browser for the complete experience.</p>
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
                  <button className="ghost" onClick={reload}>Retry</button>
                </div>
              )}
            </div>
          )}
        </main>
      )}

      <nav className="bottom-nav">
        <button className={isOnHome ? "active" : ""} onClick={goHome}>
          <span className="bn-icon">⌂</span><span className="bn-label">Home</span>
        </button>
        <button onClick={() => setShowTabsList(s => !s)}>
          <span className="bn-icon">▣</span><span className="bn-label">Tabs ({tabs.length})</span>
        </button>
        <button onClick={() => setMenu(menu === "bookmarks" ? "none" : "bookmarks")}>
          <span className="bn-icon">★</span><span className="bn-label">Marks</span>
        </button>
        <button onClick={() => setMenu(menu === "history" ? "none" : "history")}>
          <span className="bn-icon">🕘</span><span className="bn-label">History</span>
        </button>
        <button onClick={() => setMenu(menu === "ai" ? "none" : "ai")}>
          <span className="bn-icon">✦</span><span className="bn-label">AI</span>
        </button>
        <button onClick={() => setMenu(menu === "settings" ? "none" : "settings")}>
          <span className="bn-icon">⚙</span><span className="bn-label">Settings</span>
        </button>
      </nav>

      {showTabsList && (
        <div className="tabs-overlay" onClick={() => setShowTabsList(false)}>
          <div className="tabs-overlay-content" onClick={e => e.stopPropagation()}>
            <div className="tabs-overlay-header">
              <strong>{tabs.length} {tabs.length === 1 ? "Tab" : "Tabs"}</strong>
              <button onClick={() => setShowTabsList(false)}>Close</button>
            </div>
            <div className="tabs-overlay-list">
              {tabs.map(tab => (
                <button key={tab.id} className={`tabs-overlay-item ${tab.id === activeId ? "active" : ""}`} onClick={() => switchTab(tab.id)}>
                  <span className="toi-title">{tab.title}</span>
                  <span className="toi-url">{tab.history[tab.index] || "New Tab"}</span>
                  {tabs.length > 1 && <b onClick={e => { e.stopPropagation(); closeTab(tab.id); }}>×</b>}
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
