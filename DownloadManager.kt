package com.litex.pro.download

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.litex.pro.data.DownloadItem
import com.litex.pro.data.DownloadStatus
import com.litex.pro.data.PreferencesManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Persistent, queued, resumable Android download manager. */
object DownloadManager {
    private val client=OkHttpClient.Builder().connectTimeout(30,TimeUnit.SECONDS).readTimeout(60,TimeUnit.SECONDS).followRedirects(true).followSslRedirects(true).build()
    private val _downloads=MutableStateFlow<List<DownloadItem>>(emptyList())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()
    private val jobs=ConcurrentHashMap<String,Job>()
    private val scope=CoroutineScope(Dispatchers.IO+SupervisorJob())
    private val lock=Any()
    private var appContext: Context?=null
    private var initialized=false

    fun initialize(context: Context){ synchronized(lock){ if(initialized)return; appContext=context.applicationContext; initialized=true; load() } }

    fun resumePending(context:Context){ initialize(context); schedule(context) }

    fun addDownload(context:Context,url:String,fileName:String?=null,mimeType:String?=null):String{
        initialize(context)
        val prefs=PreferencesManager.getInstance(context)
        val id=UUID.randomUUID().toString()
        val name=safeName(fileName ?: android.webkit.URLUtil.guessFileName(url,null,mimeType ?: "application/octet-stream"))
        val temp=File(context.filesDir,"downloads/$id.part").apply{parentFile?.mkdirs()}
        val item=DownloadItem(id,url,name,mimeType ?: guessMime(name),status=DownloadStatus.PENDING,threads=prefs.maxThreads,tempPath=temp.absolutePath)
        synchronized(lock){_downloads.value=_downloads.value+item; persistLocked()}
        schedule(context)
        DownloadService.start(context)
        return id
    }

    fun pause(id:String){ synchronized(lock){ updateLocked(id){it.copy(status=DownloadStatus.PAUSED,speedBytesPerSec=0)}; jobs[id]?.cancel(); jobs.remove(id); persistLocked() }; schedule(appContext) }
    fun resume(context:Context,id:String){ initialize(context); synchronized(lock){ updateLocked(id){it.copy(status=DownloadStatus.PENDING,error="")}; persistLocked() }; schedule(context); DownloadService.start(context) }
    fun retry(context:Context,id:String)=resume(context,id)
    fun cancel(id:String,deleteFile:Boolean=true){ synchronized(lock){ jobs[id]?.cancel(); jobs.remove(id); val item=_downloads.value.find{it.id==id}; if(deleteFile)item?.tempPath?.let{File(it).delete()}; updateLocked(id){it.copy(status=DownloadStatus.CANCELLED,speedBytesPerSec=0)}; persistLocked() }; schedule(appContext) }
    fun remove(id:String){ synchronized(lock){ val item=_downloads.value.find{it.id==id}; item?.tempPath?.let{File(it).delete()}; _downloads.value=_downloads.value.filterNot{it.id==id}; persistLocked() } }
    fun clearCompleted(){ synchronized(lock){ _downloads.value.filter{it.status==DownloadStatus.COMPLETED||it.status==DownloadStatus.CANCELLED}.forEach{it.tempPath.let(::File).delete()}; _downloads.value=_downloads.value.filter{it.status!=DownloadStatus.COMPLETED&&it.status!=DownloadStatus.CANCELLED}; persistLocked() } }
    fun openDownload(context:Context,item:DownloadItem){ if(item.mediaUri.isBlank())return; try{ val uri=Uri.parse(item.mediaUri); context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,item.mimeType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }catch(_:Exception){} }

    private fun schedule(context:Context?){ context ?: return; synchronized(lock){ val max=PreferencesManager.getInstance(context).maxConcurrentDownloads; val running=jobs.values.count{it.isActive}; val candidates=_downloads.value.filter{it.status==DownloadStatus.PENDING}.take((max-running).coerceAtLeast(0)); candidates.forEach{item-> updateLocked(item.id){it.copy(status=DownloadStatus.DOWNLOADING,error="")}; val job=scope.launch{download(context,item.id)}; jobs[item.id]=job }; persistLocked() } }

    private suspend fun download(context:Context,id:String){
        try{
            val item=current(id) ?: return
            val temp=File(item.tempPath).apply{parentFile?.mkdirs()}
            val head=runCatching{client.newCall(Request.Builder().url(item.url).head().build()).execute().use{r->Triple(r.header("Content-Length")?.toLongOrNull() ?: -1L,r.header("Content-Type"),r.header("Accept-Ranges").equals("bytes",true))}}.getOrNull()
            val total=head?.first ?: -1L
            if(total>0 && head?.third==true && item.threads>1){
                try {
                    downloadSegmented(context,item,total,temp)
                } catch (e: Exception) {
                    val latestState = current(id)
                    if (latestState != null && latestState.status != DownloadStatus.PAUSED && latestState.status != DownloadStatus.CANCELLED) {
                        // Some CDNs advertise ranges on HEAD but reject ranged GETs.
                        // Fall back to a normal resumable stream instead of failing the job.
                        val dir = temp.parentFile
                        dir?.listFiles()?.filter { it.name.startsWith("${item.id}.part.") }?.forEach { it.delete() }
                        temp.delete()
                        downloadSingle(context,item,total,temp)
                    } else throw e
                }
            }else{
                downloadSingle(context,item,total,temp)
            }
            val latest=current(id) ?: return
            if(latest.status==DownloadStatus.PAUSED || latest.status==DownloadStatus.CANCELLED)return
            val finalSize=if(total>0)total else temp.length()
            if(total>0 && temp.length()<total) throw IllegalStateException("Incomplete download")
            val uri=publish(context,latest,temp)
            update(id){it.copy(downloadedBytes=finalSize,totalBytes=finalSize,speedBytesPerSec=0,status=DownloadStatus.COMPLETED,completedAt=System.currentTimeMillis(),mediaUri=uri.toString(),error="")}
            temp.delete()
        }catch(e:CancellationException){ }
        catch(e:Exception){ update(id){it.copy(status=DownloadStatus.FAILED,speedBytesPerSec=0,error=e.message ?: "Download failed")} }
        finally{ jobs.remove(id); schedule(context) }
    }

    private suspend fun downloadSingle(context: Context, item: DownloadItem, totalHint: Long, temp: File) {
        var offset = temp.length()
        if (totalHint > 0 && offset >= totalHint) {
            update(item.id) { it.copy(totalBytes = totalHint, downloadedBytes = totalHint, status = DownloadStatus.DOWNLOADING) }
            return
        }
        var request = Request.Builder().url(item.url).apply {
            if (offset > 0) addHeader("Range", "bytes=$offset-")
        }.build()
        var response = client.newCall(request).execute()
        if (offset > 0 && response.code == 200) {
            response.close()
            temp.delete()
            offset = 0
            request = Request.Builder().url(item.url).build()
            response = client.newCall(request).execute()
        }
        response.use { res ->
            if (!res.isSuccessful) throw IllegalStateException("HTTP ${res.code}")
            val body = res.body ?: throw IllegalStateException("Empty response")
            val total = if (res.code == 206) {
                res.header("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: totalHint
            } else body.contentLength()
            var downloaded = offset
            update(item.id) { it.copy(totalBytes = total, downloadedBytes = downloaded, status = DownloadStatus.DOWNLOADING) }
            RandomAccessFile(temp, "rw").use { raf ->
                raf.seek(offset)
                body.byteStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var lastTime = System.currentTimeMillis()
                    var lastBytes = downloaded
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        raf.write(buffer, 0, n)
                        downloaded += n
                        val now = System.currentTimeMillis()
                        if (now - lastTime >= 300) {
                            val speed = ((downloaded - lastBytes) * 1000L) / (now - lastTime).coerceAtLeast(1)
                            update(item.id) { it.copy(totalBytes = total, downloadedBytes = downloaded, speedBytesPerSec = speed) }
                            lastTime = now
                            lastBytes = downloaded
                        }
                    }
                }
            }
        }
    }

    private suspend fun downloadSegmented(context: Context, item: DownloadItem, total: Long, temp: File) {
        val count = item.threads.coerceIn(2, 8)
        val partSize = (total + count - 1) / count
        val dir = temp.parentFile!!
        val parts = (0 until count).map { File(dir, "${item.id}.part.$it") }
        update(item.id) { it.copy(totalBytes = total, downloadedBytes = parts.sumOf(File::length), status = DownloadStatus.DOWNLOADING) }

        coroutineScope {
            parts.mapIndexed { index, part ->
                async(Dispatchers.IO) {
                    val start = index * partSize
                    val end = minOf(total - 1, start + partSize - 1)
                    if (start >= total) return@async
                    var done = part.length().coerceAtMost(end - start + 1)
                    if (done >= end - start + 1) return@async
                    val rangeStart = start + done
                    val response = client.newCall(
                        Request.Builder().url(item.url).addHeader("Range", "bytes=$rangeStart-$end").build()
                    ).execute()
                    if (response.code != 206) {
                        response.close()
                        throw IllegalStateException("Server stopped supporting range requests")
                    }
                    response.use { res ->
                        val body = res.body ?: throw IllegalStateException("Empty response")
                        RandomAccessFile(part, "rw").use { raf ->
                            raf.seek(done)
                            body.byteStream().use { input ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    ensureActive()
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    raf.write(buffer, 0, n)
                                    val totalDone = parts.sumOf(File::length)
                                    update(item.id) { it.copy(totalBytes = total, downloadedBytes = totalDone, status = DownloadStatus.DOWNLOADING) }
                                }
                            }
                        }
                    }
                }
            }.awaitAll()
        }

        val latest = current(item.id) ?: return
        if (latest.status == DownloadStatus.PAUSED || latest.status == DownloadStatus.CANCELLED) return
        RandomAccessFile(temp, "rw").use { out ->
            out.setLength(total)
            var position = 0L
            parts.forEach { part ->
                RandomAccessFile(part, "r").use { input ->
                    out.seek(position)
                    input.channel.transferTo(0, input.length(), out.channel)
                }
                position += part.length()
            }
        }
        parts.forEach(File::delete)
        update(item.id) { it.copy(totalBytes = total, downloadedBytes = total) }
    }

    private fun publish(context:Context,item:DownloadItem,temp:File):Uri{
        if(Build.VERSION.SDK_INT>=29){
            val resolver=context.contentResolver
            val values=ContentValues().apply{put(MediaStore.Downloads.DISPLAY_NAME,item.fileName);put(MediaStore.Downloads.MIME_TYPE,item.mimeType);put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/LiteX Pro");put(MediaStore.Downloads.IS_PENDING,1)}
            val uri=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values) ?: throw IllegalStateException("Cannot create public download")
            try{ resolver.openOutputStream(uri)?.use{out->temp.inputStream().use{it.copyTo(out)}} ?: throw IllegalStateException("Cannot write public download"); values.clear();values.put(MediaStore.Downloads.IS_PENDING,0);resolver.update(uri,values,null,null);return uri }catch(e:Exception){resolver.delete(uri,null,null);throw e}
        }
        val dir=Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply{mkdirs()}
        var target=File(dir,item.fileName); var i=1; while(target.exists()){target=File(dir,"${target.nameWithoutExtension} ($i).${target.extension}");i++}
        temp.copyTo(target,true); return FileProvider.getUriForFile(context,"${context.packageName}.fileprovider",target)
    }

    private fun load(){ synchronized(lock){ val p=appContext?.getSharedPreferences("litex_downloads",Context.MODE_PRIVATE); val raw=p?.getString("items","[]") ?: "[]"; runCatching{val a=org.json.JSONArray(raw);_downloads.value=buildList{for(i in 0 until a.length()){val o=a.getJSONObject(i); val status=runCatching{DownloadStatus.valueOf(o.optString("status"))}.getOrDefault(DownloadStatus.PAUSED); add(DownloadItem(o.optString("id"),o.optString("url"),o.optString("fileName"),o.optString("mimeType","application/octet-stream"),o.optLong("totalBytes",-1),o.optLong("downloadedBytes",0),0,status, o.optInt("threads",1),o.optLong("createdAt",System.currentTimeMillis()),o.optLong("completedAt",0),o.optString("tempPath"),o.optString("mediaUri"),o.optString("error")))}} }.onFailure{_downloads.value=emptyList()}; _downloads.value=_downloads.value.map{if(it.status==DownloadStatus.DOWNLOADING)it.copy(status=DownloadStatus.PAUSED)else it} } }
    private fun persistLocked(){ val p=appContext?.getSharedPreferences("litex_downloads",Context.MODE_PRIVATE)?:return; val a=org.json.JSONArray(); _downloads.value.take(100).forEach{a.put(org.json.JSONObject().apply{put("id",it.id);put("url",it.url);put("fileName",it.fileName);put("mimeType",it.mimeType);put("totalBytes",it.totalBytes);put("downloadedBytes",it.downloadedBytes);put("status",it.status.name);put("threads",it.threads);put("createdAt",it.createdAt);put("completedAt",it.completedAt);put("tempPath",it.tempPath);put("mediaUri",it.mediaUri);put("error",it.error)})};p.edit().putString("items",a.toString()).apply() }
    private fun current(id:String)=_downloads.value.find{it.id==id}
    private fun update(id:String,block:(DownloadItem)->DownloadItem){ synchronized(lock){updateLocked(id,block);persistLocked()} }
    private fun updateLocked(id:String,block:(DownloadItem)->DownloadItem){_downloads.value=_downloads.value.map{if(it.id==id)block(it)else it}}
    private fun safeName(name:String)=name.replace(Regex("[\\\\/:*?\"<>|]"),"_").ifBlank{"download_${System.currentTimeMillis()}"}.take(180)
    private fun guessMime(name:String)=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.',"")) ?: "application/octet-stream"
}
