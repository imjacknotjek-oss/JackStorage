package com.jackmiller.storageid

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Blue = Color(0xFF087BFF)
private data class FileItem(val uri:String,val name:String,val mime:String,val size:Long)
private data class Money(val note:String,val amount:Long,val income:Boolean)
private enum class Page { Home, Files, Daily, Settings }

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  window.statusBarColor=android.graphics.Color.TRANSPARENT
  window.navigationBarColor=android.graphics.Color.TRANSPARENT
  window.decorView.systemUiVisibility=android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
  setContent { JackStorage() }
 }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun JackStorage() {
 val context= LocalContext.current
 val prefs= remember { context.getSharedPreferences("jack-storage",Context.MODE_PRIVATE) }
 var dark by remember { mutableStateOf(prefs.getBoolean("dark",false)) }
 var language by remember { mutableStateOf(prefs.getString("language","Indonesia") ?: "Indonesia") }
 var page by remember { mutableStateOf(Page.Home) }
 var files by remember { mutableStateOf(readFiles(prefs)) }
 fun mergeMediaFiles() { val media = loadDeviceMedia(context); files = (media + files).distinctBy { it.uri }; saveFiles(prefs, files) }
 val mediaPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result -> if(result.values.any { it }) mergeMediaFiles() }
 var money by remember { mutableStateOf(readMoney(prefs)) }
 var worship by remember { mutableStateOf(prefs.getBoolean("worship",false)) }
 var meal by remember { mutableStateOf(prefs.getBoolean("meal",false)) }
 var sleep by remember { mutableStateOf(prefs.getBoolean("sleep",false)) }
 var distance by remember { mutableStateOf(prefs.getString("distance","") ?: "") }
 var note by remember { mutableStateOf("") }
 var amount by remember { mutableStateOf("") }
 var income by remember { mutableStateOf(true) }
 var dialog by remember { mutableStateOf(false) }
 var song by remember { mutableStateOf("Pilih musik dari perangkat") }
 var player by remember { mutableStateOf<MediaPlayer?>(null) }
 var playing by remember { mutableStateOf(false) }
 val mediaTitle = MediaSessionState.title
 val mediaArtist = MediaSessionState.artist
 val mediaIsPlaying = MediaSessionState.isPlaying
 val filePicker= rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
  if(uri!=null) {
   runCatching { context.contentResolver.takePersistableUriPermission(uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
   val name=context.contentResolver.query(uri,null,null,null,null)?.use { c -> val i=c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME); if(c.moveToFirst() && i>=0) c.getString(i) else "File" } ?: "File"
   val mime=context.contentResolver.getType(uri) ?: "application/octet-stream"
   val size=context.contentResolver.query(uri,null,null,null,null)?.use { c -> val i=c.getColumnIndex(android.provider.OpenableColumns.SIZE); if(c.moveToFirst() && i>=0) c.getLong(i) else 0L } ?: 0L
   files=files.filterNot { it.uri==uri.toString() } + FileItem(uri.toString(),name,mime,size)
   saveFiles(prefs,files)
   if(mime.startsWith("audio/")) { song=name; player?.release(); player=runCatching { MediaPlayer().apply { setDataSource(context,uri); prepare() } }.getOrNull(); playing=false }
  }
 }
 val bg=if(dark) Color(0xFF06152F) else Color(0xFF073B83)
 val surface=if(dark) Color(0xFF102B55) else Color(0xFF1555A0)
 val ink=Color(0xFFF4F8FF)
 val muted=Color(0xFFB8D7FF)
 MaterialTheme(colorScheme=if(dark) darkColorScheme(primary=Color(0xFF8DBAFF),background=bg,surface=surface) else lightColorScheme(primary=Blue,background=bg,surface=surface)) {
  Scaffold(containerColor=bg,bottomBar={
   Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp).clip(RoundedCornerShape(28.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF09285A),Color(0xFF164D91),Color(0xFF09285A)))).padding(horizontal=7.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceAround) {
    listOf(Page.Home,Page.Files).forEach { p -> FloatingNavItem(p,page,{page=it}) }
    Box(Modifier.size(50.dp).clip(RoundedCornerShape(50)).background(Brush.linearGradient(listOf(Color(0xFF21BFFF),Color(0xFF075DEB)))).clickable { filePicker.launch(arrayOf("*/*")) },contentAlignment=Alignment.Center) { Icon(Icons.Rounded.Add,null,tint=Color.White,modifier=Modifier.size(29.dp)) }
    listOf(Page.Daily,Page.Settings).forEach { p -> FloatingNavItem(p,page,{page=it}) }
   }
  }) { padding ->
   AnimatedContent(page,label="navigation",modifier=Modifier.padding(padding)) { p ->
    when(p) {
     Page.Home -> Home(surface,ink,muted,files.size,distance,money,worship,meal,sleep,if(mediaTitle.isNotBlank()) mediaTitle + if(mediaArtist.isNotBlank()) " • " + mediaArtist else "" else song,mediaIsPlaying || playing,{page=Page.Files},{filePicker.launch(arrayOf("audio/*"))},{ player?.let { runCatching { if(it.isPlaying) { it.pause(); playing=false } else { it.start(); playing=true } } } },{ income=it; dialog=true },{ openYouTubeMusic(context) },{ val permissions = mediaReadPermissions(); if(permissions.isEmpty()) mergeMediaFiles() else mediaPermissionLauncher.launch(permissions) },{ context.startActivity(android.content.Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")) })
     Page.Files -> FilesPage(surface,ink,muted,files,{filePicker.launch(arrayOf("*/*"))},{ item -> runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(Uri.parse(item.uri),item.mime).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)) } },{ item -> files=files-item; saveFiles(prefs,files) })
     Page.Daily -> DailyPage(surface,ink,muted,worship,meal,sleep,distance,{ worship=it; prefs.edit().putBoolean("worship",it).apply() },{ meal=it; prefs.edit().putBoolean("meal",it).apply() },{ sleep=it; prefs.edit().putBoolean("sleep",it).apply() },{ distance=it; prefs.edit().putString("distance",it).apply() })
     Page.Settings -> SettingsPage(surface,ink,muted,dark,language,{dark=it;prefs.edit().putBoolean("dark",it).apply()},{language=it;prefs.edit().putString("language",it).apply()})
    }
   }
  }
  if(dialog) AlertDialog(onDismissRequest={dialog=false},title={Text(if(income) "Uang masuk" else "Uang keluar")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) { OutlinedTextField(note,{note=it},label={Text("Keterangan")},singleLine=true); OutlinedTextField(amount,{amount=it.filter(Char::isDigit)},label={Text("Jumlah (Rp)")},singleLine=true) }},confirmButton={TextButton(onClick={ val n=amount.toLongOrNull() ?: 0L; if(n>0) { money=money+Money(note.ifBlank { if(income) "Pemasukan" else "Pengeluaran" },n,income); saveMoney(prefs,money) }; note=""; amount=""; dialog=false }) { Text("Simpan") }},dismissButton={TextButton(onClick={dialog=false}) { Text("Batal") }})
 }
}

@Composable private fun Home(surface:Color,ink:Color,muted:Color,count:Int,distance:String,money:List<Money>,worship:Boolean,meal:Boolean,sleep:Boolean,song:String,playing:Boolean,onFiles:()->Unit,onMusic:()->Unit,onPlay:()->Unit,onMoney:(Boolean)->Unit,onYouTubeMusic:()->Unit,onMediaAccess:()->Unit,onNotificationAccess:()->Unit) {
 val balance=money.sumOf { if(it.income) it.amount else -it.amount }
 LazyColumn(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF087BFA),Color(0xFF0752AE),Color(0xFF061B49)))),contentPadding=PaddingValues(17.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  item { Row(verticalAlignment=Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Halo, Jack 👋",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold); Text("Selamat datang di Jack Storage",color=Color(0xFFD1E7FF),fontSize=12.sp) }; Icon(Icons.Rounded.NotificationsNone,null,tint=Color.White) } }
  item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf(Triple("Foto",Icons.Rounded.Image,Color(0xFF9BD7FF)),Triple("Video",Icons.Rounded.PlayCircle,Color(0xFF9BD7FF)),Triple("Musik",Icons.Rounded.MusicNote,Color(0xFFD5B2FF)),Triple("File",Icons.Rounded.Description,Color(0xFFFFD77D))).forEach { x -> Column(Modifier.weight(1f).clip(RoundedCornerShape(17.dp)).background(Color(0xFF2D75C6)).clickable(onClick=onFiles).padding(vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally) { Icon(x.second,null,tint=x.third,modifier=Modifier.size(25.dp)); Text(x.first,color=Color.White,fontSize=11.sp,fontWeight=FontWeight.SemiBold) } } } }
  item { Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF2C78C9),Color(0xFF164782)))).padding(11.dp),verticalAlignment=Alignment.CenterVertically) { Box(Modifier.size(53.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF70B8F5)),contentAlignment=Alignment.Center) { Icon(Icons.Rounded.Cloud,null,tint=Color.White,modifier=Modifier.size(30.dp)) }; Column(Modifier.weight(1f).padding(horizontal=10.dp)) { Text(song,color=Color.White,fontWeight=FontWeight.Bold,maxLines=1); Text("Pemutar Musik",color=Color(0xFFC8E4FF),fontSize=10.sp) }; IconButton(onClick=onPlay) { Icon(if(playing) Icons.Rounded.PauseCircle else Icons.Rounded.PlayCircle,null,tint=Color.White,modifier=Modifier.size(35.dp)) } } }
  item { Row(verticalAlignment=Alignment.CenterVertically) { Text("Catatan Hari Ini",Modifier.weight(1f),color=Color.White,fontSize=17.sp,fontWeight=FontWeight.Bold); Text("Lihat Semua ›",color=Color(0xFFB8DFFF),fontSize=10.sp) } }
  item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf(Triple("Ibadah",worship,Icons.Rounded.AccountBalance),Triple("Makan",meal,Icons.Rounded.Restaurant),Triple("Tidur",sleep,Icons.Rounded.Bed)).forEach { x -> Column(Modifier.weight(1f).clip(RoundedCornerShape(17.dp)).background(Color(0xFF2466B2)).padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally) { Icon(x.third,null,tint=Color.White); Text(x.first,color=Color.White,fontSize=11.sp,fontWeight=FontWeight.SemiBold); Text(if(x.second) "Selesai" else "Belum",color=Color(0xFFBCE0FF),fontSize=9.sp) } } } }
  item { Text("Perjalanan",color=Color.White,fontSize=17.sp,fontWeight=FontWeight.Bold) }
  item { Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF2365B1)).padding(15.dp),verticalAlignment=Alignment.CenterVertically) { Icon(Icons.Rounded.DirectionsCar,null,tint=Color(0xFF62DDFB),modifier=Modifier.size(32.dp)); Column(Modifier.padding(start=12.dp)) { Text("Jarak Hari Ini",color=Color(0xFFCAE5FF),fontSize=10.sp); Text(if(distance.isBlank()) "Belum dicatat" else "$distance km",color=Color.White,fontSize=18.sp,fontWeight=FontWeight.Bold) } } }
  item { Text("Keuangan",color=Color.White,fontSize=17.sp,fontWeight=FontWeight.Bold) }
  item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(Color(0xFF20599D)).clickable { onMoney(true) }.padding(12.dp)) { Text("↗ Masuk",color=Color(0xFFCBE8FF),fontSize=10.sp); Text("Rp "+money.filter{it.income}.sumOf{it.amount},color=Color.White,fontWeight=FontWeight.Bold) }; Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(Color(0xFF20599D)).clickable { onMoney(false) }.padding(12.dp)) { Text("↘ Keluar",color=Color(0xFFCBE8FF),fontSize=10.sp); Text("Rp "+money.filter{!it.income}.sumOf{it.amount},color=Color.White,fontWeight=FontWeight.Bold) } } }
  item { Text("Saldo saat ini  •  Rp $balance",color=Color(0xFFD1E7FF),fontSize=11.sp) }
  item { OutlinedButton(onClick=onMediaAccess,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.outlinedButtonColors(contentColor=Color.White)) { Icon(Icons.Rounded.FolderOpen,null); Spacer(Modifier.width(7.dp)); Text("Izinkan akses foto, video & musik") } }
  item { OutlinedButton(onClick=onNotificationAccess,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.outlinedButtonColors(contentColor=Color.White)) { Icon(Icons.Rounded.Headphones,null); Spacer(Modifier.width(7.dp)); Text("Hubungkan sesi media (opsional)") } }
 }
}

@Composable private fun Stat(label:String,value:String,icon:androidx.compose.ui.graphics.vector.ImageVector,surface:Color,ink:Color,muted:Color,modifier:Modifier) { Column(modifier.clip(RoundedCornerShape(18.dp)).background(surface).padding(11.dp)) { Icon(icon,null,tint=Blue); Spacer(Modifier.height(8.dp)); Text(value,color=ink,fontWeight=FontWeight.Bold,fontSize=12.sp,maxLines=1); Text(label,color=muted,fontSize=10.sp) } }
@Composable private fun Header(k:String,t:String,ink:Color) { Column { Text(k,color=Blue,fontSize=9.sp,letterSpacing=1.5.sp,fontWeight=FontWeight.Bold); Text(t,color=ink,fontSize=18.sp,fontWeight=FontWeight.Bold) } }
@Composable private fun Day(label:String,done:Boolean,surface:Color,ink:Color,modifier:Modifier) { Column(modifier.clip(RoundedCornerShape(17.dp)).background(surface).padding(13.dp)) { Icon(Icons.Rounded.CheckCircle,null,tint=if(done) Color(0xFF159B77) else Blue); Text(label,color=ink,fontWeight=FontWeight.SemiBold,fontSize=11.sp); Text(if(done) "Selesai" else "Belum",color=Color.Gray,fontSize=9.sp) } }
@Composable private fun MoneyButton(label:String,income:Boolean,surface:Color,modifier:Modifier,onClick:()->Unit) { Row(modifier.clip(RoundedCornerShape(17.dp)).background(surface).clickable(onClick=onClick).padding(14.dp),verticalAlignment=Alignment.CenterVertically) { Icon(if(income) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,null,tint=if(income) Color(0xFF159B77) else Color(0xFFE07865)); Text(label,Modifier.padding(start=8.dp),fontWeight=FontWeight.SemiBold,fontSize=12.sp) } }

@Composable private fun FilesPage(surface:Color,ink:Color,muted:Color,files:List<FileItem>,add:()->Unit,open:(FileItem)->Unit,delete:(FileItem)->Unit) {
 var filter by remember { mutableStateOf("Semua") }; var search by remember { mutableStateOf("") }
 val categories=listOf("Semua","Gambar","Video","Musik","Dokumen")
 val visible=files.filter { f -> val cat=when { f.mime.startsWith("image/")->"Gambar"; f.mime.startsWith("video/")->"Video"; f.mime.startsWith("audio/")->"Musik"; else->"Dokumen" }; (filter=="Semua"||filter==cat)&&f.name.contains(search,true) }
 LazyColumn(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF087BFA),Color(0xFF073778),Color(0xFF061B49)))).padding(horizontal=15.dp),contentPadding=PaddingValues(top=20.dp,bottom=25.dp),verticalArrangement=Arrangement.spacedBy(11.dp)) {
  item { Row(verticalAlignment=Alignment.CenterVertically) { Text("‹",color=Color.White,fontSize=29.sp); Text("File Saya",Modifier.weight(1f).padding(start=8.dp),color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold); IconButton(onClick=add) { Icon(Icons.Rounded.Add,null,tint=Color.White) }; Icon(Icons.Rounded.MoreVert,null,tint=Color.White) } }
  item { OutlinedTextField(search,{search=it},Modifier.fillMaxWidth(),placeholder={Text("Cari file...")},leadingIcon={Icon(Icons.Rounded.Search,null)},singleLine=true,shape=RoundedCornerShape(16.dp)) }
  item { Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { categories.forEach { cat -> FilterChip(selected=filter==cat,onClick={filter=cat},label={Text(cat,fontSize=10.sp)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Color(0xFF087BFF),selectedLabelColor=Color.White,containerColor=Color(0xFF17477E),labelColor=Color(0xFFD4E8FF))) } } }
  if(visible.isEmpty()) item { Box(Modifier.fillMaxWidth().height(230.dp),contentAlignment=Alignment.Center) { Column(horizontalAlignment=Alignment.CenterHorizontally) { Icon(Icons.Rounded.FolderOpen,null,tint=Color.White,modifier=Modifier.size(46.dp)); Text(if(files.isEmpty()) "Belum ada file" else "File tidak ditemukan",color=Color.White,fontWeight=FontWeight.SemiBold); Text("Pilih file dari perangkat untuk mulai",color=Color(0xFFB9D9FF),fontSize=11.sp) } } }
  else {
   items(visible.chunked(2)) { pair -> Row(horizontalArrangement=Arrangement.spacedBy(9.dp)) { pair.forEach { file -> val ic=when { file.mime.startsWith("image/")->Icons.Rounded.Image; file.mime.startsWith("video/")->Icons.Rounded.Movie; file.mime.startsWith("audio/")->Icons.Rounded.MusicNote; else->Icons.Rounded.Description }; Column(Modifier.weight(1f).clip(RoundedCornerShape(17.dp)).background(Color(0xFF16477F)).clickable { open(file) }.padding(9.dp)) { Box(Modifier.fillMaxWidth().height(85.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Color(0xFF3787D9),Color(0xFF172F78)))),contentAlignment=Alignment.Center) { Icon(ic,null,tint=Color.White,modifier=Modifier.size(37.dp)) }; Text(file.name,color=Color.White,fontWeight=FontWeight.SemiBold,fontSize=11.sp,maxLines=1); Text(fileSize(file.size),color=Color(0xFFC5DFFF),fontSize=9.sp); Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) { IconButton(onClick={delete(file)},modifier=Modifier.size(24.dp)) { Icon(Icons.Rounded.MoreVert,null,tint=Color.White,modifier=Modifier.size(17.dp)) } } } }; if(pair.size==1) Spacer(Modifier.weight(1f)) } }
   items(visible) { file -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF123C70)).clickable { open(file) }.padding(10.dp),verticalAlignment=Alignment.CenterVertically) { Icon(Icons.Rounded.InsertDriveFile,null,tint=Color(0xFF59C5FF)); Column(Modifier.weight(1f).padding(horizontal=10.dp)) { Text(file.name,color=Color.White,fontSize=12.sp,fontWeight=FontWeight.SemiBold,maxLines=1); Text(file.mime+" • "+fileSize(file.size),color=Color(0xFFB8D8FF),fontSize=9.sp) }; IconButton(onClick={delete(file)}) { Icon(Icons.Rounded.MoreVert,null,tint=Color.White) } } }
  }
 }
}

@Composable private fun DailyPage(surface:Color,ink:Color,muted:Color,w:Boolean,m:Boolean,s:Boolean,km:String,onW:(Boolean)->Unit,onM:(Boolean)->Unit,onS:(Boolean)->Unit,onKm:(String)->Unit) {
 LazyColumn(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF087BFA),Color(0xFF073778),Color(0xFF061B49)))),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  item { Row(verticalAlignment=Alignment.CenterVertically) { Icon(Icons.Rounded.EventNote,null,tint=Color.White); Text("Harian",Modifier.weight(1f).padding(start=10.dp),color=Color.White,fontSize=21.sp,fontWeight=FontWeight.Bold); Icon(Icons.Rounded.MoreVert,null,tint=Color.White) } }
  item { Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) { listOf("Ibadah","Makan","Tidur").forEach { Text(it,Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF1264C3)).clickable { }.padding(horizontal=17.dp,vertical=9.dp),color=Color.White,fontSize=11.sp) } } }
  item { Text(SimpleDateFormat("EEEE, dd MMMM yyyy",Locale("id","ID")).format(Date()),color=Color(0xFFCCE6FF),fontSize=12.sp) }
  item { Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(Color(0xFF276FB7),Color(0xFF112F69)))).padding(14.dp),verticalArrangement=Arrangement.spacedBy(11.dp)) { listOf("Subuh" to "05:12","Dzuhur" to "12:20","Ashar" to "15:45","Maghrib" to "18:12","Isya" to "19:30").forEachIndexed { i,x -> Row(verticalAlignment=Alignment.CenterVertically) { Icon(Icons.Rounded.WbSunny,null,tint=if(i==3) Color(0xFFFFCB65) else Color(0xFF5CE1F3)); Column(Modifier.weight(1f).padding(start=10.dp)) { Text(x.first,color=Color.White,fontWeight=FontWeight.SemiBold,fontSize=12.sp); Text(x.second,color=Color(0xFFC2DFFF),fontSize=10.sp) }; Text(if(w) "✓ Selesai" else "Belum",color=if(w) Color(0xFF5DE3AD) else Color(0xFFC2DFFF),fontSize=10.sp) } } } }
  item { Text("Kebiasaan harian",color=Color.White,fontSize=17.sp,fontWeight=FontWeight.Bold) }
  item { listOf(Triple("Ibadah",w,onW),Triple("Makan",m,onM),Triple("Tidur",s,onS)).forEach { x -> Row(Modifier.fillMaxWidth().padding(bottom=7.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF1D579B)).clickable { x.third(!x.second) }.padding(12.dp),verticalAlignment=Alignment.CenterVertically) { Icon(Icons.Rounded.CheckCircle,null,tint=Color(0xFF54DDF3)); Text(x.first,Modifier.weight(1f).padding(start=10.dp),color=Color.White,fontWeight=FontWeight.SemiBold); Checkbox(x.second,x.third) } } }
  item { Column(verticalArrangement=Arrangement.spacedBy(7.dp)) { Text("Jarak tempuh",color=Color.White,fontSize=17.sp,fontWeight=FontWeight.Bold); OutlinedTextField(km,onKm,Modifier.fillMaxWidth(),label={Text("Jarak hari ini (km)")},singleLine=true) } }
 }
}

@Composable private fun SettingsPage(surface:Color,ink:Color,muted:Color,dark:Boolean,lang:String,onDark:(Boolean)->Unit,onLang:(String)->Unit) {
 LazyColumn(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF087BFA),Color(0xFF073778),Color(0xFF061B49)))),contentPadding=PaddingValues(19.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  item { Row(verticalAlignment=Alignment.CenterVertically) { Icon(Icons.Rounded.Settings,null,tint=Color.White); Text("Setelan",Modifier.weight(1f).padding(start=10.dp),color=Color.White,fontSize=21.sp,fontWeight=FontWeight.Bold); Icon(Icons.Rounded.Search,null,tint=Color.White) } }
  item { Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF15519A)).padding(16.dp),verticalAlignment=Alignment.CenterVertically) { Box(Modifier.size(48.dp).clip(RoundedCornerShape(50)).background(Brush.linearGradient(listOf(Color(0xFF20C9FF),Color(0xFF075BE9)))),contentAlignment=Alignment.Center) { Text("JS",color=Color.White,fontSize=18.sp,fontWeight=FontWeight.Black) }; Column(Modifier.padding(start=12.dp)) { Text("Jack Storage",color=Color.White,fontWeight=FontWeight.Bold); Text("Versi 1.0.0",color=Color(0xFFBFDEFF),fontSize=10.sp) } } }
  item { Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF15519A)).padding(15.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) { Row(verticalAlignment=Alignment.CenterVertically) { Icon(Icons.Rounded.Language,null,tint=Color(0xFF74D9FF)); Column(Modifier.weight(1f).padding(start=10.dp)) { Text("Bahasa / Language",color=Color.White,fontWeight=FontWeight.SemiBold); Text("Pilih bahasa aplikasi",color=Color(0xFFBFDEFF),fontSize=10.sp) } }; listOf("Indonesia","English").forEach { language -> Row(Modifier.fillMaxWidth().clickable { onLang(language) }.padding(start=35.dp),verticalAlignment=Alignment.CenterVertically) { Text(language,Modifier.weight(1f),color=Color.White,fontSize=12.sp); RadioButton(lang==language,{onLang(language)}) } } } }
  item { Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF15519A)).clickable { onDark(!dark) }.padding(15.dp),verticalAlignment=Alignment.CenterVertically) { Icon(Icons.Rounded.LightMode,null,tint=Color(0xFFFFD66D)); Column(Modifier.weight(1f).padding(start=10.dp)) { Text("Tema",color=Color.White,fontWeight=FontWeight.SemiBold); Text(if(dark) "Gelap" else "Terang",color=Color(0xFFBFDEFF),fontSize=10.sp) }; Switch(dark,onDark) } }
  item { listOf(Triple(Icons.Rounded.Notifications,"Notifikasi","Atur pemberitahuan"),Triple(Icons.Rounded.Security,"Keamanan & Privasi","Perlindungan data"),Triple(Icons.Rounded.Info,"Tentang Aplikasi","Jack Storage • 1.0.0")).forEach { x -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Color(0xFF15519A)).padding(14.dp),verticalAlignment=Alignment.CenterVertically) { Icon(x.first,null,tint=Color(0xFF6DDBFF)); Column(Modifier.weight(1f).padding(start=11.dp)) { Text(x.second,color=Color.White,fontWeight=FontWeight.SemiBold,fontSize=12.sp); Text(x.third,color=Color(0xFFBFDEFF),fontSize=10.sp) }; Icon(Icons.Rounded.ChevronRight,null,tint=Color.White) } } }
 }
}


private fun mediaReadPermissions(): Array<String> = when {
 android.os.Build.VERSION.SDK_INT >= 34 -> arrayOf(
  android.Manifest.permission.READ_MEDIA_IMAGES,
  android.Manifest.permission.READ_MEDIA_VIDEO,
  android.Manifest.permission.READ_MEDIA_AUDIO,
  android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
 )
 android.os.Build.VERSION.SDK_INT >= 33 -> arrayOf(
  android.Manifest.permission.READ_MEDIA_IMAGES,
  android.Manifest.permission.READ_MEDIA_VIDEO,
  android.Manifest.permission.READ_MEDIA_AUDIO
 )
 android.os.Build.VERSION.SDK_INT >= 23 -> arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)
 else -> emptyArray()
}

private fun loadDeviceMedia(context: Context): List<FileItem> {
 val result = mutableListOf<FileItem>()
 val collection = android.provider.MediaStore.Files.getContentUri("external")
 val projection = arrayOf(
  android.provider.MediaStore.Files.FileColumns._ID,
  android.provider.MediaStore.MediaColumns.DISPLAY_NAME,
  android.provider.MediaStore.MediaColumns.MIME_TYPE,
  android.provider.MediaStore.MediaColumns.SIZE
 )
 val selection = "${android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?,?,?)"
 val args = arrayOf("1","2","3")
 runCatching {
  context.contentResolver.query(collection, projection, selection, args,
   "${android.provider.MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { cursor ->
   val idCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Files.FileColumns._ID)
   val nameCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.DISPLAY_NAME)
   val mimeCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.MIME_TYPE)
   val sizeCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.SIZE)
   while(cursor.moveToNext()) {
    val id = cursor.getLong(idCol)
    val uri = android.content.ContentUris.withAppendedId(collection,id)
    result += FileItem(uri.toString(),cursor.getString(nameCol) ?: "Media",cursor.getString(mimeCol) ?: "application/octet-stream",cursor.getLong(sizeCol))
   }
  }
 }
 return result
}

private fun readFiles(p:android.content.SharedPreferences):List<FileItem> = runCatching { val a=JSONArray(p.getString("files","[]")); (0 until a.length()).map { val o=a.getJSONObject(it); FileItem(o.getString("uri"),o.getString("name"),o.getString("mime"),o.optLong("size")) } }.getOrDefault(emptyList())
private fun saveFiles(p:android.content.SharedPreferences,list:List<FileItem>) { val a=JSONArray(); list.forEach { a.put(JSONObject().put("uri",it.uri).put("name",it.name).put("mime",it.mime).put("size",it.size)) }; p.edit().putString("files",a.toString()).apply() }
private fun readMoney(p:android.content.SharedPreferences):List<Money> = runCatching { val a=JSONArray(p.getString("money","[]")); (0 until a.length()).map { val o=a.getJSONObject(it); Money(o.getString("note"),o.getLong("amount"),o.getBoolean("income")) } }.getOrDefault(emptyList())
private fun saveMoney(p:android.content.SharedPreferences,list:List<Money>) { val a=JSONArray(); list.forEach { a.put(JSONObject().put("note",it.note).put("amount",it.amount).put("income",it.income)) }; p.edit().putString("money",a.toString()).apply() }
private fun fileSize(n:Long)=if(n<1024) n.toString()+" B" else if(n<1048576) "%.1f KB".format(n/1024f) else "%.1f MB".format(n/1048576f)

private fun openYouTubeMusic(context: Context) {
 val launch=context.packageManager.getLaunchIntentForPackage("com.google.android.apps.youtube.music")
 if(launch!=null) { launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK); context.startActivity(launch) } else {
  val intent=android.content.Intent(android.content.Intent.ACTION_VIEW,Uri.parse("https://music.youtube.com/")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
  runCatching { context.startActivity(intent) }
 }
}

@Composable private fun FloatingNavItem(p:Page,current:Page,onSelect:(Page)->Unit) {
 val selected=current==p
 val icon=when(p) { Page.Home->Icons.Rounded.Home; Page.Files->Icons.Rounded.Folder; Page.Daily->Icons.Rounded.EventNote; Page.Settings->Icons.Rounded.Settings }
 val label=when(p) { Page.Home->"Beranda"; Page.Files->"File"; Page.Daily->"Harian"; Page.Settings->"Setelan" }
 Column(Modifier.clip(RoundedCornerShape(15.dp)).clickable { onSelect(p) }.padding(horizontal=8.dp,vertical=5.dp),horizontalAlignment=Alignment.CenterHorizontally) { Icon(icon,null,tint=if(selected) Color(0xFF35D6FF) else Color(0xFFBDD9FF),modifier=Modifier.size(21.dp)); Text(label,color=if(selected) Color.White else Color(0xFFBDD9FF),fontSize=9.sp,fontWeight=if(selected) FontWeight.Bold else FontWeight.Normal) }
}
