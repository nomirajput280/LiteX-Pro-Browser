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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litex.pro.ai.AIService
import com.litex.pro.ai.LocalAI
import com.litex.pro.data.AIChatStore
import com.litex.pro.data.PreferencesManager
import com.litex.pro.ui.theme.*
import kotlinx.coroutines.launch
import java.util.UUID

data class AIFriend(val name:String,val tag:String,val description:String,val icon:ImageVector)

@Composable
fun AIFriendsScreen(onBack:()->Unit){
    val context=LocalContext.current
    val prefs=remember{PreferencesManager.getInstance(context)}
    val service=remember{AIService(prefs)}
    val store=remember{AIChatStore.getInstance(context)}
    val scope=rememberCoroutineScope()
    val friends=listOf(
        AIFriend("Nova","Study Buddy","Explains difficult topics and makes revision plans.",Icons.Default.School),
        AIFriend("Mira","Travel Guide","Plans trips, packing lists and local itineraries.",Icons.Default.Explore),
        AIFriend("Ray","Tech Mentor","Helps with Android, coding and troubleshooting.",Icons.Default.Code),
        AIFriend("Sana","Wellness Coach","Encourages healthy routines and everyday wellbeing.",Icons.Default.SelfImprovement),
        AIFriend("Leo","Creative Partner","Brainstorms stories, captions and design ideas.",Icons.Default.Brush),
        AIFriend("Ari","General Chat","Friendly conversation, ideas and quick answers.",Icons.Default.Chat)
    )
    var selected by remember{mutableStateOf<AIFriend?>(null)}
    var input by remember{mutableStateOf("")}
    var messages by remember{mutableStateOf(listOf<String>())}
    var busy by remember{mutableStateOf(false)}

    Column(Modifier.fillMaxSize().background(DeepBlack).padding(14.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=PureWhite)};Column(Modifier.weight(1f)){Text("AI Friends",color=PureWhite,fontSize=24.sp,fontWeight=FontWeight.Bold);Text("Helpful companions for everyday tasks",color=SoftGray,fontSize=11.sp)}}
        if(selected==null){
            Spacer(Modifier.height(10.dp));Text("Choose a companion",color=NeonCyan,fontWeight=FontWeight.SemiBold);Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(columns=GridCells.Fixed(2),horizontalArrangement=Arrangement.spacedBy(9.dp),verticalArrangement=Arrangement.spacedBy(9.dp),modifier=Modifier.fillMaxSize()){
                items(friends){f->Card(onClick={selected=f;messages=listOf("Hi! I'm ${f.name}. ${f.description}")},colors=CardDefaults.cardColors(containerColor=DarkSurface),shape=RoundedCornerShape(16.dp)){Column(Modifier.padding(13.dp)){Icon(f.icon,null,tint=NeonCyan,modifier=Modifier.size(34.dp));Spacer(Modifier.height(8.dp));Text(f.name,color=PureWhite,fontSize=18.sp,fontWeight=FontWeight.Bold);Text(f.tag,color=NeonCyan,fontSize=11.sp);Spacer(Modifier.height(6.dp));Text(f.description,color=SoftGray,fontSize=11.sp,maxLines=3)}}}
            }
        } else {
            Row(verticalAlignment=Alignment.CenterVertically){IconButton(onClick={selected=null}){Icon(Icons.Default.ArrowBack,null,tint=PureWhite)};Text(selected!!.name,color=PureWhite,fontSize=20.sp,fontWeight=FontWeight.Bold)}
            Card(colors=CardDefaults.cardColors(containerColor=DarkSurface),modifier=Modifier.fillMaxWidth().weight(1f)){Column(Modifier.padding(12.dp)){messages.forEach{Text(it,color=PureWhite,modifier=Modifier.padding(vertical=6.dp))}}}
            Spacer(Modifier.height(8.dp));OutlinedTextField(input,{input=it},Modifier.fillMaxWidth(),singleLine=false,label={Text("Message ${selected!!.name}")})
            Spacer(Modifier.height(6.dp));Button(enabled=input.isNotBlank()&&!busy,onClick={val q=input;input="";messages=messages+"You: $q";scope.launch{busy=true;val prompt="You are ${selected!!.name}, a safe general-purpose AI companion. Role: ${selected!!.tag}. Stay helpful, respectful and non-explicit. User: $q";val key=prefs.getApiKey(prefs.selectedAIProvider);val a=if(key.isBlank())LocalAI.answer(prompt,selected!!.name,q)else service.chat(prompt).getOrElse{it.message?:"AI request failed"};messages=messages+"${selected!!.name}: $a";val chat=AIChatStore.Chat(UUID.randomUUID().toString(),selected!!.name,"ai-friend://${selected!!.name}",System.currentTimeMillis(),messages.mapIndexed{i,t->AIChatStore.Message(UUID.randomUUID().toString(),t,i%2==1,System.currentTimeMillis())});store.save(chat);busy=false}},Modifier.fillMaxWidth()){Icon(Icons.Default.Send,null);Spacer(Modifier.width(6.dp));Text(if(busy)"Thinking…" else "Send")}
        }
    }
}
