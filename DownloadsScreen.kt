package com.litex.pro.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litex.pro.data.DownloadItem
import com.litex.pro.data.DownloadStatus
import com.litex.pro.download.DownloadManager
import com.litex.pro.ui.theme.*

@Composable fun DownloadsScreen(){
    val context=LocalContext.current;DownloadManager.initialize(context);val downloads by DownloadManager.downloads.collectAsState();var filter by remember{mutableStateOf("All")}
    val shown=when(filter){"Active"->downloads.filter{it.status==DownloadStatus.DOWNLOADING||it.status==DownloadStatus.PENDING||it.status==DownloadStatus.PAUSED};"Completed"->downloads.filter{it.status==DownloadStatus.COMPLETED};else->downloads}
    Column(Modifier.fillMaxSize().background(DeepBlack).padding(16.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Downloads",color=PureWhite,fontSize=24.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));TextButton(onClick={DownloadManager.clearCompleted()}){Text("Clear completed")}}
        Text("Public Android Downloads • resumable queue",color=SoftGray,fontSize=12.sp);Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("All","Active","Completed").forEach{AssistChip(onClick={filter=it},label={Text(it)},colors=AssistChipDefaults.assistChipColors(containerColor=if(filter==it)ElectricBlue else DarkSurface,labelColor=PureWhite))}}
        Spacer(Modifier.height(12.dp))
        if(shown.isEmpty())Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.Download,null,tint=SoftGray,modifier=Modifier.size(64.dp));Text("No downloads",color=SoftGray)}}
        else LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)){items(shown,key={it.id}){DownloadCard(it,context)}}
    }
}

@Composable private fun DownloadCard(item:DownloadItem,context:android.content.Context){
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=DarkSurface),shape=RoundedCornerShape(14.dp)){Column(Modifier.padding(14.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){Icon(when(item.status){DownloadStatus.COMPLETED->Icons.Default.CheckCircle;DownloadStatus.FAILED->Icons.Default.Error;DownloadStatus.PAUSED->Icons.Default.PauseCircle;DownloadStatus.DOWNLOADING->Icons.Default.Download;else->Icons.Default.Download},null,tint=when(item.status){DownloadStatus.COMPLETED->BrightGreen;DownloadStatus.FAILED->Color.Red;DownloadStatus.PAUSED->Amber;else->NeonCyan},modifier=Modifier.size(28.dp));Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(item.fileName,color=PureWhite,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis);Text(statusText(item),color=SoftGray,fontSize=12.sp,maxLines=2,overflow=TextOverflow.Ellipsis)}
            if(item.status==DownloadStatus.DOWNLOADING){IconButton(onClick={DownloadManager.pause(item.id)}){Icon(Icons.Default.Pause,null,tint=PureWhite)}}
            if(item.status==DownloadStatus.PAUSED||item.status==DownloadStatus.FAILED){IconButton(onClick={DownloadManager.resume(context,item.id)}){Icon(Icons.Default.PlayArrow,null,tint=NeonCyan)}}
            if(item.status==DownloadStatus.COMPLETED){IconButton(onClick={DownloadManager.openDownload(context,item)}){Icon(Icons.Default.OpenInNew,null,tint=NeonCyan)}}
            IconButton(onClick={if(item.status==DownloadStatus.COMPLETED)DownloadManager.remove(item.id) else DownloadManager.cancel(item.id)}){Icon(Icons.Default.DeleteOutline,null,tint=SoftGray)}
        }
        if(item.status==DownloadStatus.DOWNLOADING||item.status==DownloadStatus.PAUSED||item.status==DownloadStatus.PENDING){Spacer(Modifier.height(10.dp));LinearProgressIndicator({item.progress},Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),color=NeonCyan,trackColor=Color(0xFF333333));Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(if(item.totalBytes>0)"${item.progressPercent}%" else "Preparing…",color=SoftGray,fontSize=11.sp);Text(formatBytes(item.downloadedBytes)+if(item.totalBytes>0)" / ${formatBytes(item.totalBytes)}" else "",color=SoftGray,fontSize=11.sp)}}
        if(item.status==DownloadStatus.FAILED&&item.error.isNotBlank())Text(item.error,color=Color(0xFFFF8A80),fontSize=11.sp,modifier=Modifier.padding(top=6.dp))
    }}
}
private fun statusText(i:DownloadItem)=when(i.status){DownloadStatus.DOWNLOADING->"Downloading • ${formatBytes(i.speedBytesPerSec)}/s • resumable";DownloadStatus.PENDING->"Queued";DownloadStatus.PAUSED->"Paused • tap play to resume";DownloadStatus.COMPLETED->"Saved to Android Downloads/LiteX Pro";DownloadStatus.FAILED->"Failed • retry available";DownloadStatus.CANCELLED->"Cancelled"}
private fun formatBytes(v:Long):String{if(v<=0)return "0 B";val units=arrayOf("B","KB","MB","GB");var x=v.toDouble();var i=0;while(x>=1024&&i<units.lastIndex){x/=1024;i++};return if(i==0)"${v} ${units[i]}" else "%.1f %s".format(x,units[i])}
