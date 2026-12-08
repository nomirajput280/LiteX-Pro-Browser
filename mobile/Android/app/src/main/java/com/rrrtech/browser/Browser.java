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
import java.util.*;

public class Browser extends Activity {
    private final List<WebView> tabs = new ArrayList<>();
    private final Map<WebView,String> profiles = new HashMap<>();
    private FrameLayout page;
    private EditText address;
    private ProgressBar progress;
    private Button count;
    private WebView active;
    private boolean blockImages;
    private static final String[] ENGINES = {"Google", "Bing", "DuckDuckGo", "Brave", "Yahoo", "Ecosia"};
    private static final String[] SEARCH = {"https://www.google.com/search?q=", "https://www.bing.com/search?q=", "https://duckduckgo.com/?q=", "https://search.brave.com/search?q=", "https://search.yahoo.com/search?p=", "https://www.ecosia.org/search?q="};
    private static final String[] SITES = {"Facebook", "Instagram", "YouTube", "TikTok"};
    private static final String[] URLS = {"https://www.facebook.com", "https://www.instagram.com", "https://www.youtube.com", "https://www.tiktok.com"};
    private String engine(){return SEARCH[getPreferences(0).getInt("engine", 0)];}
    private String home(){return engine().split("\\?",2)[0].replaceAll("/search$", "/");}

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
        setContentView(root);
        if (supportsProfiles()) {
            ProfileStore store=ProfileStore.getInstance();
            for(String name:store.getAllProfileNames()) if(name.startsWith("rrr-private-")) store.deleteProfile(name);
        }
        String first=getIntent().getDataString();
        open(false,https(first)?first:home());
    }
    private boolean supportsProfiles(){return WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE);}
    private Button button(LinearLayout row,String name,Runnable action){
        Button b=new Button(this); b.setText(name); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setOnClickListener(v->action.run()); row.addView(b); return b;
    }
    private boolean https(String s){if(s==null)return false; Uri u=Uri.parse(s); return "https".equalsIgnoreCase(u.getScheme()) && u.getHost()!=null;}
    private void navigate(String s){
        s=s.trim(); if(s.isEmpty())return;
        if(!https(s)) s=s.matches("[A-Za-z0-9.-]+\\.[A-Za-z]{2,}([/:?#][^ ]*)?")?"https://"+s:engine()+Uri.encode(s);
        active.loadUrl(s); active.requestFocus();
    }
    private void open(boolean privateMode,String url){
        if(tabs.size()>=16){message("Close a tab first (16 open).");return;}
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
            public void onPageStarted(WebView v,String url,Bitmap icon){if(v==active)address.setText(url);}
            public void onPageFinished(WebView v,String url){
                if(v==active)address.setText(url);
                if(!profiles.containsKey(v)&&https(url)) remember("history",url);
            }
        });
        w.setWebChromeClient(new WebChromeClient(){
            public void onProgressChanged(WebView v,int n){if(v==active){progress.setProgress(n);progress.setVisibility(n==100?View.INVISIBLE:View.VISIBLE);}}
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
        tabs.add(w);show(w);w.loadUrl(url);
    }
    private void show(WebView w){
        if(active!=null)active.onPause();page.removeAllViews();active=w;page.addView(w);w.onResume();
        count.setText((profiles.containsKey(w)?"P ":"")+tabs.size());address.setText(w.getUrl());
        progress.setProgress(w.getProgress());progress.setVisibility(w.getProgress()==100?View.INVISIBLE:View.VISIBLE);
    }
    private void close(WebView w){
        tabs.remove(w);if(w==active){page.removeAllViews();active=null;}w.stopLoading();w.destroy();
        String profile=profiles.remove(w);if(profile!=null)ProfileStore.getInstance().deleteProfile(profile);
    }
    private void chooseTab(){
        String[] names=new String[tabs.size()];for(int i=0;i<names.length;i++){WebView w=tabs.get(i);names[i]=(profiles.containsKey(w)?"Private · ":"")+(w.getTitle()==null?"Loading":w.getTitle());}
        new AlertDialog.Builder(this).setTitle("Tabs").setItems(names,(d,i)->show(tabs.get(i))).setPositiveButton("New tab",(d,i)->open(false,home())).setNeutralButton("Private",(d,i)->open(true,home())).show();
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
        new AlertDialog.Builder(this).setTitle(key.equals("history")?"History":"Bookmarks").setItems(list.toArray(new String[0]),(d,i)->active.loadUrl(list.get(i))).setNegativeButton("Close",null).show();
    }
    private void menu(){
        String[] options={"New tab","Private tab","Close tab","Forward","Reload","Bookmark page","Bookmarks","History","Downloads","Find in page",blockImages?"Show images":"Save data · block images","Share link","Clear history","Search engine","Quick links"};
        new AlertDialog.Builder(this).setTitle("Nexus GX Pro").setItems(options,(d,i)->{
            switch(i){
                case 0:open(false,home());break;
                case 1:open(true,home());break;
                case 2:close(active);if(tabs.isEmpty())open(false,home());else show(tabs.get(tabs.size()-1));break;
                case 3:if(active.canGoForward())active.goForward();break;
                case 4:active.reload();break;
                case 5:if(https(active.getUrl())){remember("bookmarks",active.getUrl());message("Bookmark saved");}break;
                case 6:library("bookmarks");break;
                case 7:library("history");break;
                case 8:startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS));break;
                case 9:EditText term=new EditText(this);new AlertDialog.Builder(this).setTitle("Find text").setView(term).setPositiveButton("Find",(a,b)->active.findAllAsync(term.getText().toString())).show();break;
                case 10:blockImages=!blockImages;getPreferences(0).edit().putBoolean("lite",blockImages).apply();for(WebView w:tabs)w.getSettings().setBlockNetworkImage(blockImages);active.reload();break;
                case 11:Intent share=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,active.getUrl());startActivity(Intent.createChooser(share,"Share link"));break;
                case 13:new AlertDialog.Builder(this).setTitle("Search engine").setItems(ENGINES,(dialog,index)->getPreferences(0).edit().putInt("engine",index).apply()).show();break;
                case 14:new AlertDialog.Builder(this).setTitle("Quick links").setItems(SITES,(dialog,index)->active.loadUrl(URLS[index])).show();break;
                case 12:new AlertDialog.Builder(this).setMessage("Clear saved browsing history?").setNegativeButton("Cancel",null).setPositiveButton("Clear",(a,b)->getPreferences(0).edit().remove("history").apply()).show();break;
            }
        }).show();
    }
    private void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    public void onBackPressed(){if(active.canGoBack())active.goBack();else if(tabs.size()>1){close(active);show(tabs.get(tabs.size()-1));}else super.onBackPressed();}
    protected void onDestroy(){for(WebView w:new ArrayList<>(tabs))close(w);super.onDestroy();}
}
