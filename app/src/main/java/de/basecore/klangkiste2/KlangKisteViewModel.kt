package de.basecore.klangkiste2

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.room.withTransaction
import de.basecore.klangkiste2.core.*
import de.basecore.klangkiste2.data.*
import de.basecore.klangkiste2.playback.PlaybackService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.Executor
import java.util.Locale

data class StorageOverview(
    val appFreeBytes: Long,
    val internalFreeBytes: Long,
    val sdCardFreeBytes: Long?,
    val managedAudioBytes: Long,
    val trackCount: Int,
    val audioPartCount: Int,
    val linkedAudioPartCount: Int,
    val internalTotalBytes: Long,
    val sdTotalBytes: Long?,
    val internalAudioBytes: Long,
    val sdAudioBytes: Long,
    val linkedInternalCount: Int,
    val linkedInternalBytes: Long,
    val linkedSdCount: Int,
    val linkedSdBytes: Long
)

class KlangKisteViewModel(application:Application):AndroidViewModel(application){
 private val app=application.applicationContext
 private val db=KlangKisteDatabase.get(app)
 val tracks:StateFlow<List<TrackWithAudio>> = db.trackDao().observeAll().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
 val settings:StateFlow<AppSettingsEntity> = db.settingsDao().observe().map{it?:AppSettingsEntity()}.stateIn(viewModelScope,SharingStarted.Eagerly,AppSettingsEntity())
 val events:StateFlow<List<PlaybackEventEntity>> = db.statsDao().observeAll().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
 val nfcPlaylists:StateFlow<List<NfcPlaylistWithItems>> = db.nfcPlaylistDao().observeAll().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
 private val _message=MutableStateFlow("");val message=_message.asStateFlow()
 private val _errorReport=MutableStateFlow<ErrorReport?>(null);val errorReport=_errorReport.asStateFlow()
 private val _pendingCrashReport=MutableStateFlow<ErrorReport?>(null);val pendingCrashReport=_pendingCrashReport.asStateFlow()
 private val _isChildMode=MutableStateFlow(false);val isChildMode=_isChildMode.asStateFlow()
 private val _childLibraryOpen=MutableStateFlow(false);val childLibraryOpen=_childLibraryOpen.asStateFlow()
 private val _isPlaying=MutableStateFlow(false);val isPlaying=_isPlaying.asStateFlow()
 private val _currentTrackId=MutableStateFlow<String?>(null);val currentTrackId=_currentTrackId.asStateFlow()
 private val _positionMs=MutableStateFlow(0L);val positionMs=_positionMs.asStateFlow()
 private val _durationMs=MutableStateFlow(0L);val durationMs=_durationMs.asStateFlow()
 private val _volume=MutableStateFlow(0.75f);val volume=_volume.asStateFlow()
 private val _sleeping=MutableStateFlow(false);val sleeping=_sleeping.asStateFlow()
 private val _blackout=MutableStateFlow(false);val blackout=_blackout.asStateFlow()
 private val _sleepSeconds=MutableStateFlow(0);val sleepSeconds=_sleepSeconds.asStateFlow()
 private val sleepPrefs=app.getSharedPreferences("sleep_timer",Context.MODE_PRIVATE)
 private val _sleepStoryLimit=MutableStateFlow(sleepPrefs.getInt("story_limit",0).coerceIn(0,99))
 val sleepStoryLimit=_sleepStoryLimit.asStateFlow()
 private val _sleepStoriesRemaining=MutableStateFlow(_sleepStoryLimit.value)
 val sleepStoriesRemaining=_sleepStoriesRemaining.asStateFlow()
 private val _faceDown=MutableStateFlow(false);val faceDown=_faceDown.asStateFlow()
 private val _ttsAvailable=MutableStateFlow(false);val ttsAvailable=_ttsAvailable.asStateFlow()
 private val _storageOverview=MutableStateFlow<StorageOverview?>(null);val storageOverview=_storageOverview.asStateFlow()
 private val _nfcCounts=MutableStateFlow<Map<String,Int>>(emptyMap());val nfcCounts=_nfcCounts.asStateFlow()
 private var controller:MediaController?=null
 private var progressJob:Job?=null
 private var sleepJob:Job?=null
 private var sleepPlayer:MediaPlayer?=null
 private var sessionStartMs:Long?=null
 private val statsWriteMutex=Mutex()
 private var lastSavedAt=0L
 private var pairingTrackId:String?=null
 private var pairingPlaylistId:String?=null
 private var tts:TextToSpeech?=null
 private var ttsStatus="Keine deutsche Stimme verfügbar."
 private var lastAction="App gestartet"
 private val importer by lazy { ImportCoordinator(app,db,viewModelScope,{ _message.value=it },{ reportError(it) }) }
 val candidates get()=importer.candidates

 private val voicePrompts by lazy { CustomVoicePromptManager(app) }
 private val _voiceRecordingPrompt=MutableStateFlow<CustomVoicePrompt?>(null)
 val voiceRecordingPrompt=_voiceRecordingPrompt.asStateFlow()
 private val _voicePendingPrompt=MutableStateFlow<CustomVoicePrompt?>(null)
 val voicePendingPrompt=_voicePendingPrompt.asStateFlow()
 private val _voiceHasRecording=MutableStateFlow<Map<CustomVoicePrompt,Boolean>>(emptyMap())
 val voiceHasRecording=_voiceHasRecording.asStateFlow()
 private val _voicePromptStatus=MutableStateFlow<Map<CustomVoicePrompt,String>>(emptyMap())
 val voicePromptStatus=_voicePromptStatus.asStateFlow()
 private var voicePlayer:MediaPlayer?=null

 private val listener=object:Player.Listener{
  override fun onIsPlayingChanged(playing:Boolean){
   _isPlaying.value=playing
   if(playing){
    if(_sleeping.value){controller?.pause();return}
    if(sessionStartMs==null){sessionStartMs=System.currentTimeMillis();logAsync("play",_currentTrackId.value,"Wiedergabe gestartet")}
    if(_sleepStoryLimit.value==0&&settings.value.sleepTimerMinutes>0&&sleepJob?.isActive!=true&&_sleepSeconds.value<=0)startSleepTimer(settings.value.sleepTimerMinutes)
   }else finishSession()
  }
  override fun onMediaItemTransition(mediaItem:MediaItem?,reason:Int){mediaItem?.mediaId?.takeIf{it.isNotBlank()}?.let{_currentTrackId.value=it}}
  override fun onPlaybackStateChanged(state:Int){
   if(state!=Player.STATE_ENDED)return
   val id=controller?.currentMediaItem?.mediaId?.takeIf{it.isNotBlank()}?:return
   viewModelScope.launch{db.trackDao().get(id)?.let{db.trackDao().upsert(it.copy(completed=true,lastTrackIndex=0,lastPositionMs=0))};log("completed",id,0.0,"Vollständig gehört")}
   if(!_sleeping.value&&_sleepStoriesRemaining.value>0){
    _sleepStoriesRemaining.value-=1
    if(_sleepStoriesRemaining.value==0)startSleepView()
   }
  }
  override fun onPlayerError(error:PlaybackException){
   ErrorLog.add("playback error: ${error.message}")
   reportError(ErrorMessages.playbackFailed(error.message?:"Unbekannter Wiedergabefehler"))
  }
 }
 init{
  viewModelScope.launch{val s=db.settingsDao().get();if(s==null)db.settingsDao().upsert(AppSettingsEntity())else _isChildMode.value=s.startMode=="kids"}
  viewModelScope.launch{db.nfcTagDao().observeCounts().collect{counts->_nfcCounts.value=counts.associate{it.trackId to it.count}}}
  viewModelScope.launch{tracks.collect{refreshStorageOverview()}}
  installCrashHandler()
  checkPendingCrashReport()
  connectController()
  restoreLastTrack()
  refreshVoicePrompts()
  tts = TextToSpeech(app) { status ->
   val engine = tts
   val germanVoice = engine?.voices?.firstOrNull { it.locale.language.equals("de", true) && !it.isNetworkConnectionRequired }
       ?: engine?.voices?.firstOrNull { it.locale.language.equals("de", true) }
   if (status == TextToSpeech.SUCCESS && engine != null && germanVoice != null) {
       engine.language = germanVoice.locale
       engine.voice = germanVoice
       _ttsAvailable.value = true
       ttsStatus = "Deutsche Stimme: ${germanVoice.name}"
   } else {
       _ttsAvailable.value = false
       ttsStatus = "Keine deutsche TTS-Stimme verfügbar. Eine englische Stimme wird nicht für deutschen Text verwendet."
   }
  }
  progressJob=viewModelScope.launch{while(isActive){delay(1000);val c=controller;if(c!=null){_positionMs.value=c.currentPosition.coerceAtLeast(0);_durationMs.value=c.duration.takeIf{it!=C.TIME_UNSET&&it>0}?:0L;if(c.isPlaying&&System.currentTimeMillis()-lastSavedAt>=5000){lastSavedAt=System.currentTimeMillis();persistPosition()}}}}
 }
 private fun connectController(){
  val future=MediaController.Builder(app,SessionToken(app,ComponentName(app,PlaybackService::class.java))).buildAsync()
  future.addListener(Runnable{runCatching{future.get()}.onSuccess{c->controller=c;c.addListener(listener);_currentTrackId.value=c.currentMediaItem?.mediaId;_isPlaying.value=c.isPlaying}.onFailure{ErrorLog.add("controller connect failed: ${it.message}");reportError(ErrorMessages.playbackFailed("Media3-Verbindung fehlgeschlagen: ${it.message}"))}},Executor{it.run()})
 }
 fun showMessage(text:String){_message.value=text}
 fun clearMessage(){_message.value=""}
 fun reportError(report:ErrorReport){val enriched=report.copy(lastAction=lastAction,screen=if(_isChildMode.value)"Kindermodus" else "Elternbereich",freeStorageBytes=usableSpace(app.filesDir.absolutePath),trackCount=tracks.value.size);ErrorLog.add("error: ${enriched.technicalDetail}");_errorReport.value=enriched;_message.value=enriched.userMessage;if(_isChildMode.value)playErrorNotice()}
 fun clearErrorReport(){_errorReport.value=null}
 fun openErrorReport(){if(_errorReport.value==null)_errorReport.value=ErrorMessages.manual()}
 fun clearPendingCrashReport(){_pendingCrashReport.value=null}
 fun checkPendingCrashReport(){val saved=CrashReportStore.load(app.filesDir);if(saved!=null){_pendingCrashReport.value=saved;CrashReportStore.clear(app.filesDir)}}
 private fun setLastAction(action:String){lastAction=action;ErrorLog.add(action)}
 private fun installCrashHandler(){val defaultHandler=Thread.getDefaultUncaughtExceptionHandler();Thread.setDefaultUncaughtExceptionHandler{thread,throwable->ErrorLog.add("crash: ${throwable.message}");runCatching{CrashReportStore.save(app.filesDir,ErrorMessages.crash(throwable.stackTraceToString().take(4000),ErrorLog.snapshot()).copy(lastAction=lastAction,screen=if(_isChildMode.value)"Kindermodus" else "Elternbereich",freeStorageBytes=usableSpace(app.filesDir.absolutePath),trackCount=tracks.value.size))};defaultHandler?.uncaughtException(thread,throwable)}}
 fun setChildMode(enabled:Boolean){_isChildMode.value=enabled;_childLibraryOpen.value=false;if(!enabled)_faceDown.value=false}
 fun setStartInKids(enabled:Boolean){updateSettings{it.copy(startMode=if(enabled)"kids" else "parent")}}
 fun openChildLibrary(open:Boolean){_childLibraryOpen.value=open}
 fun setFaceDown(value:Boolean){_faceDown.value=value&&settings.value.ecoMode&&_isChildMode.value}
 fun updateSettings(change:(AppSettingsEntity)->AppSettingsEntity){viewModelScope.launch{val next=change(settings.value);if(!next.ecoMode)_faceDown.value=false;db.settingsDao().upsert(next)}}
 fun playTrack(item:TrackWithAudio){
  viewModelScope.launch{
   if(tagStartPending)tagStartPending=false else{activePlaylistUid=null;activeNfcUid=null;tagPresent=false}
   if(_sleeping.value)return@launch
   setLastAction("Wiedergabe gestartet")
   val parts=item.audioParts.sortedBy{it.position};if(parts.isEmpty()){ErrorLog.add("missing audio for ${item.track.id}");reportError(ErrorMessages.missingAudio());return@launch}
   val c=controller?:run{_message.value="Player wird verbunden. Bitte kurz warten.";return@launch}
   val meta=MediaMetadata.Builder().setTitle(item.track.title).setArtist("KlangKiste").build()
   val queue=parts.map{MediaItem.Builder().setMediaId(item.track.id).setUri(Uri.parse(it.uriString)).setMediaMetadata(meta).build()}
   c.setMediaItems(queue,item.track.lastTrackIndex.coerceIn(0,queue.lastIndex),item.track.lastPositionMs.coerceAtLeast(0));c.prepare();runCatching{c.volume=playbackGain()};c.play()
   _currentTrackId.value=item.track.id;db.trackDao().upsert(item.track.copy(lastPlayedAt=System.currentTimeMillis()));updateSettings{it.copy(lastTrackId=item.track.id)}
  }
 }
 fun playNfcPlaylist(playlist:NfcPlaylistWithItems){
  viewModelScope.launch{
   tagStartPending=false
   if(_sleeping.value)return@launch
   val playable=NfcPlaylistQueue.orderedTracks(playlist.items,tracks.value)
   if(playable.isEmpty()){_message.value="Die NFC-Playlist enthält keine abspielbaren Titel.";return@launch}
   val c=controller?:run{_message.value="Player wird verbunden. Bitte kurz warten.";return@launch}
   setLastAction("NFC-Playlist gestartet")
   val queue=playable.flatMap{item->
    val meta=MediaMetadata.Builder().setTitle(item.track.title).setArtist("KlangKiste").build()
    item.audioParts.sortedBy{it.position}.map{part->
     MediaItem.Builder().setMediaId(item.track.id).setUri(Uri.parse(part.uriString)).setMediaMetadata(meta).build()
    }
   }
   val startIndex=pendingPlaylistIndex.coerceIn(0,queue.lastIndex);val startPos=pendingPlaylistPos.coerceAtLeast(0L);pendingPlaylistIndex=0;pendingPlaylistPos=0L
   c.setMediaItems(queue,startIndex,startPos);c.prepare();runCatching{c.volume=playbackGain()};c.play()
   _currentTrackId.value=playable.first().track.id
   logAsync("nfc_playlist_start",playable.first().track.id,"${playlist.playlist.name}: ${playable.size} Titel")
  }
 }
 fun createNfcPlaylist(name:String,description:String=""){
  viewModelScope.launch{
   val trimmed=name.trim()
   if(trimmed.isEmpty()){_message.value="Bitte einen Namen für die NFC-Playlist eingeben.";return@launch}
   db.nfcPlaylistDao().upsert(NfcPlaylistEntity(name=trimmed,description=description.trim()))
   _message.value="NFC-Playlist erstellt."
  }
 }
 fun renameNfcPlaylist(id:String,name:String,description:String=""){
  viewModelScope.launch{
   val playlist=db.nfcPlaylistDao().get(id)?.playlist?:return@launch
   val trimmed=name.trim()
   if(trimmed.isEmpty())return@launch
   db.nfcPlaylistDao().upsert(playlist.copy(name=trimmed,description=description.trim(),updatedAt=System.currentTimeMillis()))
   _message.value="NFC-Playlist gespeichert."
  }
 }
 fun deleteNfcPlaylist(id:String){
  viewModelScope.launch{
   db.nfcPlaylistDao().delete(id)
   _message.value="NFC-Playlist gelöscht."
  }
 }
 fun addTrackToNfcPlaylist(playlistId:String,trackId:String,startPositionMs:Long=0L){
  viewModelScope.launch{
   val playlist=db.nfcPlaylistDao().get(playlistId)?:return@launch
   if(playlist.items.any{it.trackId==trackId}){_message.value="Der Titel ist bereits in dieser NFC-Playlist.";return@launch}
   val nextPosition=(playlist.items.maxOfOrNull{it.position}?:-1)+1
   db.nfcPlaylistDao().insertItems(listOf(NfcPlaylistItemEntity(playlistId=playlistId,trackId=trackId,position=nextPosition,startPositionMs=startPositionMs.coerceAtLeast(0L))))
   db.nfcPlaylistDao().upsert(playlist.playlist.copy(updatedAt=System.currentTimeMillis()))
   _message.value="Titel zur NFC-Playlist hinzugefügt."
  }
 }
 fun addTracksToNfcPlaylist(playlistId:String,trackIds:Collection<String>){
  viewModelScope.launch{
   val playlist=db.nfcPlaylistDao().get(playlistId)?:return@launch
   val wanted=trackIds.distinct()
   val existing=playlist.items.map{it.trackId}.toSet()
   var next=(playlist.items.maxOfOrNull{it.position}?:-1)+1
   val fresh=wanted.filter{it !in existing}.map{id->NfcPlaylistItemEntity(playlistId=playlistId,trackId=id,position=next++)}
   if(fresh.isEmpty()){_message.value="Alle gewählten Titel sind bereits in dieser Playlist.";return@launch}
   db.nfcPlaylistDao().insertItems(fresh)
   db.nfcPlaylistDao().upsert(playlist.playlist.copy(updatedAt=System.currentTimeMillis()))
   val skipped=wanted.size-fresh.size
   _message.value=if(skipped>0)"${fresh.size} Titel hinzugefügt, $skipped waren schon enthalten." else "${fresh.size} Titel zur Playlist hinzugefügt."
  }
 }
 fun setNfcPlaylistItemStart(item:NfcPlaylistItemEntity,startPositionMs:Long){
  viewModelScope.launch{
   val playlist=db.nfcPlaylistDao().get(item.playlistId)?:return@launch
   val updated=playlist.items.map{if(it.id==item.id)it.copy(startPositionMs=startPositionMs.coerceAtLeast(0L))else it}
   db.nfcPlaylistDao().replaceItems(item.playlistId,updated)
  }
 }
 fun removeNfcPlaylistItem(item:NfcPlaylistItemEntity){
  viewModelScope.launch{
   val playlist=db.nfcPlaylistDao().get(item.playlistId)?:return@launch
   val remaining=playlist.items.filterNot{it.id==item.id}.sortedBy{it.position}
   db.nfcPlaylistDao().replaceItems(item.playlistId,remaining.mapIndexed{index,entry->entry.copy(position=index)})
   _message.value="Titel aus NFC-Playlist entfernt."
  }
 }
 fun moveNfcPlaylistItem(item:NfcPlaylistItemEntity,up:Boolean){
  viewModelScope.launch{
   val playlist=db.nfcPlaylistDao().get(item.playlistId)?:return@launch
   val sorted=playlist.items.sortedBy{it.position}
   val index=sorted.indexOfFirst{it.id==item.id}
   if(index<0)return@launch
   val target=if(up)index-1 else index+1
   if(target<0||target>=sorted.size)return@launch
   val reordered=sorted.toMutableList()
   val moved=reordered.removeAt(index)
   reordered.add(target,moved)
   db.nfcPlaylistDao().replaceItems(item.playlistId,reordered.mapIndexed{position,entry->entry.copy(position=position)})
  }
 }
 fun beginNfcPlaylistPairing(playlistId:String){
  pairingPlaylistId=playlistId
  pairingTrackId=null
  pairingStop=false
  _message.value="Jetzt NFC-Tag an das Gerät halten."
 }
 private val nfcPrefs=app.getSharedPreferences("nfc_behavior",Context.MODE_PRIVATE)
 private val _nfcMode=MutableStateFlow(nfcPrefs.getString("mode","toniebox")?:"toniebox");val nfcMode=_nfcMode.asStateFlow()
 private val _nfcStopOnRemove=MutableStateFlow(nfcPrefs.getBoolean("stop_on_remove",true));val nfcStopOnRemove=_nfcStopOnRemove.asStateFlow()
 private val _nfcStopTag=MutableStateFlow(nfcPrefs.getString("stop_uid",null));val nfcStopTag=_nfcStopTag.asStateFlow()
 private var pairingStop=false
 private var activeNfcUid:String?=null
 private var activePlaylistUid:String?=null
 private var tagPresent=false
 private var tagStartPending=false
 private var pendingPlaylistIndex=0
 private var pendingPlaylistPos=0L
 fun setNfcMode(mode:String){if(mode !in setOf("toniebox","resume","restart"))return;nfcPrefs.edit().putString("mode",mode).apply();_nfcMode.value=mode}
 fun setNfcStopOnRemove(stop:Boolean){nfcPrefs.edit().putBoolean("stop_on_remove",stop).apply();_nfcStopOnRemove.value=stop}
 fun beginStopTagPairing(){pairingStop=true;_message.value="Jetzt den Stopp-NFC-Tag an das Gerät halten."}
 fun clearStopTag(){pairingStop=false;nfcPrefs.edit().remove("stop_uid").apply();_nfcStopTag.value=null;_message.value="Stopp-Tag entfernt."}
 private fun stopByTag(){flushCurrent();controller?.pause();tagPresent=false;logAsync("nfc_stop_tag",_currentTrackId.value,"Stopp-Tag")}
 private fun resumeForTag(uid:String):Boolean=when(_nfcMode.value){"resume"->true;"restart"->false;else->nfcPrefs.getString("last_uid",null)==uid}
 private fun rememberTag(uid:String){nfcPrefs.edit().putString("last_uid",uid).apply();activeNfcUid=uid;tagPresent=true}
 private fun tagAlreadyActive(uid:String):Boolean{
  val c=controller?:return false
  if(!tagPresent||activeNfcUid!=uid||c.mediaItemCount==0)return false
  if(!_sleeping.value&&!c.isPlaying)c.play()
  return true
 }
 private fun savePlaylistResume(c:MediaController){val uid=activePlaylistUid?:return;nfcPrefs.edit().putString("pl_$uid","${c.currentMediaItemIndex}|${c.currentPosition.coerceAtLeast(0)}").apply()}
 private fun flushCurrent(){
  val c=controller?:return
  if(c.mediaItemCount==0)return
  if(activePlaylistUid!=null){savePlaylistResume(c);return}
  val id=c.currentMediaItem?.mediaId?.takeIf{it.isNotBlank()}?:_currentTrackId.value?:return
  val index=c.currentMediaItemIndex.coerceAtLeast(0)
  val position=c.currentPosition.coerceAtLeast(0)
  viewModelScope.launch{db.trackDao().get(id)?.let{db.trackDao().upsert(it.copy(lastTrackIndex=index,lastPositionMs=position,lastPlayedAt=System.currentTimeMillis()))}}
 }
 private fun playTrackForTag(uid:String,item:TrackWithAudio){
  if(tagAlreadyActive(uid)){logAsync("nfc_debug",item.track.id,"übersprungen: aktiv=$activeNfcUid modus=${_nfcMode.value}");return}
  flushCurrent()
  val resume=resumeForTag(uid)
  logAsync("nfc_debug",item.track.id,"start: tag=$uid modus=${_nfcMode.value} fortsetzen=$resume")
  val start=if(resume)item else item.copy(track=item.track.copy(lastTrackIndex=0,lastPositionMs=0L))
  tagStartPending=true
  playTrack(start)
  rememberTag(uid);activePlaylistUid=null
 }
 private fun playPlaylistForTag(uid:String,playlist:NfcPlaylistWithItems){
  if(tagAlreadyActive(uid)){logAsync("nfc_debug",null,"Playlist übersprungen: aktiv=$activeNfcUid modus=${_nfcMode.value}");return}
  flushCurrent()
  val saved=if(resumeForTag(uid))nfcPrefs.getString("pl_$uid",null)?.split("|") else null
  pendingPlaylistIndex=saved?.getOrNull(0)?.toIntOrNull()?:0
  pendingPlaylistPos=saved?.getOrNull(1)?.toLongOrNull()?:0L
  tagStartPending=true
  playNfcPlaylist(playlist)
  rememberTag(uid);activePlaylistUid=uid
 }
 fun onNfcTagRemoved(uid:String){
  if(!_nfcStopOnRemove.value||!tagPresent||activeNfcUid!=uid)return
  tagPresent=false
  flushCurrent()
  controller?.pause()
  logAsync("nfc_removed",_currentTrackId.value,"Tag abgenommen: $uid")
 }
 fun togglePlay(){val c=controller;if(c==null||c.mediaItemCount==0){if(_isChildMode.value){(tracks.value.firstOrNull{it.track.id==settings.value.lastTrackId&&it.audioParts.isNotEmpty()}?:tracks.value.firstOrNull{it.audioParts.isNotEmpty()})?.let(::playTrack);return};_message.value="Wähle zuerst ein Hörspiel.";return};if(c.isPlaying)c.pause()else c.play()}
 private fun restoreLastTrack(){
  viewModelScope.launch{
   val id=db.settingsDao().get()?.lastTrackId?.takeIf{it.isNotBlank()}?:return@launch
   val item=withTimeoutOrNull(10000){tracks.first{list->list.any{it.track.id==id}}}?.firstOrNull{it.track.id==id}?:return@launch
   withTimeoutOrNull(10000){while(controller==null)delay(100)}
   val c=controller?:return@launch
   if(c.mediaItemCount>0)return@launch
   val parts=item.audioParts.sortedBy{it.position};if(parts.isEmpty())return@launch
   val meta=MediaMetadata.Builder().setTitle(item.track.title).setArtist("KlangKiste").build()
   val queue=parts.map{MediaItem.Builder().setMediaId(item.track.id).setUri(Uri.parse(it.uriString)).setMediaMetadata(meta).build()}
   c.setMediaItems(queue,item.track.lastTrackIndex.coerceIn(0,queue.lastIndex),item.track.lastPositionMs.coerceAtLeast(0));c.prepare();runCatching{c.volume=playbackGain()}
   _currentTrackId.value=item.track.id
   setLastAction("Letztes Hörspiel wiederhergestellt")
  }
 }
 fun seekTo(ms:Long){controller?.seekTo(ms.coerceAtLeast(0))}
 fun skipForward(){controller?.let{it.seekTo((it.currentPosition+30000).coerceAtMost(it.duration.takeIf{d->d!=C.TIME_UNSET&&d>0}?:Long.MAX_VALUE));logAsync("seek",_currentTrackId.value,"+30 Sekunden")}}
 fun skipBack(){controller?.let{it.seekTo((it.currentPosition-30000).coerceAtLeast(0));logAsync("control",_currentTrackId.value,"Reset")}}
 fun restartPlaylist(){controller?.seekTo(0,0);logAsync("control",_currentTrackId.value,"Reset")}
 fun nextFileOrCue(){val c=controller?:return;val track=tracks.value.firstOrNull{it.track.id==_currentTrackId.value}?.track;val chapter=track?.cueJson?.let{CueParserJson.parse(it)}.orEmpty().firstOrNull{it.timeSeconds*1000>c.currentPosition+2000};if(chapter!=null){c.seekTo(c.currentMediaItemIndex,(chapter.timeSeconds*1000).toLong())}else if(c.currentMediaItemIndex+1<c.mediaItemCount)c.seekToNextMediaItem()else _message.value="Ende der Playlist"}
 private fun playbackGain():Float{val level=_volume.value.coerceIn(0f,1f)*settings.value.maxVolume.coerceIn(0f,1f);return level*level}
 fun adjustVolume(delta:Float){_volume.value=(_volume.value+delta).coerceIn(0f,1f);val gain=playbackGain();runCatching{controller?.volume=gain};runCatching{sleepPlayer?.setVolume(gain,gain)};logAsync("volume",_currentTrackId.value,"${(_volume.value*100).toInt()}%")}
 fun playTestTone(){runCatching{MediaPlayer.create(app,R.raw.limit)?.apply{val v=settings.value.maxVolume;setVolume(v*v,v*v);setOnCompletionListener{it.release()};start()}?:run{_message.value="Testton nicht verfügbar."}}.onFailure{_message.value="Testtonfehler: ${it.message}"}}
 fun setSleepStoryLimit(count:Int){
  if(count !in 1..99){reportError(ErrorMessages.invalidInput("Hörspiele pro Schlafphase","Bitte eine Zahl zwischen 1 und 99 eingeben."));return}
  _sleepStoryLimit.value=count
  _sleepStoriesRemaining.value=count
  sleepPrefs.edit().putInt("story_limit",count).apply()
  cancelRunningSleepTimer()
 }
 fun setSleepTimer(minutes:Double){
  if(minutes.isNaN()||minutes<0.0){reportError(ErrorMessages.invalidInput("Schlaf-Timer","Bitte eine gültige Anzahl Minuten eingeben."));return}
  _sleepStoryLimit.value=0
  _sleepStoriesRemaining.value=0
  sleepPrefs.edit().remove("story_limit").apply()
  updateSettings{it.copy(sleepTimerMinutes=minutes.coerceAtLeast(0.0))}
  cancelRunningSleepTimer()
  if(minutes>0&&_isPlaying.value)startSleepTimer(minutes)
 }
 private fun cancelRunningSleepTimer(){
  sleepJob?.cancel();sleepJob=null
  app.startService(Intent(app,PlaybackService::class.java).setAction(PlaybackService.ACTION_CANCEL_SLEEP))
 }
 private fun startSleepTimer(minutes:Double){sleepJob?.cancel();val seconds=(minutes*60).toInt().coerceAtLeast(1);_sleepSeconds.value=seconds;app.startService(Intent(app,PlaybackService::class.java).setAction(PlaybackService.ACTION_SET_SLEEP).putExtra(PlaybackService.EXTRA_SECONDS,seconds.toLong()));sleepJob=viewModelScope.launch{while(_sleepSeconds.value>0&&isActive){delay(1000);if(_isPlaying.value)_sleepSeconds.value=(_sleepSeconds.value-1).coerceAtLeast(0)};if(_sleepSeconds.value==0&&isActive)startSleepView()}}
 private fun startSleepView(){
  if(_sleeping.value)return
  _sleeping.value=true
  controller?.pause()
  logAsync("sleep_start",_currentTrackId.value,"Schlafansicht")
  playSleepSound()
  sleepJob=viewModelScope.launch{delay(60000);_blackout.value=true;logAsync("sleep_blackout",_currentTrackId.value,"Schwarzes Overlay")}
 }
 private fun playSleepSound(){
  releaseSleepSound()
  releaseVoicePlayer()
  val gain=playbackGain()
  if(gain==0f)return
  runCatching{
   val player=when(val source=voicePrompts.source(CustomVoicePrompt.GOODNIGHT)){
    is VoicePromptSource.Saved -> MediaPlayer.create(app,Uri.fromFile(source.file))
    is VoicePromptSource.Bundled -> MediaPlayer.create(app,source.resourceId)
    VoicePromptSource.Unavailable -> null
   } ?: MediaPlayer.create(app,R.raw.gutenacht)
   if(player==null)return
   sleepPlayer=player
   player.setVolume(gain,gain)
   player.setOnCompletionListener{if(sleepPlayer===it)releaseSleepSound()}
   player.setOnErrorListener{p,_,_->if(sleepPlayer===p)releaseSleepSound();true}
   player.start()
  }.onFailure{releaseSleepSound()}
 }
 private fun releaseSleepSound(){val player=sleepPlayer;sleepPlayer=null;player?.release()}
 fun dismissSleepView(){cancelRunningSleepTimer();releaseSleepSound();_sleeping.value=false;_blackout.value=false;_sleepStoriesRemaining.value=_sleepStoryLimit.value;setChildMode(false)}
 private fun finishSession(){val start=sessionStartMs?:return;sessionStartMs=null;val seconds=(System.currentTimeMillis()-start)/1000.0;if(seconds>2)logAsync("stop",_currentTrackId.value,"Wiedergabe pausiert",seconds);persistPosition()}
 private fun persistPosition(){flushCurrent()}
 fun resetStatistics(){
  viewModelScope.launch{
   statsWriteMutex.withLock{
    if(sessionStartMs!=null)sessionStartMs=System.currentTimeMillis()
    try{
     db.statsDao().clear()
     showMessage("Statistik zurückgesetzt.")
    }catch(cancelled:CancellationException){
     throw cancelled
    }catch(error:android.database.sqlite.SQLiteException){
     ErrorLog.add("statistics reset failed: ${error.message}")
     showMessage("Die Statistik konnte nicht zurückgesetzt werden.")
    }
   }
  }
 }
 private suspend fun log(type:String,id:String?,duration:Double,detail:String){
  statsWriteMutex.withLock{db.statsDao().insert(PlaybackEventEntity(timestamp=System.currentTimeMillis(),type=type,trackId=id,durationSec=duration,details=detail))}
 }
 private fun logAsync(type:String,id:String?,detail:String,duration:Double=0.0){viewModelScope.launch{log(type,id,duration,detail)}}
 fun toggleHidden(track:TrackEntity){viewModelScope.launch{db.trackDao().upsert(track.copy(hiddenInLibrary=!track.hiddenInLibrary))}}
 fun setAllHidden(hidden:Boolean){viewModelScope.launch{db.trackDao().setAllHidden(hidden);_message.value=if(hidden)"Alle Inhalte ausgeblendet." else "Alle Inhalte sichtbar."}}
 fun deleteTrack(track:TrackEntity){viewModelScope.launch{db.trackDao().delete(track.id);_message.value="Eintrag gelöscht."}}
 fun saveEditedTrack(track:TrackEntity){viewModelScope.launch{db.trackDao().upsert(track);_message.value="Änderungen gespeichert."}}
 fun beginNfcPairing(trackId:String){pairingStop=false;pairingTrackId=trackId;pairingPlaylistId=null;_message.value="Jetzt NFC-Tag an das Gerät halten."}
 private fun reverseUid(hex:String):String=hex.chunked(2).reversed().joinToString("")
 val nfcTags:StateFlow<List<NfcTagEntity>> = db.nfcTagDao().observeAll().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
 private val _nfcConflict=MutableStateFlow<NfcConflict?>(null);val nfcConflict=_nfcConflict.asStateFlow()
 private suspend fun assignNfc(uid:String,trackId:String?,playlistId:String?){
  for(u in listOf(uid,reverseUid(uid)).distinct()){db.nfcTagDao().delete(u);db.nfcPlaylistDao().clearUid(u)}
  if(trackId!=null)db.nfcTagDao().upsert(NfcTagEntity(uid,trackId))
  else if(playlistId!=null)db.nfcPlaylistDao().get(playlistId)?.playlist?.let{db.nfcPlaylistDao().upsert(it.copy(nfcUid=uid,updatedAt=System.currentTimeMillis()))}
 }
 private suspend fun requestNfcAssign(uid:String,trackId:String?,playlistId:String?){
  val targetLabel=if(trackId!=null)"Hörbuch „${tracks.value.firstOrNull{it.track.id==trackId}?.track?.title?:"?"}“" else "Playlist „${playlistId?.let{db.nfcPlaylistDao().get(it)?.playlist?.name}?:"?"}“"
  for(u in listOf(uid,reverseUid(uid)).distinct()){
   val tag=db.nfcTagDao().get(u)
   if(tag!=null){
    if(trackId!=null&&tag.trackId==trackId){_message.value="Dieser Tag ist bereits diesem Hörbuch zugeordnet.";return}
    val owner="Hörbuch „${tracks.value.firstOrNull{it.track.id==tag.trackId}?.track?.title?:"?"}“"
    _nfcConflict.value=NfcConflict(uid,owner,targetLabel,trackId,playlistId);return
   }
   val pl=db.nfcPlaylistDao().getByNfcUid(u)
   if(pl!=null){
    if(playlistId!=null&&pl.playlist.id==playlistId){_message.value="Dieser Tag ist bereits dieser Playlist zugeordnet.";return}
    _nfcConflict.value=NfcConflict(uid,"Playlist „${pl.playlist.name}“",targetLabel,trackId,playlistId);return
   }
  }
  assignNfc(uid,trackId,playlistId)
  _message.value="NFC-Tag gespeichert: $uid"
 }
 fun confirmNfcConflict(){val c=_nfcConflict.value?:return;_nfcConflict.value=null;viewModelScope.launch{assignNfc(c.uid,c.forTrackId,c.forPlaylistId);logAsync("nfc_reassign",c.forTrackId,"Tag ${c.uid} von ${c.ownerLabel} zu ${c.targetLabel}");_message.value="NFC-Tag zugewiesen: ${c.uid}"}}
 fun dismissNfcConflict(){_nfcConflict.value=null;_message.value="Zuordnung abgebrochen."}
 fun deleteNfcTag(uid:String){viewModelScope.launch{db.nfcTagDao().delete(uid);logAsync("nfc_tag_deleted",null,"Tag $uid entfernt");_message.value="NFC-Tag entfernt."}}
 fun onNfcTag(uid:String){viewModelScope.launch{val normalized=uid.replace(Regex("[:\\-\\s]"),"").uppercase(Locale.ROOT);log("scan",_currentTrackId.value,0.0,uid);if(pairingStop){pairingStop=false;nfcPrefs.edit().putString("stop_uid",normalized).apply();_nfcStopTag.value=normalized;_message.value="Stopp-Tag gespeichert.";return@launch};if(_isChildMode.value){if(normalized==nfcPrefs.getString("stop_uid",null)){stopByTag();return@launch};val tag=db.nfcTagDao().get(normalized)?:db.nfcTagDao().get(reverseUid(normalized));if(tag!=null){val item=tracks.value.firstOrNull{it.track.id==tag.trackId};if(item!=null){playTrackForTag(normalized,item);return@launch}}
  val playlist=db.nfcPlaylistDao().getByNfcUid(normalized)?:db.nfcPlaylistDao().getByNfcUid(reverseUid(normalized));if(playlist!=null){playPlaylistForTag(normalized,playlist);return@launch}
  _message.value="Unbekannter NFC-Tag: $normalized";logAsync("nfc_unknown",null,"UID $normalized ist nicht angelernt")
 }else{val target=pairingTrackId;if(target!=null){pairingTrackId=null;requestNfcAssign(normalized,target,null);return@launch}
  val playlistId=pairingPlaylistId;if(playlistId!=null){pairingPlaylistId=null;requestNfcAssign(normalized,null,playlistId);return@launch}
  _message.value="NFC-Tag erkannt: $uid"}}}
 fun speakTitle(title:String){if(!_ttsAvailable.value){_message.value=ttsStatus;return};tts?.speak(title,TextToSpeech.QUEUE_FLUSH,null,"klangkiste-title")}
 fun clearAll(){viewModelScope.launch{controller?.stop();db.withTransaction{db.trackDao().deleteAll();db.nfcTagDao().clear();db.nfcPlaylistDao().clear();db.statsDao().clear()};_message.value="Bibliothek und Verlauf geleert."}}

 fun refreshVoicePrompts(){
  _voiceHasRecording.value=CustomVoicePrompt.entries.associateWith{voicePrompts.hasSaved(it)}
 }

 fun startVoiceRecording(prompt:CustomVoicePrompt){
  viewModelScope.launch{
   if(voicePrompts.isRecording())return@launch
   controller?.pause()
   releaseVoicePlayer()
   _voicePendingPrompt.value=null
   if(voicePrompts.startRecording(prompt)){
    _voiceRecordingPrompt.value=prompt
    _message.value="Aufnahme läuft. Tippe auf „Aufnahme stoppen“, wenn du fertig bist."
   }else{
    _message.value="Aufnahme konnte nicht gestartet werden."
   }
  }
 }

 fun stopVoiceRecording(){
  if(!voicePrompts.isRecording())return
  val prompt=voicePrompts.activePrompt()
  val ok=voicePrompts.stopRecording()
  _voiceRecordingPrompt.value=null
  if(prompt!=null&&ok){
   _voicePendingPrompt.value=prompt
   _message.value="Aufnahme beendet. Du kannst sie anhören und speichern."
  }else{
   _message.value="Aufnahme konnte nicht beendet werden."
  }
 }

 fun discardVoiceRecording(prompt:CustomVoicePrompt){
  if(voicePrompts.activePrompt()==prompt||_voicePendingPrompt.value==prompt){
   voicePrompts.discardRecording(prompt)
   _voiceRecordingPrompt.value=null
   _voicePendingPrompt.value=null
   _message.value="Aufnahme verworfen."
  }
 }

 fun saveVoiceRecording(prompt:CustomVoicePrompt){
  if(voicePrompts.activePrompt()!=prompt&&_voicePendingPrompt.value!=prompt)return
  if(voicePrompts.commitRecording(prompt)){
   _voicePendingPrompt.value=null
   refreshVoicePrompts()
   _message.value="Sprachansage gespeichert."
  }else{
   _message.value="Die Aufnahme ist leer oder konnte nicht gespeichert werden."
  }
 }

 fun resetVoicePrompt(prompt:CustomVoicePrompt){
  if(voicePrompts.activePrompt()==prompt){
   voicePrompts.discardRecording(prompt)
   _voiceRecordingPrompt.value=null
  }
  if(_voicePendingPrompt.value==prompt){
   _voicePendingPrompt.value=null
  }
  releaseVoicePlayer()
  voicePrompts.reset(prompt)
  refreshVoicePrompts()
  _message.value="Standardansage wiederhergestellt."
 }

 fun playVoicePrompt(prompt:CustomVoicePrompt){
  releaseVoicePlayer()
  when(val source=voicePrompts.source(prompt)){
   is VoicePromptSource.Saved -> {
    val player=runCatching{MediaPlayer.create(app,Uri.fromFile(source.file))}.getOrNull()
    if(player!=null){
     startVoicePlayer(player)
    }else{
     fallbackToBundledVoicePrompt(prompt)
    }
   }
   is VoicePromptSource.Bundled -> {
    val player=runCatching{MediaPlayer.create(app,source.resourceId)}.getOrNull()
    if(player!=null){
     startVoicePlayer(player)
    }else{
     _message.value="Standardansage nicht verfügbar."
    }
   }
   VoicePromptSource.Unavailable -> {
    _message.value="Keine Ansage verfügbar. Nehme im Elternbereich eine eigene Ansage auf."
   }
  }
 }

 fun playVoicePreview(prompt:CustomVoicePrompt){
  releaseVoicePlayer()
  if(voicePrompts.activePrompt()==prompt||_voicePendingPrompt.value==prompt){
   val temporary=voicePrompts.tempFile(prompt)
   if(temporary.isFile&&temporary.length()>0L){
    val player=runCatching{MediaPlayer.create(app,Uri.fromFile(temporary))}.getOrNull()
    if(player!=null){
     startVoicePlayer(player)
    }else{
     _message.value="Die Aufnahme kann nicht abgespielt werden."
    }
   }else{
    _message.value="Noch keine Aufnahme vorhanden."
   }
  }else{
   playVoicePrompt(prompt)
  }
 }

 fun playErrorNotice(){
  releaseVoicePlayer()
  when(val source=voicePrompts.source(CustomVoicePrompt.ERROR)){
   is VoicePromptSource.Saved -> {
    val player=runCatching{MediaPlayer.create(app,Uri.fromFile(source.file))}.getOrNull()
    if(player!=null){
     startVoicePlayer(player)
    }else{
     speakErrorFallback()
    }
   }
   is VoicePromptSource.Bundled -> {
    val player=runCatching{MediaPlayer.create(app,source.resourceId)}.getOrNull()
    if(player!=null){
     startVoicePlayer(player)
    }else{
     speakErrorFallback()
    }
   }
   VoicePromptSource.Unavailable -> speakErrorFallback()
  }
 }

 private fun speakErrorFallback(){
  if(_ttsAvailable.value){
   tts?.speak(CustomVoicePrompt.ERROR.defaultText,TextToSpeech.QUEUE_FLUSH,null,"klangkiste-error")
  }else{
   _message.value=CustomVoicePrompt.ERROR.defaultText
  }
 }

 private fun fallbackToBundledVoicePrompt(prompt:CustomVoicePrompt){
  if(prompt!=CustomVoicePrompt.GOODNIGHT){
   _message.value="Keine Ansage verfügbar."
   return
  }
  val player=runCatching{MediaPlayer.create(app,R.raw.gutenacht)}.getOrNull()
  if(player!=null){
   startVoicePlayer(player)
  }else{
   _message.value="Standardansage nicht verfügbar."
  }
 }

 private fun startVoicePlayer(player:MediaPlayer){
  val gain=playbackGain()
  player.setVolume(gain,gain)
  player.setOnCompletionListener{if(voicePlayer===it)releaseVoicePlayer()}
  player.setOnErrorListener{current,_,_->if(voicePlayer===current)releaseVoicePlayer();true}
  voicePlayer=player
  player.start()
 }

 private fun releaseVoicePlayer(){
  val player=voicePlayer
  voicePlayer=null
  player?.release()
 }

 fun refreshStorageOverview(){viewModelScope.launch(Dispatchers.IO){
  val items=tracks.value
  var managedBytes=0L
  var internalAudioBytes=0L
  var sdAudioBytes=0L
  var linkedInternalCount=0
  var linkedInternalBytes=0L
  var linkedSdCount=0
  var linkedSdBytes=0L
  var audioParts=0
  var linkedParts=0
  items.forEach{item->item.audioParts.forEach{part->
   audioParts++
   val bytes=fileSize(part.uriString)
   if(part.managedCopy){
    managedBytes+=bytes
    internalAudioBytes+=bytes
   } else {
    linkedParts++
    if(isSdUri(part.uriString)){
     sdAudioBytes+=bytes
     linkedSdCount++
     linkedSdBytes+=bytes
    } else {
     internalAudioBytes+=bytes
     linkedInternalCount++
     linkedInternalBytes+=bytes
    }
   }
  }}
  val appFree=usableSpace(app.filesDir.absolutePath)
  val internalFree=usableSpace(Environment.getDataDirectory().absolutePath)
  val internalTotal=totalSpace(Environment.getDataDirectory().absolutePath)
  val sdCard=app.getExternalFilesDirs(null).firstOrNull{it!=null&&Environment.isExternalStorageRemovable(it)}
  val sdFree=sdCard?.let{usableSpace(it.absolutePath)}
  val sdTotal=sdCard?.let{totalSpace(it.absolutePath)}
  _storageOverview.value=StorageOverview(appFree,internalFree,sdFree,managedBytes,items.size,audioParts,linkedParts,internalTotal,sdTotal,internalAudioBytes,sdAudioBytes,linkedInternalCount,linkedInternalBytes,linkedSdCount,linkedSdBytes)
 }}
 private fun usableSpace(path:String):Long=runCatching{StatFs(path).availableBytes}.getOrDefault(0L)
 private fun totalSpace(path:String):Long=runCatching{StatFs(path).totalBytes}.getOrDefault(0L)
 private fun fileSize(raw:String):Long{
  val uri=Uri.parse(raw)
  return runCatching{
   if(uri.scheme=="file") uri.path?.let{File(it).length()} ?: 0L
   else app.contentResolver.query(uri,arrayOf(OpenableColumns.SIZE),null,null,null)?.use{cursor->
    if(cursor.moveToFirst()) cursor.getLong(0) else 0L
   } ?: 0L
  }.getOrDefault(0L)
 }
 private fun isSdUri(raw:String):Boolean{
  val uri=Uri.parse(raw)
  if(uri.scheme=="file"){
   val sd=app.getExternalFilesDirs(null).firstOrNull{it!=null&&Environment.isExternalStorageRemovable(it)}
   return sd!=null&&uri.path?.startsWith(sd.absolutePath)==true
  }
  if(uri.authority=="com.android.externalstorage.documents"){
   val id=runCatching{DocumentsContract.getDocumentId(uri)}.getOrNull()
   val volume=id?.substringBefore(':') ?: ""
   return volume.isNotBlank() && !volume.equals("primary", true)
  }
  return false
 }

 fun scanFolder(uri:Uri,smart:Boolean){setLastAction("Import-Scan gestartet");importer.scanFolder(uri,smart)}
 fun scanSelectedFiles(uris:List<Uri>){setLastAction("Import-Scan gestartet");importer.scanSelectedFiles(uris)}
 val importCandidates get()=importer.candidates
 fun clearCandidates()=importer.clearCandidates()
 fun toggleCandidate(id:String)=importer.toggleCandidate(id)
 fun importCandidates(items:List<ImportCandidate>,copy:Boolean){setLastAction("Import gestartet");importer.importCandidates(items,copy)}
 fun importBackup(uri:Uri){setLastAction("Backup-Import gestartet");importer.importBackup(uri){settings.value}}
 fun exportBackup(uri:Uri)=importer.exportBackup(uri,tracks.value,events.value,settings.value)
 fun relinkFolder(uri:Uri,copy:Boolean){setLastAction("Dateien verknüpfen gestartet");importer.relinkFolder(uri,copy)}
 fun installOhrkaCatalog()=importer.installOhrkaCatalog()
 fun loadOnlineExamples()=importer.loadOnlineExamples()

 override fun onCleared(){progressJob?.cancel();sleepJob?.cancel();releaseSleepSound();releaseVoicePlayer();voicePrompts.release();controller?.removeListener(listener);controller?.release();tts?.stop();tts?.shutdown();super.onCleared()}
}