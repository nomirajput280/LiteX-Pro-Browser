package com.litex.pro

import android.Manifest
import android.app.Activity
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.litex.pro.browser.BrowserPermissionBridge
import com.litex.pro.data.PreferencesManager
import com.litex.pro.download.DownloadManager
import com.litex.pro.ui.screens.*
import com.litex.pro.ui.theme.*

class MainActivity:ComponentActivity(){
    private var incomingUrl by mutableStateOf<String?>(null)
    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){super.onRequestPermissionsResult(requestCode,permissions,grantResults);BrowserPermissionBridge.onResult(this,requestCode,grantResults)}
    override fun onNewIntent(intent: android.content.Intent?) {
        super.onNewIntent(intent)
        this.intent = intent
        incomingUrl = intent?.data?.toString() ?: intent?.getStringExtra(android.content.Intent.EXTRA_TEXT)
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState);enableEdgeToEdge();DownloadManager.initialize(this);DownloadManager.resumePending(this);requestRuntimePermissions()
        incomingUrl = intent?.data?.toString() ?: intent?.getStringExtra(android.content.Intent.EXTRA_TEXT)
        setContent{val prefs=remember{PreferencesManager.getInstance(this)};LiteXProTheme(prefs.darkMode){LiteXProApp(incomingUrl,prefs)}}
    }
    private fun requestRuntimePermissions(){if(Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)ActivityCompat.requestPermissions(this,arrayOf(Manifest.permission.POST_NOTIFICATIONS),901);if(Build.VERSION.SDK_INT<=28&&ContextCompat.checkSelfPermission(this,Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED)ActivityCompat.requestPermissions(this,arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),902)}
}

sealed class Screen(val route:String,val title:String,val icon:ImageVector){object Home:Screen("home","Home",Icons.Default.Home);object Downloads:Screen("downloads","Downloads",Icons.Default.Download);object Videos:Screen("videos","Tools",Icons.Default.Build);object Settings:Screen("settings","Settings",Icons.Default.Settings);object Browser:Screen("browser","Browser",Icons.Default.Public);object History:Screen("history","History",Icons.Default.History);object Bookmarks:Screen("bookmarks","Bookmarks",Icons.Default.Bookmarks);object Privacy:Screen("privacy","Privacy",Icons.Default.PrivacyTip);object AIHistory:Screen("ai_history","AI History",Icons.Default.AutoAwesome);object AI:Screen("ai","AI Browser",Icons.Default.AutoAwesome);object VPN:Screen("vpn","VPN",Icons.Default.VpnKey);object AIFriends:Screen("ai_friends","AI Friends",Icons.Default.People)}

@Composable fun LiteXProApp(externalUrl:String?,prefs:PreferencesManager){
    val context=LocalContext.current;val nav=rememberNavController();val entry by nav.currentBackStackEntryAsState();val route=entry?.destination?.route;var onboarding by remember{mutableStateOf(prefs.onboardingCompleted)};var browserUrl by remember{mutableStateOf(externalUrl ?: "https://www.google.com")}
    LaunchedEffect(externalUrl) { if (!externalUrl.isNullOrBlank() && onboarding) { browserUrl = externalUrl; nav.navigate(Screen.Browser.route) { launchSingleTop = true } } }
    if(!onboarding){OnboardingScreen{prefs.onboardingCompleted=true;onboarding=true};return}
    val bottom=listOf(Screen.Home,Screen.Downloads,Screen.Videos,Screen.Settings);val showBottom=route in bottom.map{it.route}
    Scaffold(bottomBar={if(showBottom)NavigationBar(containerColor=DarkSurface){bottom.forEach{s->NavigationBarItem(selected=route==s.route,onClick={nav.navigate(s.route){popUpTo(nav.graph.findStartDestination().id){saveState=true};launchSingleTop=true;restoreState=true}},icon={Icon(s.icon,null)},label={Text(s.title)},colors=NavigationBarItemDefaults.colors(selectedIconColor=NeonCyan,selectedTextColor=NeonCyan,unselectedIconColor=SoftGray,unselectedTextColor=SoftGray,indicatorColor=DarkSurface))}}}){pad->NavHost(nav,startDestination=Screen.Home.route,Modifier.padding(pad)){
        composable(Screen.Home.route){HomeScreen(onSearch={browserUrl=it;nav.navigate(Screen.Browser.route)},onOpenUrl={browserUrl=it;nav.navigate(Screen.Browser.route)},onOpenHistory={nav.navigate(Screen.History.route)},onOpenBookmarks={nav.navigate(Screen.Bookmarks.route)},onOpenPrivacy={nav.navigate(Screen.Privacy.route)},onOpenDownloads={nav.navigate(Screen.Downloads.route)},onOpenAI={nav.navigate(Screen.AI.route)},onOpenVPN={nav.navigate(Screen.VPN.route)},onOpenAIFriends={nav.navigate(Screen.AIFriends.route)})}
        composable(Screen.Browser.route){BrowserScreen(browserUrl,{nav.popBackStack()},prefs.dataSaverEnabled,prefs.adBlockerEnabled,prefs.aiAssistantEnabled,prefs.searchEngine,{nav.navigate(Screen.History.route)},{nav.navigate(Screen.Bookmarks.route)},{nav.navigate(Screen.Privacy.route)},{nav.navigate(Screen.Downloads.route)},{nav.navigate(Screen.AIHistory.route)})}
        composable(Screen.Downloads.route){DownloadsScreen()}
        composable(Screen.Videos.route){DownloaderToolsScreen(onDownloads={nav.navigate(Screen.Downloads.route)},onBrowser={browserUrl="https://www.google.com";nav.navigate(Screen.Browser.route)})}
        composable(Screen.Settings.route){SettingsScreen({nav.navigate(Screen.History.route)},{nav.navigate(Screen.Bookmarks.route)},{nav.navigate(Screen.Privacy.route)},{nav.navigate(Screen.AIHistory.route)},{nav.navigate(Screen.VPN.route)})}
        composable(Screen.History.route){HistoryScreen({browserUrl=it;nav.navigate(Screen.Browser.route)},{nav.popBackStack()})}
        composable(Screen.Bookmarks.route){BookmarksScreen({browserUrl=it;nav.navigate(Screen.Browser.route)},{nav.popBackStack()})}
        composable(Screen.Privacy.route){PrivacyScreen{nav.popBackStack()}}
        composable(Screen.AIHistory.route){AIHistoryScreen{nav.popBackStack()}}
        composable(Screen.AI.route){StandaloneAIScreen(onBack={nav.popBackStack()})}
        composable(Screen.VPN.route){VpnScreen(onBack={nav.popBackStack()})}
        composable(Screen.AIFriends.route){AIFriendsScreen(onBack={nav.popBackStack()})}
    }}
}
