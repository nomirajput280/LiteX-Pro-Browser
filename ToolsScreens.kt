package com.litex.pro.ui.screens

import android.widget.Toast
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litex.pro.ai.AIProvider
import com.litex.pro.ai.AIService
import com.litex.pro.ai.LocalAI
import com.litex.pro.data.PreferencesManager
import com.litex.pro.ui.theme.*
import kotlinx.coroutines.launch

@Composable fun DownloaderToolsScreen(onDownloads:()->Unit,onBrowser:()->Unit){val context=LocalContext.current;var url by remember{mutableStateOf("")};Column(Modifier.fillMaxSize().background(DeepBlack).padding(18.dp)){Text("LiteX Downloader",color=PureWhite,fontSize=24.sp,fontWeight=FontWeight.Bold);Text("Direct URL downloader • persistent queue • public Downloads folder",color=SoftGray,fontSize=12.sp);Spacer(Modifier.height(20.dp));OutlinedTextField(url,{url=it},Modifier.fillMaxWidth().height(150.dp),label={Text("Paste media/file URL")},colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=NeonCyan,unfocusedBorderColor=DarkSurface,focusedTextColor=PureWhite,unfocusedTextColor=PureWhite));Spacer(Modifier.height(10.dp));Button(onClick={if(url.isNotBlank()){com.litex.pro.download.DownloadManager.addDownload(context,url);Toast.makeText(context,"Added to queue",Toast.LENGTH_SHORT).show();url=""}},Modifier.fillMaxWidth()){Icon(Icons.Default.Download,null);Spacer(Modifier.width(8.dp));Text("Add to download queue")};Spacer(Modifier.height(8.dp));OutlinedButton(onClick=onDownloads,Modifier.fillMaxWidth()){Text("Open Downloads Manager")}
        Spacer(Modifier.height(8.dp));OutlinedButton(onClick={context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,url)},"Share URL"))},enabled=url.isNotBlank(),modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Share,null);Spacer(Modifier.width(6.dp));Text("Share URL")}
        Spacer(Modifier.height(18.dp));Text("Supported: direct file/media URLs and normal browser downloads. Some websites require their official app or authentication and may not expose a downloadable file.",color=SoftGray,fontSize=11.sp)}}

@Composable fun StandaloneAIScreen(onBack:()->Unit){val context=LocalContext.current;val prefs=remember{PreferencesManager.getInstance(context)};val service=remember{AIService(prefs)};val scope=rememberCoroutineScope();var input by remember{mutableStateOf("")};var answer by remember{mutableStateOf("LiteX AI ready. Ask anything, or paste page text here.")};var busy by remember{mutableStateOf(false)};Column(Modifier.fillMaxSize().background(DeepBlack).padding(16.dp)){Row(verticalAlignment=Alignment.CenterVertically){IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=PureWhite)};Text("AI Browser",color=PureWhite,fontSize=22.sp,fontWeight=FontWeight.Bold)};Text("Provider: ${AIProvider.fromId(prefs.selectedAIProvider).displayName}",color=NeonCyan,fontSize=12.sp);Spacer(Modifier.height(12.dp));Card(colors=CardDefaults.cardColors(containerColor=DarkSurface),modifier=Modifier.fillMaxWidth().weight(1f)){Text(answer,color=PureWhite,modifier=Modifier.padding(16.dp))};Spacer(Modifier.height(10.dp));OutlinedTextField(input,{input=it},Modifier.fillMaxWidth(),minLines=3,label={Text("Ask LiteX AI")},colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=NeonCyan,unfocusedBorderColor=Color(0xFF333333),focusedTextColor=PureWhite,unfocusedTextColor=PureWhite));Button(onClick={if(input.isNotBlank()&&!busy){val q=input;scope.launch{busy=true;val key=prefs.getApiKey(prefs.selectedAIProvider);answer=if(key.isBlank())LocalAI.answer(q,"LiteX AI",q)else service.chat(q).getOrElse{it.message?:"AI request failed"};busy=false}}},Modifier.fillMaxWidth()){Icon(Icons.Default.Send,null);Spacer(Modifier.width(6.dp));Text(if(busy)"Thinking…" else "Ask")}}}
