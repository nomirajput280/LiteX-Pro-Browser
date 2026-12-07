import SwiftUI
import WebKit

@main
struct NexusApp: App {
    var body: some Scene { WindowGroup { BrowserScreen() } }
}

struct BrowserView: UIViewRepresentable {
    let web: WKWebView
    func makeUIView(context: Context) -> WKWebView { web }
    func updateUIView(_ view: WKWebView, context: Context) {}
}

final class BrowserTab: NSObject, ObservableObject, Identifiable, WKNavigationDelegate, WKUIDelegate {
    let id = UUID()
    let web: WKWebView
    let isPrivate: Bool
    @Published var address = ""
    @Published var title = "New tab"
    @Published var errorMessage: String?
    private var observations: [NSKeyValueObservation] = []

    init(isPrivate: Bool) {
        self.isPrivate = isPrivate
        let config = WKWebViewConfiguration()
        if isPrivate { config.websiteDataStore = .nonPersistent() }
        web = WKWebView(frame: .zero, configuration: config)
        super.init()
        web.navigationDelegate = self
        web.uiDelegate = self
        web.allowsBackForwardNavigationGestures = true
        observations = [
            web.observe(\.url, options: [.new]) { [weak self] view, _ in self?.address = view.url?.absoluteString ?? "" },
            web.observe(\.title, options: [.new]) { [weak self] view, _ in self?.title = view.title ?? "New tab" }
        ]
    }

    func webView(_ view: WKWebView, decidePolicyFor action: WKNavigationAction,
                 decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
        let scheme = action.request.url?.scheme?.lowercased()
        let allowed = scheme == "https" || (action.targetFrame?.isMainFrame == false && ["about", "data", "blob"].contains(scheme ?? ""))
        decisionHandler(allowed ? .allow : .cancel)
    }

    func webView(_ view: WKWebView, createWebViewWith configuration: WKWebViewConfiguration,
                 for action: WKNavigationAction, windowFeatures: WKWindowFeatures) -> WKWebView? {
        if action.targetFrame == nil, action.request.url?.scheme == "https" { view.load(action.request) }
        return nil
    }

    func webView(_ view: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
        if (error as NSError).code != NSURLErrorCancelled { errorMessage = error.localizedDescription }
    }
}

private let engines = [
    ("Google","https://www.google.com/search","q"), ("Bing","https://www.bing.com/search","q"),
    ("DuckDuckGo","https://duckduckgo.com/","q"), ("Brave","https://search.brave.com/search","q"),
    ("Yahoo","https://search.yahoo.com/search","p"), ("Ecosia","https://www.ecosia.org/search","q")
]

struct BrowserScreen: View {
    @State private var tabs = [BrowserTab(isPrivate: false)]
    @State private var selected = 0
    @State private var showTabs = false
    var body: some View {
        VStack(spacing: 0) {
            TabScreen(tab: tabs[selected]).id(tabs[selected].id)
            HStack {
                Button("Back") { tabs[selected].web.goBack() }
                Spacer()
                Button("Forward") { tabs[selected].web.goForward() }
                Spacer()
                Button("Reload") { tabs[selected].web.reload() }
                Spacer()
                Button("Tabs (\(tabs.count))") { showTabs = true }
            }.padding()
        }
        .sheet(isPresented: $showTabs) {
            List {
                ForEach(tabs.indices, id: \.self) { index in
                    Button((tabs[index].isPrivate ? "Private · " : "") + tabs[index].title) {
                        selected = index
                        showTabs = false
                    }
                }
                Button("New tab") { addTab(false) }
                Button("New private tab") { addTab(true) }
                Button("Close current tab", role: .destructive) {
                    var remaining = tabs
                    remaining.remove(at: selected)
                    selected = 0
                    tabs = remaining.isEmpty ? [BrowserTab(isPrivate: false)] : remaining
                    showTabs = false
                }
            }
        }
    }
    func addTab(_ privateMode: Bool) {
        tabs.append(BrowserTab(isPrivate: privateMode))
        selected = tabs.count - 1
        showTabs = false
    }
}

struct TabScreen: View {
    @ObservedObject var tab: BrowserTab
    @State private var entry = ""
    @FocusState private var editing: Bool
    @AppStorage("engine") private var engine = "Google"
    var body: some View {
        VStack(spacing: 6) {
            HStack {
                TextField(tab.isPrivate ? "Private search or address" : "Search or enter address", text: $entry)
                    .textFieldStyle(.roundedBorder).keyboardType(.URL).textInputAutocapitalization(.never)
                    .autocorrectionDisabled().focused($editing).onSubmit { navigate() }
                Menu {
                    Picker("Search engine", selection: $engine) {
                        ForEach(engines.map { $0.0 }, id: \.self) { Text($0).tag($0) }
                    }
                } label: { Image(systemName: "magnifyingglass.circle") }.accessibilityLabel("Search engine")
            }.padding(.horizontal)
            if tab.address.isEmpty {
                Text("Nexus GX Pro").font(.title.bold()).padding(.top)
                ForEach(["Facebook","Instagram","YouTube","TikTok"], id: \.self) { name in
                    Button(name) { if let url = URL(string: "https://www."+name.lowercased()+".com") { tab.web.load(URLRequest(url: url)) } }
                }
            }
            BrowserView(web: tab.web)
        }
        .onAppear { entry = tab.address }
        .onChange(of: tab.address) { value in if !editing { entry = value } }
        .alert("Page could not load", isPresented: Binding(get: { tab.errorMessage != nil }, set: { if !$0 { tab.errorMessage = nil } })) {
            Button("OK") { tab.errorMessage = nil }
        } message: { Text(tab.errorMessage ?? "") }
    }
    func navigate() {
        let value = entry.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !value.isEmpty else { return }
        editing = false
        let typed = value.contains("://") ? value : "https://" + value
        if !value.contains(" "), let url = URL(string: typed), url.scheme == "https", let host = url.host, host.contains(".") {
            tab.web.load(URLRequest(url: url))
        } else {
            let provider = engines.first { $0.0 == engine } ?? engines[0]
            var parts = URLComponents(string: provider.1)
            parts?.queryItems = [URLQueryItem(name: provider.2, value: value)]
            if let url = parts?.url { tab.web.load(URLRequest(url: url)) }
        }
    }
}
