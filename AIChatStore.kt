package com.litex.pro.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class AIChatStore private constructor(context: Context) {
    data class Message(val id:String,val text:String,val isUser:Boolean,val timestamp:Long)
    data class Chat(val id:String,val title:String,val pageUrl:String,val createdAt:Long,val messages:List<Message>)
    private val prefs=context.applicationContext.getSharedPreferences("litex_ai_chats",Context.MODE_PRIVATE)
    @Synchronized fun chats():List<Chat> = try{val a=JSONArray(prefs.getString("chats","[]"));buildList{for(i in 0 until a.length()){val o=a.getJSONObject(i);val ma=o.optJSONArray("messages")?:JSONArray();val msgs=buildList{for(j in 0 until ma.length()){val m=ma.getJSONObject(j);add(Message(m.optString("id"),m.optString("text"),m.optBoolean("user"),m.optLong("time")))}};add(Chat(o.optString("id"),o.optString("title"),o.optString("url"),o.optLong("createdAt"),msgs))}}}catch(_:Exception){emptyList()}
    @Synchronized fun save(chat:Chat){val list=chats().filterNot{it.id==chat.id}.toMutableList();list.add(0,chat);persist(list.take(50))}
    @Synchronized fun delete(id:String)=persist(chats().filterNot{it.id==id})
    @Synchronized fun clear()=prefs.edit().remove("chats").apply()
    private fun persist(list:List<Chat>){val a=JSONArray();list.forEach{c->a.put(JSONObject().apply{put("id",c.id);put("title",c.title);put("url",c.pageUrl);put("createdAt",c.createdAt);val ma=JSONArray();c.messages.takeLast(100).forEach{m->ma.put(JSONObject().apply{put("id",m.id);put("text",m.text);put("user",m.isUser);put("time",m.timestamp)})};put("messages",ma)})};prefs.edit().putString("chats",a.toString()).apply()}
    companion object{ @Volatile private var instance:AIChatStore?=null;fun getInstance(context:Context)=instance?: synchronized(this){instance?:AIChatStore(context).also{instance=it}} }
}
