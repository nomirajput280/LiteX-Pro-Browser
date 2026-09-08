package com.litex.pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litex.pro.ui.theme.*

data class SpeedDialItem(val title:String,val url:String,val icon:androidx.compose.ui.graphics.vector.ImageVector)

@Composable
fun HomeScreen(onSearch:(String)->Unit,onOpenUrl:(String)->Unit,onOpenHistory:()->Unit={},onOpenBookmarks:()->Unit={},onOpenPrivacy:()->Unit={},onOpenDownloads:()->Unit={},onOpenAI:()->Unit={},onOpenVPN:()->Unit={},onOpenAIFriends:()->Unit={}){
    var q by remember{mutableStateOf("")}
    val sites=listOf(SpeedDialItem("Google","https://www.google.com",Icons.Default.Search),SpeedDialItem("YouTube","https://www.youtube.com",Icons.Default.PlayCircle),SpeedDialItem("Facebook","https://www.facebook.com",Icons.Default.Public),SpeedDialItem("Instagram","https://www.instagram.com",Icons.Default.PhotoCamera),SpeedDialItem("Wikipedia","https://www.wikipedia.org",Icons.Default.MenuBook),SpeedDialItem("Reddit","https://www.reddit.com",Icons.Default.Forum),SpeedDialItem("X","https://x.com",Icons.Default.Tag),SpeedDialItem("ChatGPT","https://chatgpt.com",Icons.Default.AutoAwesome),SpeedDialItem("Perplexity","https://www.perplexity.ai",Icons.Default.AutoAwesome),SpeedDialItem("QuiCite","https://quicite.ai",Icons.Default.School),SpeedDialItem("Amazon","https://www.amazon.com",Icons.Default.ShoppingCart),SpeedDialItem("News","https://news.google.com",Icons.Default.Newspaper))
    val tools=listOf("Downloads" to Icons.Default.Download,"History" to Icons.Default.History,"Bookmarks" to Icons.Default.Bookmarks,"Privacy" to Icons.Default.PrivacyTip,"AI Browser" to Icons.Default.AutoAwesome,"AI Friends" to Icons.Default.People,"VPN" to Icons.Default.VpnKey,"Downloader" to Icons.Default.Link)
    Column(Modifier.fillMaxSize().background(DeepBlack).padding(16.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("LiteX Pro",color=PureWhite,fontSize=28.sp,fontWeight=FontWeight.Bold);Text("Fast. Private. AI-powered.",color=NeonCyan,fontSize=13.sp)};IconButton(onClick=onOpenPrivacy){Icon(Icons.Default.Shield,null,tint=NeonCyan)}}
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(q,{q=it},Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Search or enter URL",color=SoftGray)},leadingIcon={Icon(Icons.Default.Search,null,tint=NeonCyan)},trailingIcon={IconButton(onClick={if(q.isNotBlank())onSearch(q)}){Icon(Icons.Default.ArrowForward,null,tint=NeonCyan)}},keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(imeAction=androidx.compose.ui.text.input.ImeAction.Go),keyboardActions=androidx.compose.foundation.text.KeyboardActions(onGo={if(q.isNotBlank())onSearch(q)}),colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=NeonCyan,unfocusedBorderColor=Color(0xFF333333),focusedTextColor=PureWhite,unfocusedTextColor=PureWhite,cursorColor=NeonCyan),shape=RoundedCornerShape(22.dp))
        Spacer(Modifier.height(14.dp));Text("Quick access",color=PureWhite,fontWeight=FontWeight.SemiBold);Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(columns=GridCells.Fixed(4),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.height(270.dp)){items(sites){s->Card(onClick={onOpenUrl(s.url)},colors=CardDefaults.cardColors(containerColor=DarkSurface),shape=RoundedCornerShape(14.dp)){Column(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(s.icon,null,tint=NeonCyan,modifier=Modifier.size(28.dp));Text(s.title,color=PureWhite,fontSize=11.sp,maxLines=1)}}}}
        Spacer(Modifier.height(12.dp));Text("LiteX tools",color=PureWhite,fontWeight=FontWeight.SemiBold);Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(columns=GridCells.Fixed(3),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.height(220.dp)){items(tools){(name,icon)->val click={when(name){"Downloads"->onOpenDownloads();"History"->onOpenHistory();"Bookmarks"->onOpenBookmarks();"Privacy"->onOpenPrivacy();"AI Browser"->onOpenAI();"AI Friends"->onOpenAIFriends();"VPN"->onOpenVPN();else->onOpenDownloads()}};Card(onClick=click,colors=CardDefaults.cardColors(containerColor=DarkSurface),shape=RoundedCornerShape(14.dp)){Column(Modifier.fillMaxWidth().padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(icon,null,tint=NeonCyan,modifier=Modifier.size(25.dp));Text(name,color=PureWhite,fontSize=11.sp,textAlign=TextAlign.Center)}}}}
        Spacer(Modifier.height(10.dp));Text("Private tabs • resumable downloads • real WireGuard VPN • per-site permissions • multi-provider AI",color=SoftGray,fontSize=11.sp,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
    }
}
