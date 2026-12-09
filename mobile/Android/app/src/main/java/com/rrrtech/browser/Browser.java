package com.rrrtech.browser;

import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.provider.MediaStore;
import android.provider.Settings;
import android.app.role.RoleManager;
import android.net.TrafficStats;
import android.text.TextUtils;
import java.io.File;
import java.io.InputStream;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.io.IOException;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.webkit.*;
import android.widget.*;
import androidx.webkit.*;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.barcode.common.Barcode;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

public class Browser extends Activity {
    private static final String TRANSFERS = "nexus_regular_download_ids";
    private int downloadSort;
    private VideoView offlinePlayer;
    private static final int SAVE_RENAMED_DOWNLOAD=4301;
    private Uri renameSource;
    private static final String PAGE_TEXT_SIZE = "page_text_size";
    private static final String READING_LIST = "reading_list";
    private static final int DEFAULT_PAGE_TEXT_SIZE = 110;
    private static final int[] PAGE_TEXT_SIZES = {80, 90, 100, 110, 115, 130, 150};
    private final Map<WebView, Float> overviewScale = new HashMap<>();
    private final Set<WebView> desktopTabs = new HashSet<>();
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
    private TextView backButton, forwardButton, count;
    private LinearLayout root, toolbar, navigation;
    private boolean night, fullscreen, gridTabs;
    private Dialog panel;
    private static final int[] ACCENTS = {0xff007d73, 0xffc68133, 0xff396ae4, 0xffa4447c, 0xff6b4ec7};
    private EditText address;
    private ProgressBar progress;
    private WebView active;
    private boolean blockImages;
    private static final String TRACKER_BLOCKING = "tracker_blocking";
    private volatile boolean blockTrackers;
    private final Map<WebView,TrackerBlocker.Tab> trackerTabs = new HashMap<>();
    private static final String[] ENGINES = {"Google", "Bing", "DuckDuckGo", "Brave", "Yahoo", "Ecosia", "Yandex", "Nexus"};
    private static final String[] SEARCH = {"https://www.google.com/search?q=", "https://www.bing.com/search?q=", "https://duckduckgo.com/?q=", "https://search.brave.com/search?q=", "https://search.yahoo.com/search?p=", "https://www.ecosia.org/search?q=", "https://yandex.com/search/?text="};
    private static final String[] SITES = {"Google", "YouTube", "AI Markaz", "Noor360 Pro", "Facebook", "Instagram", "TikTok", "X", "Reddit", "Wikipedia", "ChatGPT", "Perplexity", "Amazon"};
    private static final String[] URLS = {"https://www.google.com", "https://www.youtube.com", "https://aimarkaz.xyz", "https://noor360.pro/", "https://www.facebook.com", "https://www.instagram.com", "https://www.tiktok.com", "https://x.com", "https://www.reddit.com", "https://www.wikipedia.org", "https://chatgpt.com", "https://www.perplexity.ai", "https://www.amazon.com"};
    private static final int NEXUS_ENGINE = ENGINES.length-1;
    private static final String WEB_SEARCH_ENDPOINT="nexus_web_search_endpoint";
    private final java.util.concurrent.ExecutorService searchQueue=java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.concurrent.ExecutorService webSearchQueue=java.util.concurrent.Executors.newSingleThreadExecutor();
    private java.util.concurrent.Future<?> webSearchTask;
    private java.util.concurrent.Future<?> searchTask;
    private int engineIndex(){int i=getPreferences(0).getInt("engine",NEXUS_ENGINE);return i>=0&&i<ENGINES.length?i:NEXUS_ENGINE;}
    private String engine(){return SEARCH[engineIndex()];}


    private PlayUpdates playUpdates;
    public void onCreate(Bundle state) {
        super.onCreate(state);
        String pendingCopy=state==null?null:state.getString("download_copy_source");
        if(pendingCopy!=null)renameSource=Uri.parse(pendingCopy);
        playUpdates = new PlayUpdates(this, () -> open(false,"https://github.com/nomirajput280/LiteX-Pro-Browser/releases"));
        blockImages = getPreferences(0).getBoolean("lite", false);
        blockTrackers = getPreferences(0).getBoolean(TRACKER_BLOCKING, false);
        night = getPreferences(0).getBoolean("night", false);
        root = vertical();
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom()); return i;
        });
        toolbar = new LinearLayout(this);
        toolbar.setPadding(dp(14), dp(5), dp(14), dp(5));
        address = newEdit("Search or enter URL");
        address.setSelectAllOnFocus(true);
        address.setOnEditorActionListener((v,id,event)->{navigate(address.getText().toString());return true;});
        toolbar.addView(address,new LinearLayout.LayoutParams(0,dp(44),1));
        root.addView(toolbar);
        progress = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        root.addView(progress,new LinearLayout.LayoutParams(-1,dp(2)));
        page=new FrameLayout(this); root.addView(page,new LinearLayout.LayoutParams(-1,0,1));
        navigation = new LinearLayout(this);
        backButton = nav("‹", "Back", this::back);
        forwardButton = nav("›", "Forward", this::forward);
        nav("≡", "Browser menu",this::menu);
        count = nav("1", "Tabs",this::chooseTab);
        nav("⌂", "Home", () -> { homeTabs.add(active); show(active); });
        root.addView(navigation);
        applyColors();
        root.setFocusableInTouchMode(true);
        root.requestFocus();
        setContentView(root);
        if (supportsProfiles()) {
            ProfileStore store=ProfileStore.getInstance();
            for(String name:store.getAllProfileNames()) if(name.startsWith("rrr-private-")) store.deleteProfile(name);
        }
        String first=getIntent().getDataString();
        if (first != null && "http".equalsIgnoreCase(Uri.parse(first).getScheme()))
            first = Uri.parse(first).buildUpon().scheme("https").build().toString();
        boolean external = https(first);
        restoreSession(external ? TabSession.MAX_TABS - 1 : TabSession.MAX_TABS);
        if (external || tabs.isEmpty()) open(false, external ? first : null);
    }
    private boolean supportsProfiles(){return WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE);}
    private Button button(LinearLayout row,String name,Runnable action){
        Button b=new Button(this); b.setText(name); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setOnClickListener(v->action.run()); row.addView(b); return b;
    }
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private int ink(){return night?0xffedf3f7:0xff19252e;}
    private int muted(){return night?0xffa8bbc8:0xff586976;}
    private int paper(){return night?0xff16222d:0xffffffff;}
    private int tint(){return night?0xff233643:0xffecf1f7;}
    private int accent(){return ACCENTS[Math.min(ACCENTS.length-1,Math.max(0,getPreferences(0).getInt("accent",0)))];}
    private GradientDrawable shape(int color,int radius){GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;}
    private TextView label(String text,float size,int color){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(color);return v;
    }
    private TextView action(String text,float size,Runnable run){
        TextView v=label(text,size,ink());v.setGravity(Gravity.CENTER);v.setMinHeight(dp(48));
        v.setPadding(dp(5),dp(4),dp(5),dp(4));v.setFocusable(true);
        v.setForeground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x20808080),null,null));
        v.setOnClickListener(x->run.run());return v;
    }
    private TextView nav(String icon,String title,Runnable run){
        TextView v=action(icon,28,run);v.setContentDescription(title);
        navigation.addView(v,new LinearLayout.LayoutParams(0,dp(54),1));return v;
    }
    private EditText newEdit(String hint){
        EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setTextSize(15);
        e.setTextColor(ink());e.setHintTextColor(muted());e.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        e.setImeOptions(EditorInfo.IME_ACTION_GO);e.setPadding(dp(10),0,dp(8),0);return e;
    }
    private void applyColors(){
        root.setBackgroundColor(tint());toolbar.setBackgroundColor(paper());navigation.setBackgroundColor(paper());
        address.setTextColor(ink());address.setHintTextColor(muted());
        for(int i=0;i<navigation.getChildCount();i++)((TextView)navigation.getChildAt(i)).setTextColor(ink());
        getWindow().setStatusBarColor(tint());getWindow().setNavigationBarColor(tint());
        int flags=night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        if(fullscreen)flags|=View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }
    private void gap(LinearLayout view,int height){view.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height)));}
    private void tile(LinearLayout row,String icon,String name,int color,Runnable run){
        LinearLayout cell=vertical();cell.setGravity(Gravity.CENTER);cell.setPadding(dp(1),dp(4),dp(1),dp(4));
        TextView bubble=label(icon,19,night?0xffffffff:color);bubble.setGravity(Gravity.CENTER);
        bubble.setTypeface(null,Typeface.BOLD);bubble.setBackground(shape(night?color:tint(),22));
        cell.addView(bubble,new LinearLayout.LayoutParams(dp(42),dp(42)));
        TextView caption=label(name,11,ink());caption.setGravity(Gravity.CENTER);caption.setMaxLines(2);caption.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams cap=new LinearLayout.LayoutParams(-1,-2);cap.topMargin=dp(5);cell.addView(caption,cap);
        cell.setContentDescription(name);cell.setFocusable(true);cell.setOnClickListener(v->run.run());
        row.addView(cell,new LinearLayout.LayoutParams(0,dp(79),1));
    }
    private View homeView(){
        boolean privateMode=profiles.containsKey(active);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                night?new int[]{0xff14212c,0xff14212c,0xff223944}:new int[]{0xfff4f6f9,0xfff8f9fb,0xfff3e6d3,0xffe7eef6}));
        LinearLayout body=vertical();body.setPadding(dp(16),0,dp(16),dp(14));scroll.addView(body);
        gap(body,Math.max(36,Math.min(126,getResources().getConfiguration().screenHeightDp/7)));
        TextView word=label("Nexus GX Pro",32,ink());word.setGravity(Gravity.CENTER);word.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));
        body.addView(word);gap(body,privateMode?18:28);
        if(privateMode){
            TextView privacy=label("Incognito · Browsing history and tabs are not saved.",14,muted());privacy.setGravity(Gravity.CENTER);body.addView(privacy);gap(body,16);
        }
        LinearLayout pill=new LinearLayout(this);pill.setGravity(Gravity.CENTER_VERTICAL);pill.setPadding(dp(5),0,dp(4),0);pill.setBackground(shape(paper(),28));
        TextView picker=action(ENGINES[engineIndex()].substring(0,1)+" ▾",15,this::chooseEngine);
        picker.setTextColor(accent());picker.setContentDescription("Search engine: "+ENGINES[engineIndex()]);
        pill.addView(picker,new LinearLayout.LayoutParams(dp(55),dp(49)));
        EditText search=newEdit("Search or enter URL");pill.addView(search,new LinearLayout.LayoutParams(0,dp(54),1));
        search.setOnEditorActionListener((v,id,event)->{navigate(search.getText().toString());return true;});
        TextView go=action("→",22,()->navigate(search.getText().toString()));go.setContentDescription("Search");
        pill.addView(go,new LinearLayout.LayoutParams(dp(46),dp(49)));body.addView(pill);gap(body,21);
        if(!privateMode){
            LinearLayout tools=new LinearLayout(this);body.addView(tools);
            tile(tools,"◇","VPN settings",0xff396ae4,this::vpnSettings);
            tile(tools,"↓","Downloads",0xff396ae4,this::downloads);
            tile(tools,"✎","Notes",0xff007d73,this::notes);
            tile(tools,"◷","History",0xffc68133,()->library("history"));
            tile(tools,"☆","Bookmarks",0xffa4447c,()->library("bookmarks"));
            LinearLayout shortcuts=new LinearLayout(this);body.addView(shortcuts);gap(body,10);
            String[] glyphs={"G","▶","AI","N"};
            for(int i=0;i<4;i++){final int k=i;tile(shortcuts,glyphs[i],SITES[i],ACCENTS[i],()->navigate(URLS[k]));}
            tile(shortcuts,"⊞","More",0xff6b4ec7,this::quickLinks);
            recentCard(body);
        }
        body.setFocusableInTouchMode(true);body.requestFocus();return scroll;
    }
    private void recentCard(LinearLayout parent){
        LinearLayout card=vertical();card.setPadding(dp(12),dp(5),dp(12),dp(6));card.setBackground(shape(paper(),19));parent.addView(card);
        final boolean hidden=getPreferences(0).getBoolean("hide_recents",false);
        LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);card.addView(line);
        TextView title=label("Recently",17,ink());line.addView(title,new LinearLayout.LayoutParams(0,dp(40),1));title.setGravity(Gravity.CENTER_VERTICAL);
        TextView show=action(hidden?"Show":"Hide",12,()->{getPreferences(0).edit().putBoolean("hide_recents",!hidden).apply();show(active);});line.addView(show,new LinearLayout.LayoutParams(dp(58),dp(48)));
        if(hidden)return;
        List<String> history=entries("history");
        if(history.isEmpty()){TextView empty=label("Pages you visit will appear here",13,muted());empty.setPadding(0,0,0,dp(12));card.addView(empty);}
        for(String url:history.subList(0,Math.min(3,history.size()))){
            if(!https(url))continue;
            TextView shortcut=action(url.replaceFirst("^https://",""),13,()->navigate(url));
            shortcut.setGravity(Gravity.CENTER_VERTICAL);shortcut.setSingleLine(true);shortcut.setEllipsize(TextUtils.TruncateAt.END);card.addView(shortcut);
        }
    }
    private boolean https(String s){if(s==null)return false; Uri u=Uri.parse(s); return "https".equalsIgnoreCase(u.getScheme()) && u.getHost()!=null;}
    private void navigate(String s){
        s=s.trim(); if(s.isEmpty())return;
        if(!https(s)){
            boolean hostLike=s.matches("[A-Za-z0-9.-]+\\.[A-Za-z]{2,}([/:?#][^ ]*)?");
            if(hostLike)s="https://"+s;
            else if(engineIndex()==NEXUS_ENGINE){nexusResults(s);return;}
            else s=engine()+Uri.encode(s);
        }
        if(active==null)return;
        if (!profiles.containsKey(active)) sessionUrls.put(active, s);
        if(homeTabs.remove(active))show(active);
        active.loadUrl(s);
        saveSession();
        active.requestFocus();
        android.view.inputmethod.InputMethodManager keyboard=getSystemService(android.view.inputmethod.InputMethodManager.class);
        if(keyboard!=null)keyboard.hideSoftInputFromWindow(address.getWindowToken(),0);
    }
    private static final String ASSIST_ENDPOINT="search_assist_endpoint";
    private final java.util.concurrent.ExecutorService assistQueue=java.util.concurrent.Executors.newSingleThreadExecutor();
    private java.util.concurrent.Future<?> assistTask;
    private SourceIndex ownedSearchIndex;
    private SourceIndex ownedSearchIndex(){
        if(ownedSearchIndex==null)try{
            ownedSearchIndex=SourceIndex.parse(new java.io.InputStreamReader(getAssets().open("nexus-index.tsv"),
                java.nio.charset.StandardCharsets.UTF_8));
        }catch(IOException unavailable){ownedSearchIndex=SourceIndex.empty();}
        return ownedSearchIndex;
    }
    private void nexusResults(String query){
        if(active==null||query.isEmpty())return;
        if(query.length()>NexusSearch.MAX_QUERY){message("Search is limited to 240 characters.");return;}
        boolean privateSearch=profiles.containsKey(active);
        View focus=getCurrentFocus();
        android.view.inputmethod.InputMethodManager keyboard=getSystemService(android.view.inputmethod.InputMethodManager.class);
        if(focus!=null&&keyboard!=null)keyboard.hideSoftInputFromWindow(focus.getWindowToken(),0);
        LinearLayout resultPage=vertical();
        resultPage.setBackgroundColor(paper());
        resultPage.setPadding(dp(16),dp(5),dp(16),dp(12));
        resultPage.addView(action("‹     Nexus Search",22,this::dismissPanel));
        LinearLayout form=new LinearLayout(this);resultPage.addView(form);
        EditText input=newEdit("Search with Nexus");input.setText(query);
        if(privateSearch)input.setImeOptions(input.getImeOptions()|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        form.addView(input,new LinearLayout.LayoutParams(0,dp(50),1));
        Runnable resubmit=()->nexusResults(input.getText().toString().trim());
        form.addView(action("Search",14,resubmit),new LinearLayout.LayoutParams(dp(74),dp(50)));
        input.setOnEditorActionListener((v,action,event)->{
            if(action==EditorInfo.IME_ACTION_GO||(event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER&&event.getAction()==KeyEvent.ACTION_DOWN)){resubmit.run();return true;}
            return false;
        });
        ScrollView scroll=new ScrollView(this);
        resultPage.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=vertical();scroll.addView(body);
        String needle=query.toLowerCase(Locale.ROOT);
        boolean found=false;
        for(int k=0;k<SITES.length;k++){
            if(SITES[k].toLowerCase(Locale.ROOT).contains(needle)||URLS[k].toLowerCase(Locale.ROOT).contains(needle)){
                if(!found){body.addView(label("Nexus shortcuts",15,muted()));found=true;}
                addSearchResult(body,new NexusSearch.Result(SITES[k],Uri.parse(URLS[k]).getHost(),URLS[k]));
            }
        }
        List<SourceIndex.Page> directory=ownedSearchIndex().search(query);
        if(!directory.isEmpty()){
            body.addView(label("Nexus Index · official sources",16,muted()));
            for(SourceIndex.Page item:directory)
                addSearchResult(body,new NexusSearch.Result(item.title,item.topic+" · "+item.detail,item.url));
        }else{
            body.addView(label("No match in the local Nexus Index yet.",13,muted()));
        }
        LinearLayout webRows=vertical();body.addView(webRows);
        LinearLayout related=vertical();body.addView(related);
        body.addView(label("Wikipedia references · query sent to Wikipedia",14,muted()));
        TextView status=label("Searching…",14,muted());body.addView(status);
        resultPage.setFocusableInTouchMode(true);resultPage.requestFocus();
        panel(resultPage,true);Dialog opened=panel;
        opened.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if(webSearchTask!=null)webSearchTask.cancel(true);
        if(!privateSearch){
            offerWebSearch(webRows,query,opened);
            offerSearchAssist(related,query,opened);
        }
        if(searchTask!=null)searchTask.cancel(true);
        searchTask=searchQueue.submit(()->{
            List<NexusSearch.Result> rows;
            try{rows=NexusSearch.reference(query);}catch(Exception unavailable){rows=null;}
            List<NexusSearch.Result> results=rows;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed()||panel!=opened||!opened.isShowing())return;
                if(results==null){status.setText("Wikipedia unavailable. Shortcuts still work.");return;}
                if(results.isEmpty()){status.setText("No Wikipedia matches found.");return;}
                status.setVisibility(View.GONE);
                for(NexusSearch.Result item:results)addSearchResult(body,item);
            });
        });
    }
    private void offerSearchAssist(LinearLayout rows,String query,Dialog opened){
        if(assistTask!=null)assistTask.cancel(true);
        java.net.URI target=SearchAssist.endpoint(getPreferences(0).getString(ASSIST_ENDPOINT,""));
        if(target==null)return;
        rows.addView(action("Try related search terms",14,()->{
            if(panel!=opened||!opened.isShowing()||profiles.containsKey(active))return;
            new AlertDialog.Builder(this).setTitle("Ask for related search terms?")
                .setMessage("Only your current query goes to AI Markaz. No history, bookmarks or account details are sent by this feature. Normal Nexus results stay the same.")
                .setNegativeButton("Cancel",null).setPositiveButton("Ask for suggestions",(d,i)->{
                    if(panel!=opened||!opened.isShowing()||profiles.containsKey(active))return;
                    rows.removeAllViews();TextView wait=label("Finding related search terms…",14,muted());rows.addView(wait);
                    if(assistTask!=null)assistTask.cancel(true);
                    assistTask=assistQueue.submit(()->{
                        List<String> suggestions;
                        try{suggestions=SearchAssist.related(target,query);}catch(Exception failure){suggestions=Collections.emptyList();}
                        List<String> ready=suggestions;
                        runOnUiThread(()->{
                            if(isFinishing()||isDestroyed()||panel!=opened||!opened.isShowing()||wait.getParent()!=rows)return;
                            if(ready.isEmpty()){
                                rows.removeAllViews();rows.addView(label("No suggestions right now. Nexus search still works.",13,muted()));
                                offerSearchAssist(rows,query,opened);return;
                            }
                            rows.removeAllViews();rows.addView(label("Related terms · suggestions, not results",14,muted()));
                            for(String s:ready)rows.addView(action(s,14,()->nexusResults(s)));
                        });
                    });
                }).show();
        }));
    }
    private void configureSearchAssist(){
        if(profiles.containsKey(active)){message("Search suggestions are unavailable in private tabs.");return;}
        EditText input=newEdit("https://search.aimarkaz.xyz/assist");
        input.setText(getPreferences(0).getString(ASSIST_ENDPOINT,""));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Search suggestions setup")
            .setMessage("Optional. Enter the verified AI Markaz HTTPS /assist endpoint. Nothing is sent automatically.")
            .setView(input).setNegativeButton("Cancel",null).setNeutralButton("Disable",(d,i)->{
                getPreferences(0).edit().remove(ASSIST_ENDPOINT).apply();
                if(assistTask!=null)assistTask.cancel(true);
            }).setPositiveButton("Save endpoint",null).create();
        dialog.show();dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            java.net.URI target=SearchAssist.endpoint(input.getText().toString().trim());
            if(target==null){input.setError("Use a verified aimarkaz.xyz HTTPS /assist address.");return;}
            getPreferences(0).edit().putString(ASSIST_ENDPOINT,target.toString()).apply();dialog.dismiss();
        });
    }
    private void offerWebSearch(LinearLayout rows,String query,Dialog opened){
        java.net.URI endpoint=NexusWebSearch.endpoint(getPreferences(0).getString(WEB_SEARCH_ENDPOINT,""));
        if(endpoint==null){
            rows.addView(label("Web search is not connected. Wikipedia below only covers reference topics.",13,muted()));
            rows.addView(action("Set up a web search provider",14,this::configureWebSearch));
            return;
        }
        String origin=NexusWebSearch.origin(endpoint);
        rows.addView(label("Choose what to search · sends this query to "+origin+".",13,muted()));
        LinearLayout options=new LinearLayout(this);rows.addView(options);
        LinearLayout results=vertical();rows.addView(results);
        String[] titles={"Web","News","Media links"};
        String[] topics={"general","news","media"};
        for(int i=0;i<titles.length;i++){
            String title=titles[i],topic=topics[i];
            options.addView(action(title,14,()->requestWebSearch(results,query,opened,endpoint,topic,title)),
                new LinearLayout.LayoutParams(0,dp(48),1));
        }
    }
    private void requestWebSearch(LinearLayout rows,String query,Dialog opened,java.net.URI endpoint,String topic,String title){
        if(panel!=opened||!opened.isShowing())return;
        rows.removeAllViews();
        rows.addView(label(title+" results via "+NexusWebSearch.origin(endpoint),15,muted()));
        TextView spinner=label("Searching…",14,muted());rows.addView(spinner);
        if(webSearchTask!=null)webSearchTask.cancel(true);
        webSearchTask=webSearchQueue.submit(()->{
            List<NexusSearch.Result> items;
            try{items=NexusWebSearch.query(endpoint,query,topic);}catch(Exception unavailable){items=null;}
            List<NexusSearch.Result> result=items;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed()||panel!=opened||!opened.isShowing())return;
                if(spinner.getParent()!=rows)return;
                if(result==null){spinner.setText("Web search unavailable. Check the provider, connection, or usage limit.");return;}
                if(result.isEmpty()){spinner.setText("No web matches from this provider.");return;}
                spinner.setVisibility(View.GONE);
                for(NexusSearch.Result item:result)addSearchResult(rows,item);
            });
        });
    }
    private void configureWebSearch(){
        EditText entry=newEdit("https://search.example.com/search");
        entry.setSingleLine(true);
        entry.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        entry.setText(getPreferences(0).getString(WEB_SEARCH_ENDPOINT,""));
        LinearLayout container=vertical();container.setPadding(dp(20),0,dp(20),0);
        container.addView(label("Use a Nexus gateway or SearXNG server you trust and are allowed to use. Your selected provider can see the submitted query and connection details. Web queries are sent only when choosing Web, News or Media links. The provider is off in private tabs. A provider may not support every category.",14,muted()));
        container.addView(entry,new LinearLayout.LayoutParams(-1,dp(52)));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Web search provider")
                .setView(container).setPositiveButton("Save provider",null)
                .setNeutralButton("Disable",(d,i)->getPreferences(0).edit().remove(WEB_SEARCH_ENDPOINT).apply())
                .setNegativeButton("Cancel",null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            java.net.URI parsed=NexusWebSearch.endpoint(entry.getText().toString().trim());
            if(parsed==null){entry.setError("Use HTTPS and a path ending in /search. No credentials or query.");return;}
            getPreferences(0).edit().putString(WEB_SEARCH_ENDPOINT,parsed.toASCIIString()).apply();
            dialog.dismiss();
        });
    }
    private void addSearchResult(LinearLayout list,NexusSearch.Result item){
        TextView title=action(item.title,17,()->{dismissPanel();navigate(item.url);});
        title.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);title.setTextColor(accent());
        list.addView(title);
        if(item.detail!=null&&!item.detail.isEmpty()){
            TextView description=label(item.detail,13,muted());description.setPadding(dp(5),0,dp(6),dp(9));
            list.addView(description);
        }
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
        settings.setLoadWithOverviewMode(true);
        settings.setTextZoom(pageTextSize());
        w.setInitialScale(0);
        settings.setBlockNetworkImage(blockImages);
        TrackerBlocker.Tab trackerTab = new TrackerBlocker.Tab();
        trackerTabs.put(w, trackerTab);
        w.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (request.isForMainFrame()) {
                    // Never replace or block a top-level page.
                    trackerTab.topHost = "https".equalsIgnoreCase(uri.getScheme()) ? TrackerBlocker.host(uri.getHost()) : "";
                    return null;
                }
                if (!TrackerBlocker.blocks(blockTrackers, trackerTab, uri.getScheme(), uri.getHost(), request.getMethod()))
                    return null;
                return new WebResourceResponse("text/plain", "UTF-8", 204, "No Content",
                        Collections.singletonMap("Cache-Control", "no-store"), new java.io.ByteArrayInputStream(new byte[0]));
            }
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !https(r.getUrl().toString());}
            public void onPageStarted(WebView v,String url,Bitmap icon){
                trackerTab.topHost = https(url) ? TrackerBlocker.host(Uri.parse(url).getHost()) : "";
                overviewScale.remove(v);
                if(v==active&&!homeTabs.contains(v))address.setText(url);
            }
            @SuppressWarnings("deprecation")
            public void onPageFinished(WebView v,String url){
                if (tabs.contains(v) && https(url)) overviewScale.putIfAbsent(v, v.getScale());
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
        w.setDownloadListener((link,ua,disposition,mime,bytes)->
            confirmDownload(link,disposition,mime,profiles.containsKey(w)));
        w.setOnLongClickListener(view->{
            WebView.HitTestResult hit=w.getHitTestResult();
            if(hit==null)return false;
            int type=hit.getType();
            String link=hit.getExtra();
            if((type!=WebView.HitTestResult.SRC_ANCHOR_TYPE&&type!=WebView.HitTestResult.IMAGE_TYPE)
                || !downloadLink(link))return false;
            new AlertDialog.Builder(this).setTitle(type==WebView.HitTestResult.IMAGE_TYPE?"Image":"Link")
                .setItems(new String[]{"Open","Save to Downloads"},(d,which)->{
                    if(which==0)navigate(link);
                    else confirmDownload(link,null,null,profiles.containsKey(w));
                }).setNegativeButton("Cancel",null).show();
            return true;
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
        toolbar.setVisibility(home||fullscreen?View.GONE:View.VISIBLE);
        navigation.setVisibility(fullscreen?View.GONE:View.VISIBLE);
        address.setText(home?"":w.getUrl());
        progress.setProgress(w.getProgress());
        progress.setVisibility(home||w.getProgress()==100?View.INVISIBLE:View.VISIBLE);
        String pending = pendingTabs.remove(w);
        if (!home && pending != null) w.loadUrl(pending);
        updateNavigation();
        saveSession();
    }
    private void close(WebView w){
        trackerTabs.remove(w);
        String previousGroup=tabGroups.remove(w);
        if(previousGroup!=null&&!tabGroups.containsValue(previousGroup))groupColors.remove(previousGroup);
        desktopTabs.remove(w);
        overviewScale.remove(w);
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
    private String tabTitle(WebView w){
        if(homeTabs.contains(w))return "Nexus Home";
        if(pendingTabs.containsKey(w))return Uri.parse(pendingTabs.get(w)).getHost();
        return w.getTitle()==null||w.getTitle().isEmpty()?"Loading":w.getTitle();
    }
    private void redrawAfterClose(WebView w){
        boolean wasActive=w==active;close(w);
        if(tabs.isEmpty())open(false,null);
        else if(wasActive)show(tabs.get(tabs.size()-1));
        else {count.setText((profiles.containsKey(active)?"P ":"")+tabs.size());updateNavigation();saveSession();}
    }
    // Groups are session-local and never retain incognito tabs.
    private final Map<WebView,String> tabGroups=new HashMap<>();
    private final Map<String,Integer> groupColors=new LinkedHashMap<>();
    private static final String[] GROUP_COLORS={"Teal","Amber","Blue","Violet"};
    private static final int[] GROUP_RGB={0xff008577,0xff9a5500,0xff315fc4,0xff793cc0};
    private static final int[] GROUP_NIGHT_RGB={0xff80decf,0xffffc37b,0xffa8c8ff,0xffd9b8ff};
    private void editTabGroup(WebView tab){
        if(!tabs.contains(tab)||profiles.containsKey(tab))return;
        List<String> names=new ArrayList<>(groupColors.keySet());
        List<String> rows=new ArrayList<>(names);
        final int newIndex=rows.size();
        rows.add("New group");
        final int removeIndex=rows.size();
        if(tabGroups.containsKey(tab))rows.add("Remove from group");
        new AlertDialog.Builder(this).setTitle("Tab group")
            .setItems(rows.toArray(new String[0]),(d,i)->{
                if(i==newIndex){createTabGroup(tab);return;}
                if(i==removeIndex) assignTabGroup(tab,null,0);
                else assignTabGroup(tab,names.get(i),groupColors.getOrDefault(names.get(i),0));
            }).setNegativeButton("Cancel",null).show();
    }
    private void createTabGroup(WebView tab){
        EditText name=newEdit("Group name");
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});
        new AlertDialog.Builder(this).setTitle("Name the group").setView(name)
            .setNegativeButton("Cancel",null).setPositiveButton("Choose color",(d,i)->{
                String group=name.getText().toString().trim();
                if(group.isEmpty()){message("Enter a group name first.");return;}
                if(groupColors.containsKey(group)){assignTabGroup(tab,group,groupColors.get(group));return;}
                new AlertDialog.Builder(this).setTitle("Group color").setItems(GROUP_COLORS,(p,color)->assignTabGroup(tab,group,color))
                    .setNegativeButton("Cancel",null).show();
            }).show();
    }
    private void assignTabGroup(WebView tab,String group,int color){
        if(!tabs.contains(tab)||profiles.containsKey(tab))return;
        String old=tabGroups.remove(tab);
        if(group!=null){tabGroups.put(tab,group);groupColors.putIfAbsent(group,color);}
        if(old!=null&&!tabGroups.containsValue(old))groupColors.remove(old);
        tabPanel(false);
    }
    private void groupsPanel(){
        List<String> groups=new ArrayList<>(groupColors.keySet());
        if(groups.isEmpty()){message("Hold a normal tab title to start a group.");return;}
        new AlertDialog.Builder(this).setTitle("Tab groups").setItems(groups.toArray(new String[0]),(d,i)->{
            String group=groups.get(i);
            List<WebView> members=new ArrayList<>();
            for(WebView tab:tabs)if(group.equals(tabGroups.get(tab)))members.add(tab);
            String[] names=new String[members.size()];for(int j=0;j<names.length;j++)names[j]=tabTitle(members.get(j));
            new AlertDialog.Builder(this).setTitle(group).setItems(names,(dialog,j)->{
                WebView tab=members.get(j);if(tabs.contains(tab)){dismissPanel();show(tab);}
            }).setNegativeButton("Close",null).show();
        }).setNegativeButton("Close",null).show();
    }
    private void groupLabel(TextView view,WebView tab,boolean privateView){
        if(privateView)return;
        view.setOnLongClickListener(v->{editTabGroup(tab);return true;});
        String group=tabGroups.get(tab);
        if(group!=null){
            view.setText(group+" · "+tabTitle(tab));
            int color=groupColors.getOrDefault(group,0);
            android.text.SpannableString label=new android.text.SpannableString(view.getText());
            label.setSpan(new android.text.style.ForegroundColorSpan(night?GROUP_NIGHT_RGB[color]:GROUP_RGB[color]),0,group.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            view.setText(label);
        }
    }
    private void chooseTab(){tabPanel(profiles.containsKey(active));}
    private void tabPanel(boolean privateView){
        LinearLayout content=vertical();content.setBackgroundColor(paper());content.setPadding(dp(16),dp(8),dp(16),dp(10));
        LinearLayout toggle=new LinearLayout(this);content.addView(toggle);
        for(boolean mode:new boolean[]{false,true}){
            TextView tab=action(mode?"Incognito":"Normal",18,()->tabPanel(mode));
            if(mode==privateView){tab.setTextColor(accent());tab.setTypeface(null,Typeface.BOLD);}
            toggle.addView(tab,new LinearLayout.LayoutParams(0,dp(54),1));
        }
        if(!privateView){
            TextView groupControl=action("Tab groups",15,this::groupsPanel);
            groupControl.setContentDescription("Tab groups");content.addView(groupControl,new LinearLayout.LayoutParams(-1,dp(46)));
            if(groupColors.isEmpty())content.addView(label("Hold a tab title to group it. Groups stay in this session.",12,muted()));
        }
        ScrollView scroll=new ScrollView(this);content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout rows=vertical();scroll.addView(rows);
        List<WebView> matching=new ArrayList<>();for(WebView w:tabs)if(profiles.containsKey(w)==privateView)matching.add(w);
        if(matching.isEmpty())rows.addView(label(privateView?"No incognito tabs":"No normal tabs",15,muted()));
        if(gridTabs){
            for(int start=0;start<matching.size();start+=2){
                LinearLayout grid=new LinearLayout(this);rows.addView(grid);
                for(WebView tab:matching.subList(start,Math.min(start+2,matching.size()))){
                    LinearLayout card=vertical();card.setBackground(shape(tint(),14));
                    LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,dp(124),1);size.setMargins(dp(4),dp(4),dp(4),dp(4));grid.addView(card,size);
                    TextView name=action(tabTitle(tab),15,()->{dismissPanel();show(tab);});name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);
                    groupLabel(name,tab,privateView);
                    card.addView(name,new LinearLayout.LayoutParams(-1,0,1));
                    TextView x=action("×",20,()->{redrawAfterClose(tab);tabPanel(privateView);});x.setContentDescription("Close "+tabTitle(tab));card.addView(x,new LinearLayout.LayoutParams(-1,dp(48)));
                }
                if(start+1>=matching.size())grid.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
            }
        }else for(WebView w:matching){
            LinearLayout row=new LinearLayout(this);row.setBackground(shape(tint(),14));
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,dp(57));size.bottomMargin=dp(7);rows.addView(row,size);
            TextView name=action(tabTitle(w),15,()->{dismissPanel();show(w);});name.setGravity(Gravity.CENTER_VERTICAL);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);
            groupLabel(name,w,privateView);
            name.setPadding(dp(13),0,0,0);row.addView(name,new LinearLayout.LayoutParams(0,-1,1));
            TextView x=action("×",24,()->{redrawAfterClose(w);tabPanel(privateView);});x.setContentDescription("Close "+tabTitle(w));row.addView(x,new LinearLayout.LayoutParams(dp(51),-1));
        }
        LinearLayout controls=new LinearLayout(this);content.addView(controls);
        for(String key:new String[]{"Back","New tab",gridTabs?"List":"Grid","Close all"}){
            TextView b=action(key,14,()->{
                if(key.equals("Back"))dismissPanel();
                else if(key.equals("New tab")){dismissPanel();open(privateView,null);}
                else if(key.equals("Grid")||key.equals("List")){gridTabs=!gridTabs;tabPanel(privateView);}
                else new AlertDialog.Builder(this).setMessage("Close all "+(privateView?"incognito":"normal")+" tabs?")
                    .setNegativeButton("Cancel",null).setPositiveButton("Close all",(d,i)->{
                        for(WebView w:matching)close(w);
                        if(tabs.isEmpty())open(false,null);else if(active==null)show(tabs.get(tabs.size()-1));else show(active);
                        tabPanel(privateView);
                    }).show();
            });controls.addView(b,new LinearLayout.LayoutParams(0,dp(51),1));
        }
        panel(content,true);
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
    private static final int EXPORT_BOOKMARKS = 4110, IMPORT_BOOKMARKS = 4111;
    private final java.util.concurrent.ExecutorService bookmarkIo=java.util.concurrent.Executors.newSingleThreadExecutor();
    private boolean bookmarkJob;
    private void bookmarkBackupPanel(){
        if(profiles.containsKey(active)){message("Bookmark backup is available in a regular tab.");return;}
        new AlertDialog.Builder(this).setTitle("Bookmark backup")
            .setMessage("Export regular saved bookmark URLs only. Links may contain private details, so keep your file somewhere trusted. Import adds missing links without replacing existing bookmarks.")
            .setNegativeButton("Close",null)
            .setNeutralButton("Import backup",(d,i)->pickBookmarkFile(false))
            .setPositiveButton("Export backup",(d,i)->pickBookmarkFile(true)).show();
    }
    private void pickBookmarkFile(boolean export){
        if(bookmarkJob){message("A bookmark backup operation is already running.");return;}
        Intent intent=new Intent(export?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType(export?"text/plain":"*/*");
        if(export)intent.putExtra(Intent.EXTRA_TITLE,"Nexus-Bookmarks.txt");
        try{startActivityForResult(intent,export?EXPORT_BOOKMARKS:IMPORT_BOOKMARKS);}
        catch(ActivityNotFoundException e){message("Android document picker is unavailable.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==SAVE_RENAMED_DOWNLOAD){finishRenamedCopy(result,data);return;}
        if(request!=EXPORT_BOOKMARKS&&request!=IMPORT_BOOKMARKS)return;
        if(result!=RESULT_OK||data==null||bookmarkJob)return;
        Uri file=data.getData();
        if(file==null||!"content".equals(file.getScheme()))return;
        bookmarkJob=true;
        byte[] export=request==EXPORT_BOOKMARKS?BookmarkBackup.encode(entries("bookmarks")):null;
        bookmarkIo.execute(()->{
            List<String> imported=null;
            boolean ok=false;
            try{
                if(export!=null){
                    try(OutputStream output=getContentResolver().openOutputStream(file,"wt")){
                        if(output==null)throw new IOException("No destination");
                        output.write(export);
                    }
                }else{
                    try(InputStream input=getContentResolver().openInputStream(file)){
                        imported=BookmarkBackup.decode(input);
                    }
                }
                ok=true;
            }catch(IOException|RuntimeException ignored){}
            final boolean success=ok;
            final List<String> decoded=imported;
            runOnUiThread(()->{
                bookmarkJob=false;
                if(isFinishing()||isDestroyed())return;
                if(!success){message("Could not "+(export==null?"read this Nexus backup. Bookmarks were unchanged.":"save the bookmark backup."));return;}
                if(export!=null){message("Bookmark backup saved.");return;}
                List<String> existing=entries("bookmarks");
                List<String> merged=BookmarkBackup.merge(existing,decoded);
                int added=merged.size()-existing.size();
                if(added>0)getPreferences(0).edit().putString("bookmarks",new JSONArray(merged).toString()).apply();
                message(added==0?"No bookmarks added. Existing bookmarks were kept.":added+" bookmark(s) added. Existing bookmarks were kept.");
            });
        });
    }
    private void library(String key){
        List<String> list=entries(key);
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(key.equals("history")?"History":"Bookmarks").setItems(list.toArray(new String[0]),(d,i)->navigate(list.get(i))).setNegativeButton("Close",null);
        if(key.equals("bookmarks")&&!profiles.containsKey(active))dialog.setNeutralButton("Backup / restore",(d,i)->bookmarkBackupPanel());
        dialog.show();
    }
    private boolean webPage(){return active!=null&&!homeTabs.contains(active)&&https(active.getUrl());}
    private void dismissPanel(){if(panel!=null){panel.dismiss();panel=null;}}
    private void panel(View content,boolean expanded){
        dismissPanel();
        Dialog current=new Dialog(this);current.requestWindowFeature(Window.FEATURE_NO_TITLE);
        current.setContentView(content);current.show();panel=current;
        Window window=current.getWindow();
        if(window!=null){
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            window.setLayout(-1,expanded?-1:-2);window.setGravity(expanded?Gravity.FILL:Gravity.BOTTOM);
        }
    }
    private LinearLayout sheet(String title){
        LinearLayout bg=vertical();bg.setPadding(dp(10),dp(4),dp(10),dp(10));
        ScrollView sc=new ScrollView(this);
        sc.setFillViewport(false);
        bg.addView(sc,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout card=vertical();card.setBackground(shape(paper(),24));card.setPadding(dp(8),dp(8),dp(8),dp(8));sc.addView(card);
        TextView heading=label(title,18,ink());heading.setGravity(Gravity.CENTER);heading.setTypeface(null,Typeface.BOLD);card.addView(heading,new LinearLayout.LayoutParams(-1,dp(40)));
        panel(bg,false);return card;
    }
    private void menu(){
        LinearLayout card=sheet("Nexus GX Pro");
        LinearLayout first=new LinearLayout(this);card.addView(first);
        tile(first,"☆","Bookmarks",ACCENTS[0],()->{dismissPanel();library("bookmarks");});
        tile(first,"◷","History",ACCENTS[1],()->{dismissPanel();library("history");});
        tile(first,"↓","Downloads",ACCENTS[2],()->{dismissPanel();downloads();});
        tile(first,"◐","Themes",ACCENTS[3],this::themes);
        tile(first,"⊞","More tools",ACCENTS[4],this::toolsPanel);
        LinearLayout next=new LinearLayout(this);card.addView(next);
        tile(next,"★","Add bookmark",ACCENTS[0],()->{dismissPanel();if(profiles.containsKey(active)){message("Switch to a regular tab before saving bookmarks.");return;}if(webPage()){remember("bookmarks",active.getUrl());message("Bookmark saved");}else message("Open a page first.");});
        tile(next,"☾",night?"Light":"Night",ACCENTS[1],()->{dismissPanel();setNight(!night);});
        tile(next,"↻","Refresh",ACCENTS[2],()->{dismissPanel();if(webPage())active.reload();});
        tile(next,"□","Incognito",ACCENTS[3],()->{dismissPanel();open(true,null);});
        tile(next,"↗","Share",ACCENTS[4],()->{dismissPanel();sharePage();});
        LinearLayout footer=new LinearLayout(this);card.addView(footer);
        for(String key:new String[]{"Privacy shield","Settings","New tab","Close tab"}){
            TextView b=action(key,14,()->{if(key.equals("Settings"))settingsPanel();else if(key.equals("Privacy shield")){dismissPanel();privacyShield();}else {dismissPanel();if(key.equals("New tab"))open(false,null);else if(active!=null)redrawAfterClose(active);}});
            footer.addView(b,new LinearLayout.LayoutParams(0,dp(51),1));
        }
    }
    private void tileRow(LinearLayout content,String[] labels,String[] icons,Runnable[] actions){
        LinearLayout row=new LinearLayout(this);content.addView(row);
        for(int i=0;i<labels.length;i++)tile(row,icons[i],labels[i],ACCENTS[i%ACCENTS.length],actions[i]);
    }
    private void quickLinks(){
        LinearLayout card=sheet("More");
        for(int start=0;start<SITES.length;start+=4){
            LinearLayout row=new LinearLayout(this);card.addView(row);
            for(int i=start;i<Math.min(start+4,SITES.length);i++){
                final int k=i;tile(row,SITES[i].substring(0,1),SITES[i],ACCENTS[i%ACCENTS.length],()->{dismissPanel();navigate(URLS[k]);});
            }
            if(start+4>=SITES.length)tile(row,"+","Add site",accent(),()->{dismissPanel();addSite();});
        }
        List<String> custom=entries("shortcuts");if(!custom.isEmpty()){
            card.addView(action("Manage shortcuts",15,()->{dismissPanel();manageShortcuts();}));
            LinearLayout row=new LinearLayout(this);card.addView(row);
            for(String url:custom)tile(row,"↗",Uri.parse(url).getHost(),accent(),()->{dismissPanel();navigate(url);});
        }
    }
    private void manageShortcuts(){
        List<String> saved=entries("shortcuts");
        AlertDialog.Builder picker=new AlertDialog.Builder(this).setTitle("Manage shortcuts").setNegativeButton("Close",null);
        if(saved.isEmpty())picker.setMessage("No custom shortcuts. Use More > Add site to add one.");
        else picker.setItems(saved.toArray(new String[0]),(dialog,index)->{
            String url=saved.get(index);
            new AlertDialog.Builder(this).setTitle("Remove shortcut?").setMessage(url)
                .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,i)->{
                    List<String> current=entries("shortcuts");current.remove(url);
                    getPreferences(0).edit().putString("shortcuts",new JSONArray(current).toString()).apply();
                    manageShortcuts();
                }).show();
        });
        picker.show();
    }
    private void addSite(){
        EditText url=newEdit("https://example.com");new AlertDialog.Builder(this).setTitle("Add a site")
          .setView(url).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,i)->{
            String site=url.getText().toString().trim();if(!https(site)){message("Enter a valid HTTPS address.");return;}
            List<String> list=entries("shortcuts");list.remove(site);list.add(0,site);
            getPreferences(0).edit().putString("shortcuts",new JSONArray(list.subList(0,Math.min(4,list.size()))).toString()).apply();quickLinks();
          }).show();
    }
    private void toolsPanel(){
        LinearLayout card=sheet("More tools");
        tileRow(card,new String[]{blockImages?"Show images":"Speed mode","Data usage","Screenshot","Clipboard"},
            new String[]{"ϟ","◉","▣","▤"},new Runnable[]{
                ()->{dismissPanel();toggleImages();},()->{dismissPanel();dataUsage();},
                ()->{dismissPanel();page.postDelayed(this::saveScreenshot,170);},()->{dismissPanel();clipboard();}
            });
        tileRow(card,new String[]{"Notes","Save page",fullscreen?"Exit full screen":"Full screen","Find in page"},
            new String[]{"✎","↓","⤢","⌕"},new Runnable[]{
                ()->{dismissPanel();notes();},()->{dismissPanel();savePage();},
                ()->{dismissPanel();toggleFullscreen();},()->{dismissPanel();findInPage();}
            });
        tileRow(card,new String[]{"Reader mode",active!=null&&desktopTabs.contains(active)?"Mobile site":"Desktop site"},
            new String[]{"≡","▱"},new Runnable[]{()->{dismissPanel();readerMode();},()->{dismissPanel();toggleDesktopSite();}});
        tileRow(card,new String[]{"QR scanner","Translate text","AI Markaz"},new String[]{"▧","A↔","AI"},
            new Runnable[]{()->{dismissPanel();scanQr();},()->{dismissPanel();open(false,"https://translate.google.com/");},
                ()->{dismissPanel();open(false,"https://aimarkaz.xyz/");}});
        tileRow(card,new String[]{"Fit page","Page text","Read later"},
            new String[]{"⊡","Aa","☆"},new Runnable[]{()->{dismissPanel();fitPage();},
                ()->{dismissPanel();choosePageText();},()->{dismissPanel();readingList();}});
        card.addView(action("Cancel",16,this::dismissPanel));
    }
    @SuppressWarnings("deprecation")
    private void fitPage(){
        if(!webPage()){message("Open a website first.");return;}
        if(desktopTabs.contains(active)){toggleDesktopSite();return;}
        Float baseline = overviewScale.get(active);
        float current = active.getScale();
        if (baseline == null || !Float.isFinite(baseline) || baseline <= 0 || current <= 0) {
            message("Wait for the page to finish loading.");return;
        }
        float factor = Math.max(0.01f, Math.min(100f, baseline / current));
        if(Math.abs(factor - 1f) > 0.015f) active.zoomBy(factor);
        message("Page fit restored. Use Page text to adjust the text size.");
    }
    private int pageTextSize(){
        int saved=getPreferences(0).getInt(PAGE_TEXT_SIZE,DEFAULT_PAGE_TEXT_SIZE);
        for(int size:PAGE_TEXT_SIZES)if(size==saved)return size;
        return DEFAULT_PAGE_TEXT_SIZE;
    }
    private void choosePageText(){
        final int saved=pageTextSize();
        int selection=0;
        String[] options=new String[PAGE_TEXT_SIZES.length];
        for(int i=0;i<options.length;i++){
            int value=PAGE_TEXT_SIZES[i];
            options[i]=value+"%"+(value==DEFAULT_PAGE_TEXT_SIZE?" (Default)":value==100?" (Original)":"");
            if(value==saved)selection=i;
        }
        new AlertDialog.Builder(this).setTitle("Page text size").setSingleChoiceItems(options,selection,(dialog,index)->{
            int size=PAGE_TEXT_SIZES[index];
            getPreferences(0).edit().putInt(PAGE_TEXT_SIZE,size).apply();
            for(WebView w:tabs)w.getSettings().setTextZoom(size);
            dialog.dismiss();message("Page text: "+size+"%");
        }).setNegativeButton("Cancel",null).show();
    }
    private void readingList(){
        if (profiles.containsKey(active)) {message("Read later is unavailable in incognito.");return;}
        List<String> saved=entries(READING_LIST);
        boolean canSave=webPage();
        AlertDialog.Builder picker=new AlertDialog.Builder(this).setTitle("Read later").setNegativeButton("Close",null);
        if(canSave)picker.setPositiveButton("Save this page",(dialog,which)->{
            if(webPage()&&!profiles.containsKey(active)){
                remember(READING_LIST,active.getUrl());message("Saved on this device");
            }
        });
        if(saved.isEmpty())picker.setMessage("No saved pages. Open a website to add it.");
        else picker.setItems(saved.toArray(new String[0]),(dialog,which)->{
            String url=saved.get(which);
            if(!https(url))return;
            new AlertDialog.Builder(this).setTitle("Saved page").setMessage(url)
                .setPositiveButton("Open",(d,i)->navigate(url)).setNegativeButton("Cancel",null)
                .setNeutralButton("Remove",(d,i)->{
                    List<String> updated=entries(READING_LIST);updated.remove(url);
                    getPreferences(0).edit().putString(READING_LIST,new JSONArray(updated).toString()).apply();
                    message("Removed from Read later");
                }).show();
        });
        picker.show();
    }
    private void scanQr(){
        boolean privateMode=profiles.containsKey(active);
        GmsBarcodeScannerOptions options=new GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build();
        GmsBarcodeScanning.getClient(this,options).startScan()
          .addOnSuccessListener(this,result->{
              String value=result.getRawValue();
              if(value==null||value.trim().isEmpty()){message("No QR content found.");return;}
              String preview=value.length()>400?value.substring(0,400)+"…":value;
              AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("QR result").setMessage(preview).setNegativeButton("Close",null);
              if(value.length()<=4096&&https(value)&&Uri.parse(value).getUserInfo()==null){
                  dialog.setPositiveButton("Open HTTPS link",(d,i)->open(privateMode,value));
              }
              dialog.show();
          })
          .addOnFailureListener(this,error->message("QR scanner unavailable. Check Google Play services and try again."));
    }
    private void privacyCheck(){
        boolean activePage=active!=null;
        String isolated=activePage&&profiles.containsKey(active)?"Incognito tab uses a temporary WebView profile.":"Normal tab may keep browsing data on this device.";
        new AlertDialog.Builder(this).setTitle("Nexus privacy check")
            .setMessage("Nexus uses HTTPS for web pages and blocks mixed HTTP content. Android WebView Safe Browsing is requested.\n\n"
                +isolated+"\n\nThis screen does not scan sites, passwords or permissions. Android app settings show device permissions.")
            .setNeutralButton("App permissions",(d,i)->systemSettings(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))))
            .setNegativeButton("Close",null).setPositiveButton("Clear saved history",(d,i)->clearHistory()).show();
    }
    private void settingsPanel(){
        LinearLayout content=vertical();content.setBackgroundColor(paper());content.setPadding(dp(16),dp(8),dp(16),dp(10));
        content.addView(action("‹     Settings",21,this::dismissPanel));ScrollView sc=new ScrollView(this);content.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout rows=vertical();sc.addView(rows);
        setting(rows,"Check for updates",()->{dismissPanel();playUpdates.check(true);});
        if(!profiles.containsKey(active))setting(rows,"Bookmark backup / restore",()->{dismissPanel();bookmarkBackupPanel();});
        setting(rows,"Privacy check",()->{dismissPanel();privacyCheck();});
        setting(rows,"Set as default browser",this::defaultBrowser);
        setting(rows,"VPN settings",this::vpnSettings);
        setting(rows,blockTrackers?"Privacy shield · On":"Privacy shield · Off",()->{dismissPanel();privacyShield();});
        setting(rows,blockImages?"Speed mode · On":"Speed mode · Off",()->{toggleImages();settingsPanel();});
        setting(rows,getPreferences(0).getBoolean(RESTORE,false)?"Restore tabs · On":"Restore tabs · Off",()->{dismissPanel();toggleSessionRestore();});
        setting(rows,"Downloads",this::downloads);
        setting(rows,"Notification settings",()->systemSettings(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));
        setting(rows,"Search settings · "+ENGINES[engineIndex()],()->{dismissPanel();chooseEngine();});
        setting(rows,"Web search provider",()->{dismissPanel();configureWebSearch();});
        if(!profiles.containsKey(active))setting(rows,"Search suggestions",()->{dismissPanel();configureSearchAssist();});
        setting(rows,"Themes",this::themes);
        setting(rows,"Page text size · "+pageTextSize()+"%",()->{dismissPanel();choosePageText();});
        setting(rows,"Read later",()->{dismissPanel();readingList();});
        setting(rows,"Manage shortcuts",()->{dismissPanel();manageShortcuts();});
        setting(rows,"Clear browsing history",this::clearHistory);
        setting(rows,"About Nexus",()->new AlertDialog.Builder(this).setTitle("Nexus GX Pro").setMessage("RRR Tech Limited\nAndroid preview · based on Android System WebView").setPositiveButton("OK",null).show());
        panel(content,true);
    }
    private void setting(LinearLayout rows,String title,Runnable action){
        TextView row=action(title+"   ›",16,action);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(7),0,dp(7),0);
        rows.addView(row,new LinearLayout.LayoutParams(-1,dp(56)));View line=new View(this);
        line.setBackgroundColor(tint());rows.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
    }
    private void defaultBrowser(){
        RoleManager manager=getSystemService(RoleManager.class);
        if(manager==null||!manager.isRoleAvailable(RoleManager.ROLE_BROWSER)){message("Default browser settings are unavailable.");return;}
        if(manager.isRoleHeld(RoleManager.ROLE_BROWSER)){message("Nexus is already your default browser.");return;}
        systemSettings(manager.createRequestRoleIntent(RoleManager.ROLE_BROWSER));
    }
    private void systemSettings(Intent intent){try{startActivity(intent);}catch(ActivityNotFoundException e){message("This setting is unavailable on your device.");}}
    private void privacyShield(){
        WebView origin = webPage() ? active : null;
        TrackerBlocker.Tab tab = origin == null ? null : trackerTabs.get(origin);
        String host = tab == null ? "" : TrackerBlocker.host(Uri.parse(origin.getUrl()).getHost());
        boolean paused = tab != null && tab.paused(host);
        String state = !blockTrackers ? "Off" : paused ? "Paused on this site in this tab" : "On";
        AlertDialog.Builder shield = new AlertDialog.Builder(this).setTitle("Privacy shield · " + state)
            .setMessage("Blocks some third-party tracker requests in Nexus pages using a small offline list. "
                + "It does not block every tracker, cover other apps or act as a VPN."
                + (blockTrackers && !host.isEmpty() ? "\n\nIf " + host
                    + " stops working, pause the shield for this site in this tab. This exception ends when the tab closes." : ""))
            .setNegativeButton("Close", null)
            .setPositiveButton(blockTrackers ? "Turn off" : "Turn on", (d,i)->{
                blockTrackers = !blockTrackers;
                getPreferences(0).edit().putBoolean(TRACKER_BLOCKING,blockTrackers).apply();
                if (origin != null && origin == active && webPage()) origin.reload();
            });
        if (blockTrackers && !host.isEmpty()) shield.setNeutralButton(paused ? "Resume here" : "Pause here", (d,i)->{
            if (origin != active || !webPage() || !host.equals(TrackerBlocker.host(Uri.parse(origin.getUrl()).getHost()))) return;
            if (paused) tab.resume(host); else tab.pause(host);
            origin.reload();
        });
        shield.show();
    }
    private void vpnSettings(){
        new AlertDialog.Builder(this).setTitle("Android VPN settings")
            .setMessage("Nexus does not operate a VPN or route your traffic. You can manage a VPN you already use in Android Settings.")
            .setNegativeButton("Cancel",null).setPositiveButton("Open settings",(d,i)->systemSettings(new Intent(Settings.ACTION_VPN_SETTINGS))).show();
    }
    private void themes(){
        LinearLayout card=sheet("Themes");
        tileRow(card,new String[]{"Light","Night"},new String[]{"☀","☾"},new Runnable[]{()->{dismissPanel();setNight(false);},()->{dismissPanel();setNight(true);}});
        LinearLayout colors=new LinearLayout(this);card.addView(colors);String[] names={"Teal","Amber","Blue","Rose","Violet"};
        for(int i=0;i<names.length;i++){final int k=i;tile(colors,"●",names[i],ACCENTS[i],()->{dismissPanel();getPreferences(0).edit().putInt("accent",k).apply();show(active);});}
    }
    private void setNight(boolean value){night=value;getPreferences(0).edit().putBoolean("night",value).apply();applyColors();show(active);}
    private void toggleImages(){
        blockImages=!blockImages;getPreferences(0).edit().putBoolean("lite",blockImages).apply();
        for(WebView w:tabs)w.getSettings().setBlockNetworkImage(blockImages);
        if(webPage())active.reload();message(blockImages?"Image loading off":"Image loading on");
    }
    private void sharePage(){
        if(!webPage()){message("Open a page first.");return;}
        Intent share=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,active.getUrl());
        startActivity(Intent.createChooser(share,"Share link"));
    }
    private void clearHistory(){new AlertDialog.Builder(this).setMessage("Clear saved browsing history?")
        .setNegativeButton("Cancel",null).setPositiveButton("Clear",(a,b)->{getPreferences(0).edit().remove("history").apply();if(homeTabs.contains(active))show(active);}).show();}
    private void dataUsage(){
        int uid=android.os.Process.myUid();long received=TrafficStats.getUidRxBytes(uid),sent=TrafficStats.getUidTxBytes(uid);
        String value=received<0||sent<0?"Data statistics are unavailable on this device.":String.format(Locale.getDefault(),"Received: %.1f MB\nSent: %.1f MB\n\nNexus totals since this device restarted, across Wi-Fi and mobile data.",received/1000000.0,sent/1000000.0);
        new AlertDialog.Builder(this).setTitle("Data usage").setMessage(value).setPositiveButton("OK",null).show();
    }
    private void notes(){
        if(profiles.containsKey(active)){message("Open a normal tab to use saved notes.");return;}
        EditText field=new EditText(this);field.setHint("Your notes");field.setMinLines(4);field.setMaxLines(8);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(12000)});
        field.setText(getPreferences(0).getString("notes",""));
        new AlertDialog.Builder(this).setTitle("Notes · saved on this device").setView(field).setNegativeButton("Cancel",null)
           .setPositiveButton("Save",(d,i)->{getPreferences(0).edit().putString("notes",field.getText().toString()).apply();message("Note saved");}).show();
    }
    private void clipboard(){
        EditText field=newEdit("Long-press to paste text");
        new AlertDialog.Builder(this).setTitle("Clipboard").setView(field).setNegativeButton("Cancel",null)
            .setPositiveButton("Use in address bar",(d,i)->{if(homeTabs.contains(active)){homeSearch(field.getText().toString());}else{address.setText(field.getText().toString());address.requestFocus();}}).show();
    }
    private void homeSearch(String text){View home=page.getChildAt(0);if(home==null)return;EditText input=firstEdit(home);if(input!=null){input.setText(text);input.requestFocus();}}
    private EditText firstEdit(View v){if(v instanceof EditText)return(EditText)v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){EditText e=firstEdit(g.getChildAt(i));if(e!=null)return e;}}return null;}
    private void toggleFullscreen(){
        if(!webPage()){message("Open a page first.");return;}
        fullscreen=!fullscreen;applyColors();toolbar.setVisibility(fullscreen?View.GONE:View.VISIBLE);
        navigation.setVisibility(fullscreen?View.GONE:View.VISIBLE);
        if(fullscreen)message("Press Back to leave full screen");
    }
    private void findInPage(){
        if(!webPage()){message("Open a page first.");return;}
        EditText field=newEdit("Find text");new AlertDialog.Builder(this).setTitle("Find in page").setView(field)
            .setNegativeButton("Cancel",null).setPositiveButton("Find",(d,i)->{
            String text=field.getText().toString().trim();if(text.isEmpty())return;
            WebView target=active;target.findAllAsync(text);
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Find in page").setMessage(text).setNegativeButton("Previous",null)
                .setPositiveButton("Next",null).setNeutralButton("Done",null).create();
            dialog.setOnShowListener(x->{
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->target.findNext(true));
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->target.findNext(false));
            });
            dialog.setOnDismissListener(done->target.clearMatches());dialog.show();
        }).show();
    }
    private void saveScreenshot(){
        if(profiles.containsKey(active)){message("Screenshots are disabled from incognito tools.");return;}
        if(page.getWidth()==0||page.getHeight()==0)return;
        float scale=Math.min(1f,1600f/Math.max(page.getWidth(),page.getHeight()));
        Bitmap bitmap=Bitmap.createBitmap(Math.max(1,(int)(page.getWidth()*scale)),Math.max(1,(int)(page.getHeight()*scale)),Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);canvas.scale(scale,scale);page.draw(canvas);
        new Thread(()->{try{exportDownload("Nexus-screenshot-"+System.currentTimeMillis()+".png","image/png",out->bitmap.compress(Bitmap.CompressFormat.PNG,100,out));}
            finally{bitmap.recycle();}},"nexus-screenshot").start();
    }
    private void savePage(){
        if(!webPage()||profiles.containsKey(active)){message("Open an HTTPS page in a normal tab first.");return;}
        new AlertDialog.Builder(this).setTitle("Save page offline?")
            .setMessage("This saves an MHTML copy in Downloads. It may contain content or account details visible on the page.")
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,i)->{
                String name="Nexus-page-"+System.currentTimeMillis()+".mht";File temp=new File(getCacheDir(),name);
                active.saveWebArchive(temp.getAbsolutePath(),false,result->{
                    if(result==null){message("Page could not be saved.");return;}
                    new Thread(()->{try{exportDownload(name,"multipart/related",out->{
                        try(InputStream in=new FileInputStream(temp)){byte[] bytes=new byte[16384];int read;while((read=in.read(bytes))!=-1)out.write(bytes,0,read);return true;}
                    });}finally{temp.delete();}},"nexus-archive").start();
                });
            }).show();
    }
    private interface MediaWrite{boolean write(OutputStream out)throws IOException;}
    private void exportDownload(String name,String mime,MediaWrite write){
        Uri uri=null;boolean success=false;
        try{
            ContentValues values=new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME,name);values.put(MediaStore.MediaColumns.MIME_TYPE,mime);
            values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/Nexus");
            values.put(MediaStore.MediaColumns.IS_PENDING,1);
            uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
            if(uri==null)throw new IOException("No destination");
            try(OutputStream stream=getContentResolver().openOutputStream(uri)){
                if(stream==null||!write.write(stream))throw new IOException("Write failed");
            }
            ContentValues ready=new ContentValues();ready.put(MediaStore.MediaColumns.IS_PENDING,0);
            success=getContentResolver().update(uri,ready,null,null)>0;
        }catch(IOException|RuntimeException ignored){}finally{
            if(!success&&uri!=null){try{getContentResolver().delete(uri,null,null);}catch(RuntimeException ignored){}}
        }
        final boolean ok=success;runOnUiThread(()->message(ok?"Saved to Downloads / Nexus":"Could not save to Downloads."));
    }
    private void chooseEngine(){
        new AlertDialog.Builder(this).setTitle("Search engine").setSingleChoiceItems(ENGINES,engineIndex(),(d,index)->{
            getPreferences(0).edit().putInt("engine",index).apply();
            d.dismiss();
            if(homeTabs.contains(active))show(active);
        }).setNegativeButton("Cancel",null).show();
    }
    private void rememberTransfer(long id){
        List<Long> ids=transferIds();ids.remove(id);ids.add(0,id);
        getPreferences(0).edit().putString(TRANSFERS,new JSONArray(ids.subList(0,Math.min(100,ids.size()))).toString()).apply();
    }
    private List<Long> transferIds(){
        List<Long> ids=new ArrayList<>();
        try{JSONArray saved=new JSONArray(getPreferences(0).getString(TRANSFERS,"[]"));
            for(int n=0;n<Math.min(saved.length(),100);n++){
                long id=saved.optLong(n,-1);if(id>=0&&!ids.contains(id))ids.add(id);
            }
        }catch(org.json.JSONException ignored){}
        return ids;
    }
    private static final class Transfer {
        final long id, current, total;final int status,reason;final String title,source,mime;
        Transfer(long id,int status,int reason,long current,long total,String title,String source,String mime){
            this.id=id;this.status=status;this.reason=reason;this.current=current;this.total=total;
            this.title=title;this.source=source;this.mime=mime;
        }
        String detail(){
            switch(status){
                case DownloadManager.STATUS_SUCCESSFUL:return "Complete · "+TransferProgress.bytes(total>=0?total:current);
                case DownloadManager.STATUS_FAILED:return failure();
                case DownloadManager.STATUS_PAUSED:
                    String progress=" · "+TransferProgress.bytes(current)+" downloaded";
                    switch(reason){
                        case DownloadManager.PAUSED_WAITING_FOR_NETWORK:return "Waiting for a connection"+progress;
                        case DownloadManager.PAUSED_QUEUED_FOR_WIFI:return "Waiting for Wi-Fi"+progress;
                        case DownloadManager.PAUSED_WAITING_TO_RETRY:return "Android will retry when possible"+progress;
                        default:return "Android paused the download"+progress;
                    }
                case DownloadManager.STATUS_PENDING:return "Queued";
                case DownloadManager.STATUS_RUNNING:
                    int p=TransferProgress.percent(current,total);
                    return p<0?TransferProgress.bytes(current)+" downloaded":p+"% · "+TransferProgress.bytes(current)+" / "+TransferProgress.bytes(total);
                default:return "Status unavailable";
            }
        }
        private String failure(){
            switch(reason){
                case DownloadManager.ERROR_CANNOT_RESUME:return "Could not resume. Start a fresh copy.";
                case DownloadManager.ERROR_INSUFFICIENT_SPACE:return "Not enough storage. Free space before retrying.";
                case DownloadManager.ERROR_FILE_ALREADY_EXISTS:return "A file with this name already exists.";
                case DownloadManager.ERROR_FILE_ERROR:case DownloadManager.ERROR_DEVICE_NOT_FOUND:return "Download storage unavailable.";
                case DownloadManager.ERROR_HTTP_DATA_ERROR:return "The connection ended before the file finished.";
                case DownloadManager.ERROR_TOO_MANY_REDIRECTS:return "The link redirected too many times.";
                default:return reason>=400&&reason<=599?"Server error ("+reason+")":"Download failed.";
            }
        }
    }
    private boolean downloadLink(String link){
        if(!https(link)||link.length()>8192)return false;
        Uri uri=Uri.parse(link);
        return uri.getUserInfo()==null&&!link.matches("(?s).*\\s.*");
    }
    private void enterDownloadLink(){
        boolean privateTransfer=profiles.containsKey(active);
        EditText input=newEdit("https://example.com/file.pdf");
        if(privateTransfer)input.setImeOptions(input.getImeOptions()|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        new AlertDialog.Builder(this).setTitle("Download link")
            .setMessage("Paste a direct HTTPS file link. Some sites require you to download from their own page.")
            .setView(input).setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,i)->
                confirmDownload(input.getText().toString().trim(),null,null,privateTransfer)).show();
    }
    private String downloadFileName(String link,String disposition,String mime){
        String name=URLUtil.guessFileName(link,disposition,mime).replaceAll("[^\\p{L}\\p{N}._ -]","_").replaceFirst("^\\.+","");
        if(name.isEmpty()||name.trim().isEmpty())return "Nexus-download";
        if(name.length()<=100)return name;
        int dot=name.lastIndexOf('.');
        String extension=dot>0&&name.length()-dot<=16?name.substring(dot):"";
        return name.substring(0,100-extension.length()).trim()+extension;
    }
    private void confirmDownload(String link,String disposition,String mime,boolean privateTransfer){
        if(!downloadLink(link)){message("Enter a direct HTTPS file link without sign-in details.");return;}
        String name=downloadFileName(link,disposition,mime);
        new AlertDialog.Builder(this).setTitle("Save download?")
            .setMessage(name+"\n"+Uri.parse(link).getHost()+"\nFiles remain in Android Downloads.")
            .setNegativeButton("Cancel",null)
            .setNeutralButton("Unmetered only",(d,i)->enqueueDownload(link,name,mime,privateTransfer,true))
            .setPositiveButton("Save",(d,i)->enqueueDownload(link,name,mime,privateTransfer,false)).show();
    }
    private void enqueueDownload(String link,String name,String mime,boolean privateTransfer,boolean unmeteredOnly){
        enqueueDownload(link,name,mime,privateTransfer,unmeteredOnly,-1);
    }
    private void enqueueDownload(String link,String name,String mime,boolean privateTransfer,boolean unmeteredOnly,long replaced){
        try{
            DownloadManager manager=getSystemService(DownloadManager.class);
            if(manager==null){message("Downloads are unavailable on this device.");return;}
            DownloadManager.Request req=new DownloadManager.Request(Uri.parse(link));
            req.setTitle(name);
            req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,name);
            if(mime!=null&&!mime.isEmpty()&&!mime.contains("\r")&&!mime.contains("\n"))req.setMimeType(mime);
            req.setAllowedOverMetered(!unmeteredOnly);
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            long id=manager.enqueue(req);
            if(!privateTransfer){
                if(replaced>=0){List<Long> ids=transferIds();ids.remove(replaced);
                    getPreferences(0).edit().putString(TRANSFERS,new JSONArray(ids).toString()).apply();}
                rememberTransfer(id);
            }
            if(replaced>=0)downloads();
            message(privateTransfer?"Download queued. The file persists in Android Downloads.":"Download queued in Nexus Download Center.");
        }catch(RuntimeException e){message("Download could not be started.");}
    }
    private void enterMediaLinks(boolean chooseVersion){
        boolean privateTransfer=profiles.containsKey(active);
        EditText field=newEdit(chooseVersion?"720p MP4 | https://example.com/video.mp4":"One https:// file link per line");
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setMinLines(3);
        if(privateTransfer)field.setImeOptions(field.getImeOptions()|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24576)});
        AlertDialog input=new AlertDialog.Builder(this).setTitle(chooseVersion?"Choose source quality":"Batch download")
            .setMessage(chooseVersion?"Paste up to 10 versions the source offers, one per line: label | HTTPS link. Nexus does not convert or extract streams.":"Paste up to 10 direct HTTPS links, one per line. Review them before saving.")
            .setView(field).setNegativeButton("Cancel",null).setPositiveButton("Review",null).create();
        input.setOnShowListener(d->input.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            List<MediaLinks.Item> items;
            try {items=MediaLinks.parse(field.getText().toString(),chooseVersion);}
            catch(IllegalArgumentException invalid){field.setError(invalid.getMessage());return;}
            input.dismiss();
            if(chooseVersion){
                String[] choices=new String[items.size()];
                for(int i=0;i<items.size();i++)choices[i]=items.get(i).label+" · "+Uri.parse(items.get(i).url).getHost();
                new AlertDialog.Builder(this).setTitle("Available source versions").setItems(choices,(dlg,i)->
                    confirmDownload(items.get(i).url,null,null,privateTransfer)).setNegativeButton("Cancel",null).show();
            }else{
                StringBuilder review=new StringBuilder();
                ArrayList<String> names=new ArrayList<>();
                Set<String> used=new HashSet<>();
                for(MediaLinks.Item item:items){
                    String name=downloadFileName(item.url,null,null),original=name;int count=2;
                    while(!used.add(name.toLowerCase(Locale.ROOT))){
                        int dot=original.lastIndexOf('.');
                        name=dot>0?original.substring(0,dot)+" ("+(count++)+")"+original.substring(dot):original+" ("+(count++)+")";
                    }
                    names.add(name);review.append(name).append(" · ").append(Uri.parse(item.url).getHost()).append('\n');
                }
                review.append("\nFiles remain in Android Downloads.");
                new AlertDialog.Builder(this).setTitle("Save "+items.size()+" downloads?")
                    .setMessage(review.toString()).setNegativeButton("Cancel",null)
                    .setNeutralButton("Unmetered only",(dlg,i)->enqueueBatch(items,names,privateTransfer,true))
                    .setPositiveButton("Save",(dlg,i)->enqueueBatch(items,names,privateTransfer,false)).show();
            }
        }));
        input.show();
    }
    private void enqueueBatch(List<MediaLinks.Item> items,List<String> names,boolean privateTransfer,boolean unmeteredOnly){
        for(int i=0;i<items.size();i++)enqueueDownload(items.get(i).url,names.get(i),null,privateTransfer,unmeteredOnly);
        downloads();
    }
    private void mediaDownloadTools(){
        new AlertDialog.Builder(this).setTitle("Download tools")
            .setItems(new String[]{"Batch download","Choose source quality","Sort downloads"},(d,i)->{
                if(i<2)enterMediaLinks(i==1);
                else new AlertDialog.Builder(this).setTitle("Sort downloads").setSingleChoiceItems(
                    new String[]{"Newest first","Name","Size"},downloadSort,(dlg,k)->{downloadSort=k;dlg.dismiss();downloads();})
                    .setNegativeButton("Cancel",null).show();
            }).setNegativeButton("Close",null).show();
    }
    private void downloads(){
        LinearLayout parent=vertical();parent.setBackgroundColor(paper());parent.setPadding(dp(15),dp(10),dp(15),dp(10));
        parent.addView(action("‹     Download Center",21,this::dismissPanel));
        LinearLayout actions=new LinearLayout(this);parent.addView(actions);
        TextView refresh=action("Refresh",14,this::downloads);
        TextView all=action("Android Downloads",14,this::systemDownloads);
        TextView link=action("Download link",14,this::enterDownloadLink);
        actions.addView(refresh,new LinearLayout.LayoutParams(0,dp(48),1));
        actions.addView(all,new LinearLayout.LayoutParams(0,dp(48),1));
        actions.addView(link,new LinearLayout.LayoutParams(0,dp(48),1));
        parent.addView(action("Download tools",14,this::mediaDownloadTools),new LinearLayout.LayoutParams(-1,dp(42)));
        TextView hint=label("Android continues queued transfers in the background and retries when possible. Some servers do not allow resuming. Files remain in Android Downloads.",13,muted());
        hint.setPadding(dp(8),dp(8),dp(8),dp(12));parent.addView(hint);
        ScrollView scroll=new ScrollView(this);parent.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout rows=vertical();scroll.addView(rows);
        rows.addView(label("Checking downloads…",14,muted()));
        panel(parent,true);Dialog opened=panel;
        List<Long> ids=transferIds();
        DownloadManager dm=getSystemService(DownloadManager.class);
        new Thread(()->{
            final Map<Long,Transfer> results=new HashMap<>();
            boolean available=dm!=null;
            if(available&&!ids.isEmpty()){
                long[] keys=new long[ids.size()];for(int n=0;n<keys.length;n++)keys[n]=ids.get(n);
                try(Cursor c=dm.query(new DownloadManager.Query().setFilterById(keys))){
                    if(c==null)available=false;
                    else while(c.moveToNext()){
                        long id=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
                        if(!ids.contains(id))continue;
                        String name=c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));
                        results.put(id,new Transfer(id,c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                            c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)),
                            c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                            c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),name==null||name.isEmpty()?"Download":name,
                            c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)),
                            c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE))));
                    }
                }catch(RuntimeException ignored){available=false;}
            }
            final boolean read=available;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed()||panel!=opened||!opened.isShowing())return;
                rows.removeAllViews();
                if(!read){rows.addView(label("Download Center unavailable. Try Android Downloads.",14,muted()));return;}
                if(results.isEmpty()){rows.addView(label("No recent Nexus downloads. Older files may be in Android Downloads.",14,muted()));return;}
                ArrayList<Transfer> ordered=new ArrayList<>();
                for(long id:ids){Transfer t=results.get(id);if(t!=null)ordered.add(t);}
                if(downloadSort==1)ordered.sort(Comparator.comparing(t->t.title,String.CASE_INSENSITIVE_ORDER));
                if(downloadSort==2)ordered.sort(Comparator.comparingLong((Transfer t)->t.total).reversed());
                for(Transfer t:ordered){
                    LinearLayout row=vertical();row.setPadding(dp(10),dp(7),dp(10),dp(3));row.setBackground(shape(tint(),14));
                    LinearLayout.LayoutParams space=new LinearLayout.LayoutParams(-1,-2);space.bottomMargin=dp(8);rows.addView(row,space);
                    TextView title=label(t.title,16,ink());title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);row.addView(title);
                    row.addView(label(t.detail(),13,muted()));
                    int percent=TransferProgress.percent(t.current,t.total);
                    if(t.status==DownloadManager.STATUS_RUNNING&&percent>=0){
                        ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgress(percent);
                        row.addView(progress,new LinearLayout.LayoutParams(-1,dp(5)));
                    }
                    if(t.status==DownloadManager.STATUS_SUCCESSFUL){
                        row.addView(action("Open file",13,()->openTransfer(dm,t.id)));
                        row.addView(action("File options",13,()->downloadFileOptions(dm,t)));
                    }
                    if(!profiles.containsKey(active)&&t.status==DownloadManager.STATUS_FAILED&&t.source!=null&&downloadLink(t.source))
                        row.addView(action("Retry from start",13,()->retryTransfer(t)));
                    if(t.status==DownloadManager.STATUS_PENDING||t.status==DownloadManager.STATUS_RUNNING||t.status==DownloadManager.STATUS_PAUSED)
                        row.addView(action("Cancel download",13,()->cancelTransfer(dm,t)));
                }
            });
        },"nexus-downloads").start();
    }
    private void retryTransfer(Transfer t){
        // Recover only the source held by Android for this tracked regular transfer.
        // No source URI or credentials are copied into Nexus preferences.
        if(!downloadLink(t.source))return;
        String safe=downloadFileName(t.source,"attachment; filename=\""+t.title.replace("\"","")+"\"",t.mime);
        int dot=safe.lastIndexOf('.');
        String ext=dot>0&&safe.length()-dot<=16?safe.substring(dot):"";
        String stem=ext.isEmpty()?safe:safe.substring(0,dot);
        String suffix="-retry-"+Long.toString(System.currentTimeMillis(),36);
        // Use a new destination so a previously saved file is never overwritten.
        String name=stem.substring(0,Math.min(stem.length(),100-ext.length()-suffix.length())).trim()+suffix+ext;
        new AlertDialog.Builder(this).setTitle("Start a fresh copy?")
            .setMessage(Uri.parse(t.source).getHost()+"\nThis starts at zero and saves as "+name+".")
            .setNegativeButton("Cancel",null)
            .setNeutralButton("Unmetered only",(d,i)->enqueueDownload(t.source,name,t.mime,false,true,t.id))
            .setPositiveButton("Start",(d,i)->enqueueDownload(t.source,name,t.mime,false,false,t.id)).show();
    }
    private void downloadFileOptions(DownloadManager dm,Transfer t){
        try {
            Uri uri=dm.getUriForDownloadedFile(t.id);
            String mime=dm.getMimeTypeForDownloadedFile(t.id);
            if(uri==null||!"content".equals(uri.getScheme())){message("File is unavailable.");return;}
            boolean media=mime!=null&&(mime.startsWith("video/")||mime.startsWith("audio/"));
            String[] actions=media?new String[]{"Play offline","Share file","Save renamed copy"}:new String[]{"Share file","Save renamed copy"};
            new AlertDialog.Builder(this).setTitle(t.title).setItems(actions,(d,i)->{
                if(media&&i==0)playDownloadedMedia(uri,t.title);
                else if(i==actions.length-1)saveRenamedCopy(uri,t.title,mime);
                else {
                    Intent share=new Intent(Intent.ACTION_SEND).setType(mime==null?"application/octet-stream":mime);
                    share.putExtra(Intent.EXTRA_STREAM,uri);
                    share.setClipData(ClipData.newUri(getContentResolver(),"Nexus download",uri));
                    share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try{startActivity(Intent.createChooser(share,"Share downloaded file"));}
                    catch(RuntimeException notAvailable){message("Could not share this file.");}
                }
            }).setNegativeButton("Close",null).show();
        }catch(RuntimeException e){message("File is unavailable.");}
    }
    private void saveRenamedCopy(Uri uri,String title,String mime){
        if(renameSource!=null){message("Finish the current file picker first.");return;}
        String type=mime!=null&&mime.matches("[a-zA-Z0-9.+_-]+/[a-zA-Z0-9.+_-]+")?mime:"application/octet-stream";
        Intent picker=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type);
        picker.putExtra(Intent.EXTRA_TITLE,title);
        renameSource=uri;
        try{startActivityForResult(picker,SAVE_RENAMED_DOWNLOAD);}
        catch(RuntimeException e){renameSource=null;message("A save location could not be opened.");}
    }
    @Override protected void onSaveInstanceState(Bundle saved){
        super.onSaveInstanceState(saved);
        if(renameSource!=null)saved.putString("download_copy_source",renameSource.toString());
    }
    private void finishRenamedCopy(int result,Intent data){
        Uri source=renameSource;renameSource=null;
        Uri target=data==null?null:data.getData();
        if(result!=RESULT_OK||source==null||target==null)return;
        if(!"content".equals(source.getScheme())||!"content".equals(target.getScheme())||source.equals(target)){
            message("Pick a new file location.");return;
        }
        android.content.ContentResolver resolver=getApplicationContext().getContentResolver();
        message("Saving a copy. The original stays unchanged.");
        new Thread(()->{
            boolean copied=false;
            try(InputStream in=resolver.openInputStream(source);OutputStream out=resolver.openOutputStream(target,"w")){
                if(in==null||out==null)throw new IOException("File unavailable");
                byte[] buf=new byte[65536];int length;
                while((length=in.read(buf))!=-1)out.write(buf,0,length);
                out.flush();copied=true;
            }catch(IOException|RuntimeException e){copied=false;}
            final boolean done=copied;
            runOnUiThread(()->{if(!isDestroyed())message(done?"Renamed copy saved.":"Copy failed. Check the destination for a partial copy; the original is unchanged.");});
        },"nexus-download-copy").start();
    }
    private void playDownloadedMedia(Uri uri,String title){
        LinearLayout body=vertical();body.setBackgroundColor(paper());body.setPadding(dp(12),dp(8),dp(12),dp(12));
        body.addView(action("‹     "+title,16,this::downloads));
        TextView state=label("Preparing local file…",14,muted());body.addView(state);
        VideoView video=new VideoView(this);
        body.addView(video,new LinearLayout.LayoutParams(-1,0,1));
        MediaController controller=new MediaController(this);controller.setAnchorView(video);video.setMediaController(controller);
        body.addView(action("Show playback controls",14,()->controller.show()));
        panel(body,true);Dialog playing=panel;offlinePlayer=video;
        playing.setOnDismissListener(d->{video.stopPlayback();if(offlinePlayer==video)offlinePlayer=null;});
        video.setOnPreparedListener(player->{state.setText("Playing a saved local file");video.start();controller.show();});
        video.setOnErrorListener((player,what,extra)->{state.setText("This file format cannot play here. Try Open file in Downloads.");return true;});
        video.setVideoURI(uri);
    }
    private void openTransfer(DownloadManager dm,long id){
        try{
            Uri uri=dm.getUriForDownloadedFile(id);
            if(uri==null||!"content".equals(uri.getScheme())){message("File is unavailable. Check Android Downloads.");return;}
            String mime=dm.getMimeTypeForDownloadedFile(id);
            Intent open=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime==null?"application/octet-stream":mime);
            open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(open,"Open downloaded file"));
        }catch(RuntimeException e){message("Could not open this file. Check Android Downloads.");}
    }
    private void cancelTransfer(DownloadManager dm,Transfer t){
        new AlertDialog.Builder(this).setTitle("Cancel download?")
            .setMessage("This stops the download and removes any downloaded copy of this transfer.")
            .setNegativeButton("Keep",null).setPositiveButton("Cancel download",(d,i)->{
                try{
                    if(dm.remove(t.id)>0){List<Long> ids=transferIds();ids.remove(t.id);
                        getPreferences(0).edit().putString(TRANSFERS,new JSONArray(ids).toString()).apply();}
                    downloads();
                }catch(RuntimeException e){message("Could not cancel this download.");}
            }).show();
    }
    private void systemDownloads(){
        try{startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS));}
        catch(ActivityNotFoundException e){message("This device does not provide a Downloads screen.");}
    }
    private void toggleDesktopSite(){
        if(!webPage()){message("Open an HTTPS page first.");return;}
        if(desktopTabs.remove(active)){
            active.getSettings().setUserAgentString(null);
            message("Mobile layout requested");
        }else{
            String desktop=TransferProgress.desktopUserAgent(WebSettings.getDefaultUserAgent(this));
            if(desktop.isEmpty()){message("Desktop layout is unavailable with this WebView.");return;}
            desktopTabs.add(active);active.getSettings().setUserAgentString(desktop);
            message("Desktop layout requested; sites can still adapt to your screen");
        }
        active.reload();
    }
    private void readerMode(){
        if(!webPage()){message("Open an article first.");return;}
        WebView origin=active;String url=origin.getUrl();
        String js="(function(){const main=document.querySelector('article, [role=main], main');"
                +"if(!main)return null;return {t:(document.title||'Reader mode').slice(0,160),"
                +"b:(main.innerText||'').trim().slice(0,50000)};})()";
        origin.evaluateJavascript(js,raw->{
            if(isFinishing()||isDestroyed()||origin!=active||!webPage()||!Objects.equals(url,origin.getUrl()))return;
            try{
                JSONObject value=new JSONObject(raw==null?"null":raw);
                String article=value.optString("b","");
                if(article.length()<120){message("Reader mode did not find enough article text.");return;}
                showArticle(value.optString("t","Reader mode"),article);
            }catch(org.json.JSONException ignored){message("Reader mode is unavailable for this page.");}
        });
    }
    private void showArticle(String title,String text){
        LinearLayout body=vertical();body.setBackgroundColor(paper());body.setPadding(dp(17),dp(12),dp(17),dp(10));
        body.addView(action("‹     Reader mode",20,this::dismissPanel));
        ScrollView scroll=new ScrollView(this);body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout content=vertical();scroll.addView(content);
        TextView header=label(title,26,ink());header.setTypeface(null,Typeface.BOLD);header.setPadding(0,dp(8),0,dp(13));content.addView(header);
        TextView article=label(text,18,ink());article.setLineSpacing(dp(6),1f);article.setTextIsSelectable(true);content.addView(article);
        LinearLayout controls=new LinearLayout(this);body.addView(controls);
        controls.addView(action("A−",16,()->article.setTextSize(Math.max(14,article.getTextSize()/getResources().getDisplayMetrics().scaledDensity-2))),new LinearLayout.LayoutParams(0,dp(48),1));
        controls.addView(action("A+",16,()->article.setTextSize(Math.min(32,article.getTextSize()/getResources().getDisplayMetrics().scaledDensity+2))),new LinearLayout.LayoutParams(0,dp(48),1));
        panel(body,true);
    }
    private void updateNavigation(){
        if(active==null)return;
        boolean home=homeTabs.contains(active);
        backButton.setEnabled(!home||tabs.size()>1);
        forwardButton.setEnabled(home?https(active.getUrl()):active.canGoForward());
    }
    private void back(){
        if(active==null)return;
        if(fullscreen){toggleFullscreen();return;}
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
    @Override protected void onResume(){super.onResume();if(playUpdates!=null)playUpdates.resume();}
    @Override protected void onPause(){if(offlinePlayer!=null&&offlinePlayer.isPlaying())offlinePlayer.pause();if(playUpdates!=null)playUpdates.pause();saveSession();super.onPause();}
    protected void onDestroy(){bookmarkIo.shutdownNow();if(playUpdates!=null)playUpdates.close();searchQueue.shutdownNow();webSearchQueue.shutdownNow();assistQueue.shutdownNow();dismissPanel();for(WebView w:new ArrayList<>(tabs))close(w);super.onDestroy();}
}
