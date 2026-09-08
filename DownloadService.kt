package com.litex.pro.download

import android.app.*
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.litex.pro.MainActivity
import com.litex.pro.R
import com.litex.pro.data.DownloadStatus
import com.litex.pro.data.PreferencesManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

/** Foreground service that keeps queued downloads alive and exposes progress in the notification shade. */
class DownloadService:Service(){
    private val scope=CoroutineScope(Dispatchers.Main+SupervisorJob());
    private var collectorJob: Job? = null
    private val channelId="litex_download_channel";private val notificationId=1001
    override fun onCreate(){super.onCreate();createChannel();DownloadManager.initialize(this)}
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(notificationId, buildNotification("Download manager active", 0, true))
        DownloadManager.resumePending(this)
        collectorJob?.cancel()
        collectorJob = scope.launch {
            DownloadManager.downloads.collectLatest { list ->
                val active = list.filter { it.status == DownloadStatus.DOWNLOADING }
                if (active.isEmpty()) {
                    val queued = list.count { it.status == DownloadStatus.PENDING || it.status == DownloadStatus.PAUSED }
                    updateNotification(if (queued > 0) "$queued download(s) waiting" else "All downloads idle", 0, false)
                    if (queued == 0) {
                        delay(2500)
                        if (DownloadManager.downloads.value.none { it.status == DownloadStatus.DOWNLOADING }) {
                            stopForeground(STOP_FOREGROUND_DETACH)
                            stopSelf()
                        }
                    }
                } else {
                    val item = active.first()
                    val speed = if (item.speedBytesPerSec > 0) " • ${formatBytes(item.speedBytesPerSec)}/s" else ""
                    updateNotification("${item.fileName.take(34)}$speed", item.progressPercent, true)
                }
            }
        }
        return START_STICKY
    }
    private fun buildNotification(text:String,progress:Int,ongoing:Boolean):Notification{val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE);val b=NotificationCompat.Builder(this,channelId).setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("LiteX Pro Downloads").setContentText(text).setContentIntent(open).setOnlyAlertOnce(true).setOngoing(ongoing).setPriority(NotificationCompat.PRIORITY_LOW);if(ongoing&&progress in 0..100)b.setProgress(100,progress,false);return b.build()}
    private fun updateNotification(text:String,progress:Int,ongoing:Boolean){getSystemService(NotificationManager::class.java).notify(notificationId,buildNotification(text,progress,ongoing))}
    private fun createChannel(){if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(channelId,"Downloads",NotificationManager.IMPORTANCE_LOW).apply{description="LiteX Pro download progress"})}
    private fun formatBytes(v:Long):String{if(v<=0)return"0 B";val u=arrayOf("B","KB","MB","GB");var x=v.toDouble();var i=0;while(x>=1024&&i<u.lastIndex){x/=1024;i++};return if(i==0)"${v} ${u[i]}" else "%.1f ${u[i]}".format(x)}
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onDestroy(){collectorJob?.cancel();scope.cancel();super.onDestroy()}
    companion object{fun start(context:android.content.Context){val i=Intent(context,DownloadService::class.java);if(Build.VERSION.SDK_INT>=26)context.startForegroundService(i)else context.startService(i)}}
}
