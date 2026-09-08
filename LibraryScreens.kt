package com.litex.pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litex.pro.browser.SitePermissionStore
import com.litex.pro.data.BrowserDataStore
import com.litex.pro.data.AIChatStore
import com.litex.pro.ui.theme.*

@Composable
fun HistoryScreen(onOpen:(String)->Unit,onBack:()->Unit){
    val context=LocalContext.current;val store=remember{BrowserDataStore.getInstance(context)};var q by remember{mutableStateOf("")};var list by remember{mutableStateOf(store.history())}
    Column(Modifier.fillMaxSize().background(DeepBlack).padding(16.dp)){
        TopTitle("History",onBack)
        OutlinedTextField(q,{q=it},Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Search history",color=SoftGray)},leadingIcon={Icon(Icons.Default.Search,null)},colors=darkField())
        Spacer(Modifier.height(10.dp));Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){TextButton(onClick={store.clearHistory();list=store.history()}){Text("Clear all")}}
        LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp)){items(if(q.isBlank())list else store.searchHistory(q),key={it.url}){e->LibraryRow(e.title.ifBlank{e.url},e.url,{onOpen(e.url)},{store.deleteHistoryUrl(e.url);list=store.history()})}}
    }
}

@Composable
fun BookmarksScreen(onOpen:(String)->Unit,onBack:()->Unit){
    val context=LocalContext.current;val store=remember{BrowserDataStore.getInstance(context)};var q by remember{mutableStateOf("")};var list by remember{mutableStateOf(store.bookmarks())};var folder by remember{mutableStateOf("All")};var addFolder by remember{mutableStateOf(false)};var newFolder by remember{mutableStateOf("")};var folders by remember{mutableStateOf(store.bookmarkFolders())}
    Column(Modifier.fillMaxSize().background(DeepBlack).padding(16.dp)){
        TopTitle("Bookmarks",onBack)
        OutlinedTextField(q,{q=it},Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Search bookmarks",color=SoftGray)},leadingIcon={Icon(Icons.Default.Search,null)},colors=darkField())
        Spacer(Modifier.height(8.dp));Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){AssistChip(onClick={folder="All"},label={Text("All")});folders.forEach{f->AssistChip(onClick={folder=f},label={Text(f,maxLines=1,overflow=TextOverflow.Ellipsis)})};IconButton(onClick={addFolder=true}){Icon(Icons.Default.CreateNewFolder,null,tint=NeonCyan)}}
        LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp)){items((if(q.isBlank())list else store.searchBookmarks(q)).filter{folder=="All"||it.folder==folder},key={it.url}){e->LibraryRow(e.title.ifBlank{e.url},e.url,{onOpen(e.url)},{store.removeBookmark(e.url);list=store.bookmarks()},star=e.favorite)}}
    }
    if(addFolder)AlertDialog(onDismissRequest={addFolder=false},title={Text("New bookmark folder")},text={OutlinedTextField(newFolder,{newFolder=it},singleLine=true,label={Text("Folder name")})},confirmButton={TextButton(onClick={if(store.createBookmarkFolder(newFolder)){folders=store.bookmarkFolders();folder=newFolder.trim();addFolder=false;newFolder=""}}){Text("Create")}},dismissButton={TextButton(onClick={addFolder=false}){Text("Cancel")}})
}

@Composable
fun PrivacyScreen(onBack:()->Unit){
    val context=LocalContext.current;val store=remember{BrowserDataStore.getInstance(context)};val perms=remember{SitePermissionStore.getInstance(context)};var refresh by remember{mutableIntStateOf(0)};val stats=remember(refresh){store.privacyStats()};val entries=remember(refresh){perms.entries()}
    Column(Modifier.fillMaxSize().background(DeepBlack).padding(16.dp)){
        TopTitle("Privacy Manager",onBack)
        Text("Protection statistics",color=NeonCyan,fontSize=15.sp);Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){StatCard("Blocked",stats.blockedRequests.toString(),Modifier.weight(1f));StatCard("Trackers",stats.trackerRequests.toString(),Modifier.weight(1f));StatCard("Permissions",stats.permissionPrompts.toString(),Modifier.weight(1f));StatCard("HTTPS",stats.secureNavigations.toString(),Modifier.weight(1f))}
        Spacer(Modifier.height(18.dp));Text("Per-site permissions",color=NeonCyan,fontSize=15.sp);Spacer(Modifier.height(6.dp))
        if(entries.isEmpty())Text("No site permissions have been granted yet.",color=SoftGray)
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(entries,key={it.host}){e->Card(colors=CardDefaults.cardColors(containerColor=DarkSurface)){Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(e.host,color=PureWhite);Text(e.permissions.filterValues{it}.keys.joinToString(", ").ifBlank{"No saved permissions"},color=SoftGray,fontSize=12.sp)}};IconButton(onClick={perms.revoke(e.host);refresh++}){Icon(Icons.Default.DeleteSweep,null,tint=Color.Red)}}}}
        Spacer(Modifier.height(12.dp));Button(onClick={perms.clear();refresh++},colors=ButtonDefaults.buttonColors(containerColor=DarkSurface)){Text("Revoke all saved site permissions",color=PureWhite)}
    }
}

@Composable
fun AIHistoryScreen(onBack:()->Unit){
    val context=LocalContext.current;val store=remember{AIChatStore.getInstance(context)};var chats by remember{mutableStateOf(store.chats())}
    Column(Modifier.fillMaxSize().background(DeepBlack).padding(16.dp)){TopTitle("AI Chat History",onBack);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){TextButton(onClick={store.clear();chats=emptyList()}){Text("Clear all")}};LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(chats,key={it.id}){c->Card(colors=CardDefaults.cardColors(containerColor=DarkSurface)){Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(c.title.ifBlank{"Untitled chat"},color=PureWhite);Text(c.pageUrl,color=SoftGray,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis);Text("${c.messages.size} messages",color=SoftGray,fontSize=11.sp)}};IconButton(onClick={store.delete(c.id);chats=store.chats()}){Icon(Icons.Default.Delete,null,tint=Color.Red)}}}}}
}

@Composable private fun TopTitle(title:String,onBack:()->Unit){Row(Modifier.fillMaxWidth().padding(bottom=12.dp),verticalAlignment=Alignment.CenterVertically){IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=PureWhite)};Text(title,color=PureWhite,fontSize=22.sp)} }
@Composable private fun LibraryRow(title:String,url:String,onOpen:()->Unit,onDelete:()->Unit,star:Boolean=false){Card(colors=CardDefaults.cardColors(containerColor=DarkSurface)){Row(Modifier.fillMaxWidth().clickable(onClick=onOpen).padding(12.dp),verticalAlignment=Alignment.CenterVertically){Icon(if(star)Icons.Default.Star else Icons.Default.Public,null,tint=NeonCyan);Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(title,color=PureWhite,maxLines=1,overflow=TextOverflow.Ellipsis);Text(url,color=SoftGray,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)};IconButton(onClick=onDelete){Icon(Icons.Default.DeleteOutline,null,tint=SoftGray)}}}}
@Composable private fun StatCard(label:String,value:String,modifier:Modifier){Card(modifier,colors=CardDefaults.cardColors(containerColor=DarkSurface)){Column(Modifier.padding(12.dp)){Text(value,color=PureWhite,fontSize=20.sp);Text(label,color=SoftGray,fontSize=11.sp)}}}
@Composable private fun darkField()=OutlinedTextFieldDefaults.colors(focusedBorderColor=NeonCyan,unfocusedBorderColor=Color(0xFF333333),focusedTextColor=PureWhite,unfocusedTextColor=PureWhite,cursorColor=NeonCyan)
