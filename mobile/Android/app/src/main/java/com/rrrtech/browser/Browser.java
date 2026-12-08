package com.rrrtech.browser;

import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.graphics.Bitmap;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.webkit.*;
import android.widget.*;
import androidx.webkit.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

public class Browser extends Activity {
    private final List<WebView> tabs = new ArrayList<>();
    private final Map<WebView,String> profiles = new HashMap<>();
    private static final String RESTORE = "restore_normal_tabs";
    private static final String SESSION = "normal_tabs_v1";
    private final Map<WebView,String> pendingTabs = new HashMap<>();
    private final Map<WebView,String> sessionUrls = new HashMap<>();
    private WebView lastNormal;
    private boolean restoring;
    private final Set<WebView> homeTabs = new HashSet<>();
    private FrameLayout page;
    private Button backButton, forwardButton;
    private EditText address;
    private ProgressBar progress;
    private Button count;
    private WebView active;
    private boolean blockImages;
    private static final String[] ENGINES = {"Google", "Bing", "DuckDuckGo", "Brave", "Yahoo", "Ecosia"};
    private static final String[] SEARCH = {"https://www.google.com/search?q=", "https://www.bing.com/search?q=", "https://duckduckgo.com/?q=", "https://search.brave.com/search?q=", "https://search.yahoo.com/search?p=", "https://www.ecosia.org/search?q="};
    private static final String[] SITES = {"Facebook", "Instagram", "YouTube", "TikTok"};
    private static final String[] URLS = {"https://www.facebook.com", "https://www.instagram.com", "https://www.youtube.com", "https://www.tiktok.com"};
    private int engineIndex(){int i=getPreferences(0).getInt("engine",0);return i>=0&&i<ENGINES.length?i:0;}
    private String engine(){return SEARCH[engineIndex()];}


    public void onCreate(Bundle state) {
        super.onCreate(state);
        blockImages = getPreferences(0).getBoolean("lite", false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff113431);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom()); return i;
        });
        LinearLayout bar = new LinearLayout(this);
        address = new EditText(this);
        address.setSingleLine(); address.setSelectAllOnFocus(true); address.setTextSize(15);
        address.setHint("Search or enter address"); address.setInputType(17);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setOnEditorActionListener((v,id,event)->{navigate(address.getText().toString());return true;});
        bar.addView(address,new LinearLayout.LayoutParams(0,-2,1));
        count = button(bar,"Tabs",this::chooseTab);
        button(bar,"⋮",this::menu).setContentDescription("Browser menu");
        root.addView(bar);
        progress = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        root.addView(progress); page=new FrameLayout(this); root.addView(page,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout navigation = new LinearLayout(this);
        backButton = navButton(navigation, "Back", this::back);
        navButton(navigation, "Home", () -> { homeTabs.add(active); show(active); });
        forwardButton = navButton(navigation, "Forward", this::forward);
        navButton(navigation, "New tab", () -> open(false, null));
        root.addView(navigation);
        root.setFocusableInTouchMode(true);
        root.requestFocus();
        setContentView(root);
        if (supportsProfiles()) {
            ProfileStore store=ProfileStore.getInstance();
            for(String name:store.getAllProfileNames()) if(name.startsWith("rrr-private-")) store.deleteProfile(name);
        }
        String first=getIntent().getDataString();
        boolean external = https(first);
        restoreSession(external ? TabSession.MAX_TABS - 1 : TabSession.MAX_TABS);
        if (external || tabs.isEmpty()) open(false, external ? first : null);
    }
    private boolean supportsProfiles(){return WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE);}
    private Button button(LinearLayout row,String name,Runnable action){
        Button b=new Button(this); b.setText(name); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setOnClickListener(v->action.run()); row.addView(b); return b;
    }
    private Button navButton(LinearLayout row, String label, Runnable action) {
        Button b = button(row, label, action);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, dp(48), 1));
        b.setTextSize(12);
        b.setAllCaps(false);
        return b;
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private TextView homeText(String value, int size, int color) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setGravity(Gravity.CENTER);
        text.setPadding(dp(8), dp(6), dp(8), dp(6));
        return text;
    }
    private View homeView() {
        final boolean privateMode = profiles.containsKey(active);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xff0b2423);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(20), dp(36), dp(20), dp(24));
        scroll.addView(body);
        body.addView(homeText(privateMode ? "NEXUS GX PRO · PRIVATE" : "NEXUS GX PRO", 30, 0xffe8fff6));
        if (privateMode) body.addView(homeText("Private tabs do not save browsing history on this device.", 15, 0xffa3d6ca));
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        search.setImeOptions(EditorInfo.IME_ACTION_GO);
        search.setHint("Search or enter an HTTPS address");
        search.setTextColor(0xffe8fff6);
        search.setHintTextColor(0xffa3d6ca);
        body.addView(search, new LinearLayout.LayoutParams(-1, dp(56)));
        search.setOnEditorActionListener((v, id, event) -> { navigate(search.getText().toString()); return true; });
        Button go = button(body, "Search", () -> navigate(search.getText().toString()));
        go.setAllCaps(false);
        go.setMinHeight(dp(48));
        button(body, "Search engine: " + ENGINES[engineIndex()], this::chooseEngine).setAllCaps(false);
        if (!privateMode) {
            body.addView(homeText("Quick links", 16, 0xffa3d6ca));
            for (int i = 0; i < SITES.length; i += 2) {
                LinearLayout row = new LinearLayout(this);
                body.addView(row, new LinearLayout.LayoutParams(-1, -2));
                for (int j = i; j < Math.min(i + 2, SITES.length); j++) {
                    final int index = j;
                    navButton(row, SITES[index], () -> navigate(URLS[index]));
                }
            }
            LinearLayout tools = new LinearLayout(this);
            body.addView(tools, new LinearLayout.LayoutParams(-1, -2));
            navButton(tools, "Bookmarks", () -> library("bookmarks"));
            navButton(tools, "History", () -> library("history"));
            navButton(tools, "Downloads", this::downloads);
        }
        return scroll;
    }
    private boolean https(String s){if(s==null)return false; Uri u=Uri.parse(s); return "https".equalsIgnoreCase(u.getScheme()) && u.getHost()!=null;}
    private void navigate(String s){
        s=s.trim(); if(s.isEmpty())return;
        if(!https(s)) s=s.matches("[A-Za-z0-9.-]+\\.[A-Za-z]{2,}([/:?#][^ ]*)?")?"https://"+s:engine()+Uri.encode(s);
        if(active==null)return;
        if (!profiles.containsKey(active)) sessionUrls.put(active, s);
        if(homeTabs.remove(active))show(active);
        active.loadUrl(s);
        saveSession();
        active.requestFocus();
        android.view.inputmethod.InputMethodManager keyboard=getSystemService(android.view.inputmethod.InputMethodManager.class);
        if(keyboard!=null)keyboard.hideSoftInputFromWindow(address.getWindowToken(),0);
    }
    private void open(boolean privateMode,String url){
        if(tabs.size()>=TabSession.MAX_TABS){message("Close a tab first (16 open).");return;}
        if(privateMode&&!supportsProfiles()){message("Update Android System WebView to enable isolated private tabs.");return;}
        WebView w=new WebView(this);
        if(privateMode){
            String profile="rrr-private-"+UUID.randomUUID();
            WebViewCompat.setProfile(w,profile);profiles.put(w,profile);
        }
        WebSettings settings=w.getSettings();
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setSafeBrowsingEnabled(true);
        settings.setBuiltInZoomControls(true);settings.setDisplayZoomControls(false);settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);settings.setBlockNetworkImage(blockImages);
        w.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !https(r.getUrl().toString());}
            public void onPageStarted(WebView v,String url,Bitmap icon){
                if(v==active&&!homeTabs.contains(v))address.setText(url);
            }
            public void onPageFinished(WebView v,String url){
                if(v==active&&!homeTabs.contains(v))address.setText(url);
                if(v==active)updateNavigation();
                if(tabs.contains(v)&&!profiles.containsKey(v)&&https(url)) {
                    sessionUrls.put(v, url);
                    remember("history",url);
                    saveSession();
                }
            }
        });
        w.setWebChromeClient(new WebChromeClient(){
            public void onProgressChanged(WebView v,int n){if(v==active&&!homeTabs.contains(v)){progress.setProgress(n);progress.setVisibility(n==100?View.INVISIBLE:View.VISIBLE);}}
        });
        w.setDownloadListener((link,ua,disposition,mime,bytes)->{
            if(!https(link)){message("Only HTTPS file downloads are supported.");return;}
            String name=URLUtil.guessFileName(link,disposition,mime).replaceAll("[^\\p{L}\\p{N}._ -]","_");
            new AlertDialog.Builder(this).setTitle("Save download?").setMessage(name+"\n"+Uri.parse(link).getHost()+"\nSaved files remain in Downloads.")
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,i)->{
                try{
                    DownloadManager.Request req=new DownloadManager.Request(Uri.parse(link));
                    req.setTitle(name);req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,name);
                    req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    ((DownloadManager)getSystemService(DOWNLOAD_SERVICE)).enqueue(req);
                }catch(RuntimeException e){message("Download could not be started.");}
            }).show();
        });
        tabs.add(w);
        if (url == null) homeTabs.add(w);
        else {
            pendingTabs.put(w, url);
            if (!privateMode) sessionUrls.put(w, url);
        }
        if (!restoring) show(w);
    }
    private void show(WebView w){
        if(active!=null)active.onPause();
        page.removeAllViews();
        active=w;
        if (!profiles.containsKey(w)) lastNormal=w;
        boolean home=homeTabs.contains(w);
        if(home)page.addView(homeView());else{page.addView(w);w.onResume();}
        count.setText((profiles.containsKey(w)?"P ":"")+tabs.size());
        address.setText(home?"":w.getUrl());
        progress.setProgress(w.getProgress());
        progress.setVisibility(home||w.getProgress()==100?View.INVISIBLE:View.VISIBLE);
        String pending = pendingTabs.remove(w);
        if (!home && pending != null) w.loadUrl(pending);
        updateNavigation();
        saveSession();
    }
    private void close(WebView w){
        pendingTabs.remove(w);
        sessionUrls.remove(w);
        if (lastNormal==w) lastNormal=null;
        homeTabs.remove(w);tabs.remove(w);if(w==active){page.removeAllViews();active=null;}w.stopLoading();w.destroy();
        String profile=profiles.remove(w);if(profile!=null)ProfileStore.getInstance().deleteProfile(profile);
    }
    private void restoreSession(int limit) {
        if (!getPreferences(0).getBoolean(RESTORE, false)) return;
        restoring = true;
        try {
            JSONObject saved = new JSONObject(getPreferences(0).getString(SESSION, "{}"));
            JSONArray urls = saved.optJSONArray("tabs");
            if (urls == null) return;
            for (int i = 0; i < Math.min(urls.length(), limit); i++) {
                String url = TabSession.restorableUrl(urls.optString(i, ""));
                open(false, url.isEmpty() ? null : url);
            }
            if (!tabs.isEmpty()) show(tabs.get(TabSession.boundedSelection(saved.optInt("selected", 0), tabs.size())));
        } catch (org.json.JSONException ignored) {
            // Invalid data should not block startup.
        } finally {
            restoring = false;
        }
    }
    private void saveSession() {
        if (restoring || !getPreferences(0).getBoolean(RESTORE, false)) return;
        List<TabSession.Entry> entries = new ArrayList<>();
        for (WebView tab : tabs) {
            boolean privateTab = profiles.containsKey(tab);
            entries.add(new TabSession.Entry(privateTab,
                    privateTab || homeTabs.contains(tab) ? null : sessionUrls.get(tab)));
        }
        TabSession snapshot = TabSession.snapshot(entries, tabs.indexOf(active), tabs.indexOf(lastNormal));
        try {
            JSONObject data = new JSONObject();
            data.put("tabs", new JSONArray(snapshot.urls));
            data.put("selected", snapshot.selected);
            getPreferences(0).edit().putString(SESSION, data.toString()).apply();
        } catch (org.json.JSONException ignored) {
            // All persisted values are bounded strings and an integer.
        }
    }
    private void toggleSessionRestore() {
        if (getPreferences(0).getBoolean(RESTORE, false)) {
            getPreferences(0).edit().putBoolean(RESTORE, false).remove(SESSION).apply();
            message("Tab restore off. Saved session cleared.");
        } else {
            new AlertDialog.Builder(this).setTitle("Restore regular tabs?")
                .setMessage("Regular tab addresses are stored on this device. Private tabs are never saved by this feature.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Enable", (dialog, which) -> {
                    getPreferences(0).edit().putBoolean(RESTORE, true).apply();
                    saveSession();
                    message("Tab restore on");
                }).show();
        }
    }
    private void chooseTab(){
        String[] names=new String[tabs.size()];for(int i=0;i<names.length;i++){WebView w=tabs.get(i);names[i]=(profiles.containsKey(w)?"Private · ":"")+(homeTabs.contains(w)?"Nexus Home":pendingTabs.containsKey(w)?Uri.parse(pendingTabs.get(w)).getHost():w.getTitle()==null?"Loading":w.getTitle());}
        new AlertDialog.Builder(this).setTitle("Tabs").setItems(names,(d,i)->show(tabs.get(i))).setPositiveButton("New tab",(d,i)->open(false,null)).setNeutralButton("Private",(d,i)->open(true,null)).show();
    }
    private List<String> entries(String key){
        List<String> list=new ArrayList<>();
        try{JSONArray a=new JSONArray(getPreferences(0).getString(key,"[]"));for(int i=0;i<a.length();i++)list.add(a.getString(i));}catch(org.json.JSONException ignored){}
        return list;
    }
    private void remember(String key,String url){
        List<String> list=entries(key);list.remove(url);list.add(0,url);
        getPreferences(0).edit().putString(key,new JSONArray(list.subList(0,Math.min(300,list.size()))).toString()).apply();
    }
    private void library(String key){
        List<String> list=entries(key);
        new AlertDialog.Builder(this).setTitle(key.equals("history")?"History":"Bookmarks").setItems(list.toArray(new String[0]),(d,i)->navigate(list.get(i))).setNegativeButton("Close",null).show();
    }
    private void menu(){
        String[] options={"New tab","Private tab","Close tab","Forward","Reload","Bookmark page","Bookmarks","History","Downloads","Find in page",blockImages?"Show images":"Save data · block images","Share link","Clear history","Search engine","Quick links",getPreferences(0).getBoolean(RESTORE,false)?"Turn off tab restore":"Restore tabs on startup"};
        new AlertDialog.Builder(this).setTitle("Nexus GX Pro").setItems(options,(d,i)->{
            switch(i){
                case 0:open(false,null);break;
                case 1:open(true,null);break;
                case 2:close(active);if(tabs.isEmpty())open(false,null);else show(tabs.get(tabs.size()-1));break;
                case 3:forward();break;
                case 4:if(!homeTabs.contains(active))active.reload();break;
                case 5:if(!homeTabs.contains(active)&&https(active.getUrl())){remember("bookmarks",active.getUrl());message("Bookmark saved");}break;
                case 6:library("bookmarks");break;
                case 7:library("history");break;
                case 8:downloads();break;
                case 9:EditText term=new EditText(this);new AlertDialog.Builder(this).setTitle("Find text").setView(term).setPositiveButton("Find",(a,b)->active.findAllAsync(term.getText().toString())).show();break;
                case 10:blockImages=!blockImages;getPreferences(0).edit().putBoolean("lite",blockImages).apply();for(WebView w:tabs)w.getSettings().setBlockNetworkImage(blockImages);if(!homeTabs.contains(active))active.reload();break;
                case 11:if(homeTabs.contains(active)||!https(active.getUrl()))break;Intent share=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,active.getUrl());startActivity(Intent.createChooser(share,"Share link"));break;
                case 13:chooseEngine();break;
                case 15:toggleSessionRestore();break;
                case 14:new AlertDialog.Builder(this).setTitle("Quick links").setItems(SITES,(dialog,index)->navigate(URLS[index])).show();break;
                case 12:new AlertDialog.Builder(this).setMessage("Clear saved browsing history?").setNegativeButton("Cancel",null).setPositiveButton("Clear",(a,b)->getPreferences(0).edit().remove("history").apply()).show();break;
            }
        }).show();
    }
    private void chooseEngine(){
        new AlertDialog.Builder(this).setTitle("Search engine").setSingleChoiceItems(ENGINES,engineIndex(),(d,index)->{
            getPreferences(0).edit().putInt("engine",index).apply();
            d.dismiss();
            if(homeTabs.contains(active))show(active);
        }).setNegativeButton("Cancel",null).show();
    }
    private void downloads(){
        try{startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS));}
        catch(ActivityNotFoundException e){message("This device does not provide a Downloads screen.");}
    }
    private void updateNavigation(){
        if(active==null)return;
        boolean home=homeTabs.contains(active);
        backButton.setEnabled(!home||tabs.size()>1);
        forwardButton.setEnabled(home?https(active.getUrl()):active.canGoForward());
    }
    private void back(){
        if(active==null)return;
        if(!homeTabs.contains(active)){
            if(active.canGoBack())active.goBack();
            else{homeTabs.add(active);show(active);}
        }else if(tabs.size()>1){close(active);show(tabs.get(tabs.size()-1));}
        else super.onBackPressed();
    }
    private void forward(){
        if(active==null)return;
        if(homeTabs.contains(active)){
            if(https(active.getUrl())){homeTabs.remove(active);show(active);}
        }else if(active.canGoForward())active.goForward();
    }
    private void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    public void onBackPressed(){back();}
    protected void onPause(){saveSession();super.onPause();}
    protected void onDestroy(){for(WebView w:new ArrayList<>(tabs))close(w);super.onDestroy();}
}
