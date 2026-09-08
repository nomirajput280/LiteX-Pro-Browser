package com.litex.pro.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litex.pro.browser.*
import com.litex.pro.data.BrowserDataStore
import com.litex.pro.download.DownloadManager
import com.litex.pro.ui.theme.*
import com.litex.pro.utils.AdBlocker
import java.util.UUID

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(initialUrl:String,onBack:()->Unit,dataSaverEnabled:Boolean=true,adBlockEnabled:Boolean=true,aiEnabled:Boolean=true,searchEngine:String="Google",onOpenHistory:()->Unit={},onOpenBookmarks:()->Unit={},onOpenPrivacy:()->Unit={},onOpenDownloads:()->Unit={},onOpenAIHistory:()->Unit={}){
    val context=LocalContext.current;val activity=context as? Activity;val data=remember{BrowserDataStore.getInstance(context)};val session=remember{TabSessionStore.getInstance(context)};val permissions=remember{SitePermissionStore.getInstance(context)};DownloadManager.initialize(context)
    val restored=remember{session.restore()};val initialTabs=remember(initialUrl){restored.first.ifEmpty{listOf(BrowserTab(UUID.randomUUID().toString(),BrowserUrl.normalize(initialUrl,searchEngine)))}}
    var tabs by remember{mutableStateOf(initialTabs)};var sitePrompt by remember{mutableStateOf<Pair<String,List<String>>?>(null)};var siteDecision by remember{mutableStateOf<((Boolean)->Unit)?>(null)};var activeId by remember{mutableStateOf(restored.second?.takeIf{tabs.any{x->x.id==it}}?:tabs.first().id)}
    var input by remember{mutableStateOf(tabs.first{it.id==activeId}.url)};var title by remember{mutableStateOf(tabs.first{it.id==activeId}.title)};var progress by remember{mutableIntStateOf(0)};var loading by remember{mutableStateOf(false)};var canBack by remember{mutableStateOf(false)};var canForward by remember{mutableStateOf(false)};var desktop by remember{mutableStateOf(false)};var menu by remember{mutableStateOf(false)};var tabsDialog by remember{mutableStateOf(false)};var aiSheet by remember{mutableStateOf(false)};var pageText by remember{mutableStateOf("")};var find by remember{mutableStateOf("")};var showFind by remember{mutableStateOf(false)}
    val views=remember{mutableStateMapOf<String,WebView>()}
    fun active()=tabs.first{it.id==activeId}
    fun persist(){session.save(tabs,activeId)}
    fun updateTab(id:String,url:String?=null,newTitle:String?=null){tabs=tabs.map{if(it.id==id)it.copy(url=url?:it.url,title=newTitle?:it.title)else it};if(id==activeId){url?.let{input=it};newTitle?.let{title=it}};persist()}
    fun navigate(raw:String){val url=BrowserUrl.normalize(raw,searchEngine);input=url;views[activeId]?.loadUrl(url);updateTab(activeId,url=url)}
    fun newTab(incognito:Boolean=false){val t=BrowserTab(UUID.randomUUID().toString(),"https://www.google.com","New Tab",incognito);tabs=tabs+t;activeId=t.id;input=t.url;title=t.title;loading=true;persist()}
    fun closeTab(id:String){val v=views.remove(id);v?.stopLoading();v?.destroy();val next=tabs.filterNot{it.id==id};if(next.isEmpty()){newTab();return};tabs=next;if(activeId==id){activeId=next.last().id;input=next.last().url;title=next.last().title;views[activeId]?.let{canBack=it.canGoBack();canForward=it.canGoForward()}};persist()}
    DisposableEffect(Unit){
        BrowserPermissionBridge.setPromptListener { host, types, decide -> sitePrompt=host to types; siteDecision=decide }
        onDispose { BrowserPermissionBridge.setPromptListener(null); views.values.forEach{it.stopLoading();it.destroy()}; views.clear(); persist() }
    }

    Column(Modifier.fillMaxSize().background(DeepBlack)){
        Row(Modifier.fillMaxWidth().background(DarkSurface).padding(horizontal=2.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick={if(canBack)views[activeId]?.goBack() else onBack()}){Icon(Icons.Default.ArrowBack,"Back",tint=PureWhite)}
            OutlinedTextField(value=input,onValueChange={input=it},modifier=Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(25.dp)),singleLine=true,keyboardOptions=KeyboardOptions(imeAction=ImeAction.Go),keyboardActions=KeyboardActions(onGo={navigate(input)}),leadingIcon={Icon(if(active().incognito)Icons.Default.VisibilityOff else Icons.Default.Security,null,tint=if(active().incognito)Amber else NeonCyan)},trailingIcon={IconButton(onClick={navigate(input)}){Icon(Icons.Default.ArrowForward,null,tint=NeonCyan)}},colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=NeonCyan,unfocusedBorderColor=Color(0xFF30363D),focusedTextColor=PureWhite,unfocusedTextColor=PureWhite,cursorColor=NeonCyan))
            IconButton(onClick={tabsDialog=true}){Icon(Icons.Default.Tab,"Tabs",tint=NeonCyan)};IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"More",tint=PureWhite)}
        }
        if(loading)LinearProgressIndicator(progress={progress/100f},modifier=Modifier.fillMaxWidth(),color=NeonCyan,trackColor=DarkSurface)
        Box(Modifier.weight(1f).fillMaxWidth()){
            tabs.forEach{tab->val activeTab=tab.id==activeId;AndroidView(factory={ctx->WebView(ctx).apply{
                layoutParams=ViewGroup.LayoutParams(-1,-1);settings.javaScriptEnabled=true;settings.domStorageEnabled=true;settings.databaseEnabled=true;settings.loadsImagesAutomatically=true;settings.loadWithOverviewMode=true;settings.useWideViewPort=true;settings.builtInZoomControls=true;settings.displayZoomControls=false;settings.mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW;settings.allowFileAccess=false;settings.allowContentAccess=false;settings.allowFileAccessFromFileURLs=false;settings.allowUniversalAccessFromFileURLs=false;settings.javaScriptCanOpenWindowsAutomatically=false;settings.setSupportMultipleWindows(false);settings.mediaPlaybackRequiresUserGesture=true;settings.safeBrowsingEnabled=true;settings.userAgentString=settings.userAgentString+" LiteXPro/5.1.0";CookieManager.getInstance().setAcceptThirdPartyCookies(this,!tab.incognito);if(tab.incognito){settings.cacheMode=WebSettings.LOAD_NO_CACHE;clearHistory();clearCache(true)}
                webViewClient=object:WebViewClient(){override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean{val u=request.url;if(u.scheme.equals("http",true)||u.scheme.equals("https",true))return false;return try{ctx.startActivity(Intent(Intent.ACTION_VIEW,u));true}catch(_:Exception){true}}
                    override fun onPageStarted(view:WebView,url:String,favicon:Bitmap?){loading=true;progress=0;input=url;updateTab(tab.id,url=url);if(url.startsWith("https://"))data.incrementSecureNavigation()}
                    override fun onPageFinished(view:WebView,url:String){loading=false;progress=100;canBack=view.canGoBack();canForward=view.canGoForward();input=url;updateTab(tab.id,url=url,newTitle=view.title?:("New Tab"));if(!tab.incognito)data.addHistory(url,view.title?:url);if(dataSaverEnabled)view.evaluateJavascript(DATA_SAVER_JS,null)}
                    override fun onReceivedError(view:WebView,request:WebResourceRequest,error:WebResourceError){if(request.isForMainFrame)loading=false}
                    override fun shouldInterceptRequest(view:WebView,request:WebResourceRequest):WebResourceResponse?{if(adBlockEnabled&&AdBlocker.isAd(request.url.toString())){data.incrementBlocked(AdBlocker.isAdHost(request.url.host));return WebResourceResponse("text/plain","utf-8",null)};return super.shouldInterceptRequest(view,request)}
                }
                webChromeClient=object:WebChromeClient(){override fun onProgressChanged(view:WebView,newProgress:Int){if(tab.id==activeId)progress=newProgress};override fun onPermissionRequest(req:PermissionRequest){val host=Uri.parse(req.origin.toString()).host.orEmpty();if(tab.incognito){req.deny()}else if(activity!=null){BrowserPermissionBridge.request(activity,req,host)}else req.deny()};override fun onReceivedTitle(view:WebView,newTitle:String){if(tab.id==activeId){title=newTitle;updateTab(tab.id,newTitle=newTitle)}}}
                setDownloadListener{url,userAgent,contentDisposition,mimeType,_->{val name=URLUtil.guessFileName(url,contentDisposition,mimeType);DownloadManager.addDownload(ctx,url,name,mimeType);Toast.makeText(ctx,"Added to download queue",Toast.LENGTH_SHORT).show()}}
                views[tab.id]=this;visibility=if(activeTab)View.VISIBLE else View.GONE;loadUrl(tab.url)
            }},update={v->v.visibility=if(activeTab)View.VISIBLE else View.GONE;v.settings.userAgentString=if(desktop)DESKTOP_UA else v.settings.userAgentString.replace(" LiteXPro/5.1.0","")+" LiteXPro/5.1.0"},modifier=Modifier.fillMaxSize())}
        }
        Row(Modifier.fillMaxWidth().height(58.dp).background(DarkSurface),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){IconButton(onClick={if(canBack)views[activeId]?.goBack()}){Icon(Icons.Default.ArrowBack,null,tint=if(canBack) PureWhite else Color.DarkGray)};IconButton(onClick={if(canForward)views[activeId]?.goForward()}){Icon(Icons.Default.ArrowForward,null,tint=if(canForward)PureWhite else Color.DarkGray)};IconButton(onClick={views[activeId]?.loadUrl("https://www.google.com")}){Icon(Icons.Default.Home,null,tint=PureWhite)};IconButton(onClick={views[activeId]?.reload()}){Icon(Icons.Default.Refresh,null,tint=NeonCyan)};IconButton(onClick={newTab(false)}){Icon(Icons.Default.Add,null,tint=NeonCyan)};IconButton(onClick={onOpenDownloads}){Icon(Icons.Default.Download,null,tint=PureWhite)}}
    }

    DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
        DropdownMenuItem(text={Text("New Tab")},leadingIcon={Icon(Icons.Default.Add,null)},onClick={newTab();menu=false})
        DropdownMenuItem(text={Text("New Incognito Tab")},leadingIcon={Icon(Icons.Default.VisibilityOff,null)},onClick={newTab(true);menu=false})
        DropdownMenuItem(text={Text(if(desktop)"Mobile Site" else "Desktop Site")},leadingIcon={Icon(Icons.Default.DesktopWindows,null)},onClick={desktop=!desktop;views[activeId]?.reload();menu=false})
        DropdownMenuItem(text={Text(if(data.isBookmarked(input))"Remove Bookmark" else "Add Bookmark")},leadingIcon={Icon(if(data.isBookmarked(input))Icons.Default.BookmarkRemove else Icons.Default.BookmarkAdd,null)},onClick={if(data.isBookmarked(input))data.removeBookmark(input)else data.addBookmark(input,title);menu=false})
        DropdownMenuItem(text={Text("History")},leadingIcon={Icon(Icons.Default.History,null)},onClick={onOpenHistory();menu=false})
        DropdownMenuItem(text={Text("Bookmarks")},leadingIcon={Icon(Icons.Default.Bookmarks,null)},onClick={onOpenBookmarks();menu=false})
        DropdownMenuItem(text={Text("Privacy Manager")},leadingIcon={Icon(Icons.Default.PrivacyTip,null)},onClick={onOpenPrivacy();menu=false})
        DropdownMenuItem(text={Text("Downloads")},leadingIcon={Icon(Icons.Default.Download,null)},onClick={onOpenDownloads();menu=false})
        DropdownMenuItem(text={Text("Find in Page")},leadingIcon={Icon(Icons.Default.FindInPage,null)},onClick={showFind=true;menu=false})
        DropdownMenuItem(text={Text("AI: Page Summary / Ask")},leadingIcon={Icon(Icons.Default.AutoAwesome,null)},onClick={views[activeId]?.evaluateJavascript("(function(){return document.body.innerText.substring(0,24000)})()") {pageText=it.orEmpty().removeSurrounding("\"").replace("\\\"","\"");aiSheet=true};menu=false})
        DropdownMenuItem(text={Text("AI: Selected Text")},leadingIcon={Icon(Icons.Default.AutoAwesomeMotion,null)},onClick={views[activeId]?.evaluateJavascript("(function(){return window.getSelection?window.getSelection().toString():''})()") {pageText="Selected text:\n"+it.orEmpty().removeSurrounding("\"").replace("\\\"","\"");aiSheet=true};menu=false})
        DropdownMenuItem(text={Text("AI Chat History")},leadingIcon={Icon(Icons.Default.HistoryEdu,null)},onClick={onOpenAIHistory();menu=false})
        DropdownMenuItem(text={Text("Share Page")},leadingIcon={Icon(Icons.Default.Share,null)},onClick={context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,input)},"Share with"));menu=false})
        DropdownMenuItem(text={Text("Clear browsing data")},leadingIcon={Icon(Icons.Default.DeleteSweep,null)},onClick={data.clearAll();views.values.forEach{it.clearHistory();it.clearCache(true)};session.clear();Toast.makeText(context,"Browsing data cleared",Toast.LENGTH_SHORT).show();menu=false})
    }
    if(tabsDialog)AlertDialog(onDismissRequest={tabsDialog=false},title={Text("LiteX Pro • ${tabs.size} tabs")},text={LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp)){items(tabs,key={it.id}){t->Card(colors=CardDefaults.cardColors(containerColor=if(t.id==activeId)DarkSurface else Color(0xFF15191E)),modifier=Modifier.fillMaxWidth().clickable{activeId=t.id;input=t.url;title=t.title;views[t.id]?.let{canBack=it.canGoBack();canForward=it.canGoForward()};tabsDialog=false}){Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically){Icon(if(t.incognito)Icons.Default.VisibilityOff else Icons.Default.Tab,null,tint=if(t.incognito)Amber else NeonCyan);Spacer(Modifier.width(8.dp));Column(Modifier.weight(1f)){Text(t.title,maxLines=1,overflow=TextOverflow.Ellipsis);Text(t.url,maxLines=1,overflow=TextOverflow.Ellipsis,color=SoftGray,fontSize=11.sp)}};IconButton(onClick={closeTab(t.id)}){Icon(Icons.Default.Close,null)}}}}},confirmButton={TextButton(onClick={newTab();tabsDialog=false}){Text("New tab")}})

    sitePrompt?.let { (host, types) ->
        AlertDialog(
            onDismissRequest = { siteDecision?.invoke(false); sitePrompt=null; siteDecision=null },
            title = { Text("Site permission") },
            text = { Text("${host} is requesting ${types.joinToString(" and ")}. Allow this site?\n\nYou can revoke the saved site permission later from Privacy Manager.") },
            confirmButton = { TextButton(onClick={ siteDecision?.invoke(true); sitePrompt=null; siteDecision=null }) { Text("Allow") } },
            dismissButton = { TextButton(onClick={ siteDecision?.invoke(false); sitePrompt=null; siteDecision=null }) { Text("Block") } }
        )
    }
    if(showFind)AlertDialog(onDismissRequest={showFind=false},title={Text("Find in page")},text={OutlinedTextField(value=find,onValueChange={find=it},singleLine=true)},confirmButton={TextButton(onClick={views[activeId]?.findAllAsync(find);showFind=false}){Text("Find")}})
    if(aiSheet)ModalBottomSheet(onDismissRequest={aiSheet=false},containerColor=DeepBlack){AIAssistantBottomSheet(pageTitle=title.ifBlank{input},pageUrl=input,pageContent=pageText,onDismiss={aiSheet=false})}
}

private const val DESKTOP_UA="Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Safari/537.36 LiteXPro/5.1.0"
private const val DATA_SAVER_JS="""(function(){document.querySelectorAll('img').forEach(function(i){i.loading='lazy';});document.querySelectorAll('video').forEach(function(v){v.preload='metadata';});})();"""
