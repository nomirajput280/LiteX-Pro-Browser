package com.litex.pro.ui.screens

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litex.pro.ai.AIProvider
import com.litex.pro.data.BrowserDataStore
import com.litex.pro.data.AIChatStore
import com.litex.pro.browser.SitePermissionStore
import com.litex.pro.data.PreferencesManager
import com.litex.pro.ui.theme.*

@Composable
fun SettingsScreen(onOpenHistory:()->Unit={},onOpenBookmarks:()->Unit={},onOpenPrivacy:()->Unit={},onOpenAIHistory:()->Unit={},onOpenVPN:()->Unit={}){
    val context=LocalContext.current;val prefs=remember{PreferencesManager.getInstance(context)};var dataSaver by remember{mutableStateOf(prefs.dataSaverEnabled)};var ads by remember{mutableStateOf(prefs.adBlockerEnabled)};var vpn by remember{mutableStateOf(prefs.vpnEnabled)};var cloud by remember{mutableStateOf(prefs.cloudBoost)};var notify by remember{mutableStateOf(prefs.notificationsEnabled)};var threads by remember{mutableIntStateOf(prefs.maxThreads)};var concurrent by remember{mutableIntStateOf(prefs.maxConcurrentDownloads)};var search by remember{mutableStateOf(prefs.searchEngine)};var language by remember{mutableStateOf(prefs.language)};var theme by remember{mutableStateOf(if(prefs.darkMode)"Dark" else "Light")};var ai by remember{mutableStateOf(prefs.aiAssistantEnabled)};var provider by remember{mutableStateOf(prefs.selectedAIProvider)};var showKeys by remember{mutableStateOf(false)}
    Column(Modifier.fillMaxSize().background(DeepBlack).verticalScroll(rememberScrollState()).padding(16.dp)){
        Text("Settings",color=PureWhite,fontSize=26.sp,fontWeight=FontWeight.Bold);Text("LiteX Pro control center",color=SoftGray,fontSize=12.sp);Spacer(Modifier.height(16.dp))
        SettingsSection("Ad Settings"){SettingsSwitch(Icons.Default.Block,"Ad & Tracker Blocking","Block known advertising and tracking requests",ads){ads=it;prefs.adBlockerEnabled=it}}
        SettingsSection("Default Browser"){SettingsItem(Icons.Default.Language,"Set as Default Browser","Use Android's browser role selector",true){requestDefaultBrowser(context)}}
        SettingsSection("VPN Settings"){SettingsItem(Icons.Default.VpnKey,"VPN Manager",if(prefs.vpnConfig.isBlank())"Free + Premium WireGuard VPN profiles" else "${prefs.vpnProfileName} • ${prefs.vpnTier}",true,onOpenVPN);SettingsSwitch(Icons.Default.Shield,"VPN enabled","Actual encrypted tunnel only when connected",vpn){vpn=it;prefs.vpnEnabled=it}}
        SettingsSection("Browsing Settings"){SettingsSwitch(Icons.Default.DataUsage,"Data Saver","Lazy-load media and reduce unnecessary page work",dataSaver){dataSaver=it;prefs.dataSaverEnabled=it};SettingsItem(Icons.Default.Search,"Search Engine",search,true){search=when(search){"Google"->"Bing";"Bing"->"DuckDuckGo";else->"Google"};prefs.searchEngine=search};SettingsItem(Icons.Default.DarkMode,"Theme",theme,true){theme=when(theme){"Dark"->"System";"System"->"Light";else->"Dark"};prefs.darkMode=theme=="Dark"}}
        SettingsSection("Download Settings"){SettingsItem(Icons.Default.Speed,"Connection Threads","$threads parallel range threads per download",true){threads=when(threads){1->2;2->4;4->8;8->16;else->1};prefs.maxThreads=threads};SettingsItem(Icons.Default.Queue,"Queue Concurrency","$concurrent simultaneous downloads",true){concurrent=if(concurrent>=4)1 else concurrent+1;prefs.maxConcurrentDownloads=concurrent};SettingsItem(Icons.Default.Folder,"Storage","Public Android Downloads/LiteX Pro",false,null)}
        SettingsSection("Notification Settings"){SettingsSwitch(Icons.Default.Notifications,"Download Notifications","Foreground download progress and completion",notify){notify=it;prefs.notificationsEnabled=it}}
        SettingsSection("Social Media Downloader Settings"){SettingsItem(Icons.Default.Download,"Direct Media Downloader","Paste a direct media/file URL. Site terms and permissions still apply.",true){/* Downloads screen is the working destination */};SettingsItem(Icons.Default.FolderOpen,"Download History","Open Downloads manager from the Downloads tab",true){}}
        SettingsSection("Themes"){SettingsItem(Icons.Default.Palette,"Appearance",theme,true){theme=if(theme=="Dark")"System" else "Dark";prefs.darkMode=theme=="Dark"}}
        SettingsSection("Cloud Boost"){SettingsSwitch(Icons.Default.CloudQueue,"Cloud Boost","Optimize browser data locally; no traffic is sent to a third-party proxy by this switch",cloud){cloud=it;prefs.cloudBoost=it}}
        SettingsSection("Language"){SettingsItem(Icons.Default.Translate,"Language",language,true){language=when(language){"English"->"Urdu";"Urdu"->"Hindi";else->"English"};prefs.language=language}}
        SettingsSection("Records & Library"){SettingsItem(Icons.Default.History,"History","Search and delete individual entries",true,onOpenHistory);SettingsItem(Icons.Default.Bookmarks,"Bookmarks","Folders and favorites",true,onOpenBookmarks);SettingsItem(Icons.Default.PrivacyTip,"Privacy Manager","Permissions and privacy statistics",true,onOpenPrivacy);SettingsItem(Icons.Default.AutoAwesome,"AI Chat History","Saved browser AI conversations",true,onOpenAIHistory);SettingsItem(Icons.Default.DeleteSweep,"Clear Records","Clear history, bookmarks, AI chats and saved site permissions",true){
    BrowserDataStore.getInstance(context).clearAll()
    SitePermissionStore.getInstance(context).clear()
    AIChatStore.getInstance(context).clear()
}}
        SettingsSection("AI Browser"){SettingsSwitch(Icons.Default.AutoAwesome,"AI Assistant","Page summary, Ask about page and selected-text AI",ai){ai=it;prefs.aiAssistantEnabled=it};AIProvider.entries.forEach{p->Row(Modifier.fillMaxWidth().clickable{provider=p.id;prefs.selectedAIProvider=p.id}.padding(10.dp),verticalAlignment=Alignment.CenterVertically){RadioButton(provider==p.id,{provider=p.id;prefs.selectedAIProvider=p.id},colors=RadioButtonDefaults.colors(selectedColor=NeonCyan));Column(Modifier.weight(1f)){Text(p.displayName,color=PureWhite);Text(if(prefs.getApiKey(p.id).isBlank())"API key not configured" else "API key saved on device",color=SoftGray,fontSize=11.sp)}}};TextButton(onClick={showKeys=!showKeys}){Icon(Icons.Default.Key,null);Spacer(Modifier.width(6.dp));Text(if(showKeys)"Hide API keys" else "Manage API keys")};if(showKeys)AIKeys(prefs)}
        SettingsSection("Account"){SettingsItem(Icons.Default.AccountCircle,"Account","Guest mode • local data only",false,null);SettingsItem(Icons.Default.Login,"Sign in","Account sync can be enabled later",false,null)}
        SettingsSection("About LiteX Pro"){SettingsItem(Icons.Default.Info,"Version","5.1.0 Launch Candidate",false,null);SettingsItem(Icons.Default.Security,"Privacy architecture","No browsing history is uploaded by LiteX Pro core",false,null)}
        Spacer(Modifier.height(30.dp))
    }
}

@Composable private fun AIKeys(prefs:PreferencesManager){AIProvider.entries.forEach{p->
    var key by remember(p.id){mutableStateOf(prefs.getApiKey(p.id))}
    var model by remember(p.id){mutableStateOf(prefs.getAIModel(p.id))}
    OutlinedTextField(key,{key=it;prefs.setApiKey(p.id,it)},Modifier.fillMaxWidth().padding(8.dp),singleLine=true,label={Text("${p.displayName} API key")},visualTransformation=PasswordVisualTransformation(),colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=NeonCyan,unfocusedBorderColor=Color(0xFF333333),focusedTextColor=PureWhite,unfocusedTextColor=PureWhite))
    OutlinedTextField(model,{model=it;prefs.setAIModel(p.id,it)},Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=4.dp),singleLine=true,label={Text("${p.displayName} model ID")},colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=NeonCyan,unfocusedBorderColor=Color(0xFF333333),focusedTextColor=PureWhite,unfocusedTextColor=PureWhite))
}}
@Composable private fun SettingsSection(title:String,content:@Composable ColumnScope.()->Unit){Column(Modifier.padding(bottom=14.dp)){Text(title,color=NeonCyan,fontSize=14.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(bottom=7.dp));Card(colors=CardDefaults.cardColors(containerColor=DarkSurface),shape=RoundedCornerShape(14.dp)){Column(Modifier.padding(6.dp),content=content)}}}
@Composable private fun SettingsSwitch(icon:ImageVector,title:String,subtitle:String,checked:Boolean,onCheckedChange:(Boolean)->Unit){Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically){Icon(icon,null,tint=NeonCyan,modifier=Modifier.size(23.dp));Spacer(Modifier.width(14.dp));Column(Modifier.weight(1f)){Text(title,color=PureWhite,fontWeight=FontWeight.Medium);Text(subtitle,color=SoftGray,fontSize=11.sp)};Switch(checked,onCheckedChange,colors=SwitchDefaults.colors(checkedThumbColor=PureWhite,checkedTrackColor=NeonCyan))}}
@Composable private fun SettingsItem(icon:ImageVector,title:String,subtitle:String,arrow:Boolean,onClick:(()->Unit)?){Row(Modifier.fillMaxWidth().then(if(onClick!=null)Modifier.clickable{onClick()}else Modifier).padding(10.dp),verticalAlignment=Alignment.CenterVertically){Icon(icon,null,tint=NeonCyan,modifier=Modifier.size(23.dp));Spacer(Modifier.width(14.dp));Column(Modifier.weight(1f)){Text(title,color=PureWhite,fontWeight=FontWeight.Medium);Text(subtitle,color=SoftGray,fontSize=11.sp)};if(arrow)Icon(Icons.Default.ChevronRight,null,tint=SoftGray)}}
private fun requestDefaultBrowser(context:Context){if(Build.VERSION.SDK_INT>=29){val rm=context.getSystemService(RoleManager::class.java);if(rm.isRoleAvailable(RoleManager.ROLE_BROWSER)&&!rm.isRoleHeld(RoleManager.ROLE_BROWSER)){(context as? Activity)?.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_BROWSER),991)}}}
