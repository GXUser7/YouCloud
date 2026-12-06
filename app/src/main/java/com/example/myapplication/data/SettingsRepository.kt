package com.example.myapplication.data

import android.content.Context
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How the player's glow is made: the picture's light spread out around it, as the Ambilight
 * extension spreads it, in one pass; or steps of larger, softer copies of the picture, each drawn.
 */
enum class GlowStyle { Ambilight, Copies }

/** Preferred service to resolve Spotify tracks from when multiple services are connected. */
enum class SpotifyAudioPriority { YOUTUBE, SOUNDCLOUD }

class SettingsRepository(
    context: Context,
    val defaultClientId: String,
    val defaultOauthToken: String = "",
    val defaultUserId: String = ""
) {
    private val preferences = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    private val _clientId = MutableStateFlow(
        preferences.getString(KEY_CLIENT_ID, null)?.takeIf { it.isNotBlank() } ?: defaultClientId
    )
    val clientId = _clientId.asStateFlow()

    private val _oauthToken = MutableStateFlow(readOauthToken())
    val oauthToken = _oauthToken.asStateFlow()

    private val _userId = MutableStateFlow(readUserId())
    val userId = _userId.asStateFlow()

    // The playback service renews an expired SoundCloud session on its own, writing straight to
    // these preferences. Mirror such writes, or the screen would keep using the dead token until
    // the next launch. Held in a field: preferences keep only a weak reference to listeners.
    private val credentialsListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                KEY_CLIENT_ID -> preferences.getString(KEY_CLIENT_ID, null)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { _clientId.value = it }
                KEY_OAUTH_TOKEN -> _oauthToken.value = readOauthToken()
                KEY_USER_ID -> _userId.value = readUserId()
                KEY_YANDEX_TOKEN -> _yandexToken.value = preferences.getString(KEY_YANDEX_TOKEN, "") ?: ""
                KEY_YANDEX_UID -> _yandexUid.value = preferences.getLong(KEY_YANDEX_UID, 0L)
                KEY_YTM_ACCOUNT, KEY_YTM_COOKIE -> _ytMusicAccount.value = readYtMusicAccount()
            }
        }

    init {
        preferences.registerOnSharedPreferenceChangeListener(credentialsListener)
    }

    private val _yandexToken = MutableStateFlow(preferences.getString(KEY_YANDEX_TOKEN, "") ?: "")
    val yandexToken = _yandexToken.asStateFlow()

    private val _yandexUid = MutableStateFlow(preferences.getLong(KEY_YANDEX_UID, 0L))
    val yandexUid = _yandexUid.asStateFlow()

    // YouTube Music: the site's session after signing in through the login page.
    private val _ytMusicAccount = MutableStateFlow(readYtMusicAccount())
    /** The signed-in account's name, or null when YouTube Music isn't connected. */
    val ytMusicAccount = _ytMusicAccount.asStateFlow()

    private fun readYtMusicAccount(): String? =
        preferences.getString(KEY_YTM_ACCOUNT, null)?.takeIf { preferences.contains(KEY_YTM_COOKIE) }

    fun ytMusicAuth(): YtAuth? {
        val cookie = preferences.getString(KEY_YTM_COOKIE, null)?.takeIf { it.isNotBlank() } ?: return null
        return YtAuth(
            cookie = cookie,
            visitorData = preferences.getString(KEY_YTM_VISITOR, null),
            authUser = preferences.getString(KEY_YTM_AUTH_USER, null) ?: "0"
        )
    }

    fun saveYtMusicAuth(auth: YtAuth, accountName: String?) {
        preferences.edit()
            .putString(KEY_YTM_COOKIE, auth.cookie)
            .putString(KEY_YTM_VISITOR, auth.visitorData)
            .putString(KEY_YTM_AUTH_USER, auth.authUser)
            .putString(KEY_YTM_ACCOUNT, accountName ?: "YouTube Music")
            .apply()
        _ytMusicAccount.value = accountName ?: "YouTube Music"
    }

    fun resetYtMusicAuth() {
        preferences.edit()
            .remove(KEY_YTM_COOKIE)
            .remove(KEY_YTM_VISITOR)
            .remove(KEY_YTM_AUTH_USER)
            .remove(KEY_YTM_ACCOUNT)
            .apply()
        _ytMusicAccount.value = null
    }

    // SoundCloud likes that didn't go through — typically refused by its bot protection while
    // the phone is on a VPN. The track is downloaded regardless; the like is sent again later.
    fun pendingSoundCloudLikes(): Set<Long> =
        preferences.getStringSet(KEY_PENDING_SOUNDCLOUD_LIKES, emptySet()).orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

    fun setSoundCloudLikePending(trackId: Long, pending: Boolean) {
        val current = preferences.getStringSet(KEY_PENDING_SOUNDCLOUD_LIKES, emptySet()).orEmpty()
        val updated = if (pending) current + trackId.toString() else current - trackId.toString()
        if (updated != current) {
            preferences.edit().putStringSet(KEY_PENDING_SOUNDCLOUD_LIKES, updated).apply()
        }
    }

    val showDebugPercentage = MutableStateFlow(preferences.getBoolean(KEY_SHOW_DEBUG_PERCENTAGE, false))

    fun setShowDebugPercentage(enabled: Boolean) {
        showDebugPercentage.value = enabled
        preferences.edit().putBoolean(KEY_SHOW_DEBUG_PERCENTAGE, enabled).apply()
    }

    // The backdrop's shapes lean and wobble with the phone. Off unregisters the accelerometer
    // altogether rather than ignoring it, so a disabled effect costs nothing.
    val backgroundMotion = MutableStateFlow(preferences.getBoolean(KEY_BACKGROUND_MOTION, true))

    fun setBackgroundMotion(enabled: Boolean) {
        backgroundMotion.value = enabled
        preferences.edit().putBoolean(KEY_BACKGROUND_MOTION, enabled).apply()
    }

    // The full-screen player takes its palette from the cover instead of the wallpaper. Only the
    // player: the rest of the app keeps the system colours either way.
    val playerCoverColors = MutableStateFlow(preferences.getBoolean(KEY_PLAYER_COVER_COLORS, true))

    fun setPlayerCoverColors(enabled: Boolean) {
        playerCoverColors.value = enabled
        preferences.edit().putBoolean(KEY_PLAYER_COVER_COLORS, enabled).apply()
    }

    val spotifyAudioPriority = MutableStateFlow(readSpotifyAudioPriority())

    fun setSpotifyAudioPriority(priority: SpotifyAudioPriority) {
        if (spotifyAudioPriority.value == priority) return
        spotifyAudioPriority.value = priority
        preferences.edit().putString(KEY_SPOTIFY_AUDIO_PRIORITY, priority.name).apply()
        SpotifyAudio.clearCache()
    }

    private fun readSpotifyAudioPriority(): SpotifyAudioPriority =
        SpotifyAudioPriority.entries.firstOrNull { it.name == preferences.getString(KEY_SPOTIFY_AUDIO_PRIORITY, null) }
            ?: SpotifyAudioPriority.YOUTUBE

    fun isSoundCloudConnected(): Boolean =
        _clientId.value.isNotBlank() && _oauthToken.value.isNotBlank() && _userId.value.isNotBlank()

    fun isYouTubeConnected(): Boolean = ytMusicAuth() != null

    fun isYandexConnected(): Boolean = yandexTokenValue().isNotBlank()

    // Music videos in the cover's place, and Yandex's looping videoshots behind the player.
    val playerVideos = MutableStateFlow(preferences.getBoolean(KEY_PLAYER_VIDEOS, true))

    fun setPlayerVideos(enabled: Boolean) {
        playerVideos.value = enabled
        preferences.edit().putBoolean(KEY_PLAYER_VIDEOS, enabled).apply()
    }

    // Which videos, when [playerVideos] is on: YouTube's music videos (a YouTube Music song's own,
    // or one found for a Yandex track), and Yandex's videoshots and clip loops.
    val videoYouTube = MutableStateFlow(preferences.getBoolean(KEY_VIDEO_YOUTUBE, true))

    fun setVideoYouTube(enabled: Boolean) {
        videoYouTube.value = enabled
        preferences.edit().putBoolean(KEY_VIDEO_YOUTUBE, enabled).apply()
    }

    val videoYandex = MutableStateFlow(preferences.getBoolean(KEY_VIDEO_YANDEX, true))

    fun setVideoYandex(enabled: Boolean) {
        videoYandex.value = enabled
        preferences.edit().putBoolean(KEY_VIDEO_YANDEX, enabled).apply()
    }

    // How the glow around a video or the cover in the player is made, filling its background
    // behind the panel, for a video and for the cover each. The glow itself is always there: the
    // player without it, the cover from edge to edge, is gone.
    val videoGlowStyle = MutableStateFlow(glowStyle(KEY_VIDEO_GLOW_STYLE))
    val coverGlowStyle = MutableStateFlow(glowStyle(KEY_COVER_GLOW_STYLE))

    fun setVideoGlowStyle(style: GlowStyle) {
        videoGlowStyle.value = style
        preferences.edit().putString(KEY_VIDEO_GLOW_STYLE, style.name).apply()
    }

    /**
     * The tracks Yandex's wave has given, oldest first ("id" or "id:albumId"), and its last session:
     * started afresh each time with nothing to go on, the wave opened on the same tracks every time.
     */
    fun yandexWaveHeard(): List<String> =
        preferences.getString(KEY_YANDEX_WAVE_HEARD, null)?.split(',')?.filter { it.isNotBlank() }.orEmpty()

    fun setYandexWaveHeard(ids: List<String>) {
        preferences.edit().putString(KEY_YANDEX_WAVE_HEARD, ids.joinToString(",")).apply()
    }

    /** Persistent memory for Multi-Service Wave so tracks don't repeat across wave starts or app restarts. */
    fun multiWaveHeardIds(): List<Long> =
        preferences.getString(KEY_MULTI_WAVE_HEARD_IDS, null)?.split(',')?.mapNotNull { it.toLongOrNull() }.orEmpty()

    fun setMultiWaveHeardIds(ids: List<Long>) {
        preferences.edit().putString(KEY_MULTI_WAVE_HEARD_IDS, ids.takeLast(600).joinToString(",")).apply()
    }

    fun multiWaveHeardFingerprints(): List<String> =
        preferences.getString(KEY_MULTI_WAVE_HEARD_FPS, null)?.split('\n')?.filter { it.isNotBlank() }.orEmpty()

    fun setMultiWaveHeardFingerprints(fps: List<String>) {
        preferences.edit().putString(KEY_MULTI_WAVE_HEARD_FPS, fps.takeLast(800).joinToString("\n")).apply()
    }

    // A YouTube artist's page whole (every row: videos, singles, similar artists…); off, their
    // tracks and albums as before, and their broadcasts.
    val ytArtistShowAll = MutableStateFlow(preferences.getBoolean(KEY_YT_ARTIST_SHOW_ALL, false))

    fun setYtArtistShowAll(enabled: Boolean) {
        ytArtistShowAll.value = enabled
        preferences.edit().putBoolean(KEY_YT_ARTIST_SHOW_ALL, enabled).apply()
    }

    // Whether the setup after signing in has been through — the other services to connect, and
    // what each service's home opens on: once, before the gestures.
    val homeSetupDone = MutableStateFlow(preferences.getBoolean(KEY_HOME_SETUP_DONE, false))

    fun setHomeSetupDone(done: Boolean) {
        homeSetupDone.value = done
        preferences.edit().putBoolean(KEY_HOME_SETUP_DONE, done).apply()
    }

    // The choice of what home opens on, asked for again from the settings: that step alone. Not
    // kept: a restart closes it.
    val homeChoicesOpen = MutableStateFlow(false)

    // What each service's home has in its big carousel, by service: a shelf's key, or "row:" and
    // the title of one of the service's own rows. A service missing, what it puts first itself.
    val homeHeroes = MutableStateFlow(
        HOME_HERO_SERVICES.mapNotNull { service ->
            preferences.getString(KEY_HOME_HERO_PREFIX + service, null)?.let { service to it }
        }.toMap()
    )

    fun setHomeHero(service: String, choice: String) {
        homeHeroes.value = homeHeroes.value + (service to choice)
        preferences.edit().putString(KEY_HOME_HERO_PREFIX + service, choice).apply()
    }

    // Whether the gestures have been shown: the first time the app opens they are, once.
    val onboardingDone = MutableStateFlow(preferences.getBoolean(KEY_ONBOARDING_DONE, false))

    fun setOnboardingDone(done: Boolean) {
        onboardingDone.value = done
        preferences.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()
    }

    // Whether home's contents, held for a slider, have been shown: to who went through the gestures
    // before they came, on their own, once.
    val contentsTaught = MutableStateFlow(preferences.getBoolean(KEY_CONTENTS_TAUGHT, false))

    fun setContentsTaught(done: Boolean) {
        contentsTaught.value = done
        preferences.edit().putBoolean(KEY_CONTENTS_TAUGHT, done).apply()
    }

    // The app's theme, over the phone's: "system", "light" or "dark" (see ui.Appearance, which
    // has Android apply it). Kept here too, as Android doesn't say which an app has.
    val themeMode = MutableStateFlow(preferences.getString(KEY_THEME_MODE, null) ?: "system")

    fun setThemeMode(mode: String) {
        themeMode.value = mode
        preferences.edit().putString(KEY_THEME_MODE, mode).apply()
    }

    // Search YouTube's tab through youtube.com itself instead of YouTube Music, to try it.
    val ytWebSearch = MutableStateFlow(preferences.getBoolean(KEY_YT_WEB_SEARCH, false))

    fun setYtWebSearch(enabled: Boolean) {
        ytWebSearch.value = enabled
        preferences.edit().putBoolean(KEY_YT_WEB_SEARCH, enabled).apply()
    }

    // Shelves and carousels flung freely: a hard swipe goes on past several pages. Off, one page a
    // swipe however hard (see DeliberateFling).
    val freeShelfSwipe = MutableStateFlow(preferences.getBoolean(KEY_FREE_SHELF_SWIPE, false))

    fun setFreeShelfSwipe(enabled: Boolean) {
        freeShelfSwipe.value = enabled
        preferences.edit().putBoolean(KEY_FREE_SHELF_SWIPE, enabled).apply()
    }

    // What moves by itself drawn on every frame of a 120 Hz screen while it moves; off, sixty a
    // second (and thirty while only drifting), lighter on a weak phone. See MotionPace.
    val smoothMotion = MutableStateFlow(preferences.getBoolean(KEY_SMOOTH_MOTION, true))

    fun setSmoothMotion(enabled: Boolean) {
        smoothMotion.value = enabled
        preferences.edit().putBoolean(KEY_SMOOTH_MOTION, enabled).apply()
    }

    // A track tapped in a list opens the player over it; off, it only starts, in the mini player,
    // and the player opens from that.
    val openPlayerOnTap = MutableStateFlow(preferences.getBoolean(KEY_OPEN_PLAYER_ON_TAP, true))

    fun setOpenPlayerOnTap(enabled: Boolean) {
        openPlayerOnTap.value = enabled
        preferences.edit().putBoolean(KEY_OPEN_PLAYER_ON_TAP, enabled).apply()
    }

    // The player's button for a track's effects (reverb, speed), off unless asked for.
    // When the queue runs out, the music goes on with radio from its last track.
    val autoContinue = MutableStateFlow(preferences.getBoolean(KEY_AUTO_CONTINUE, true))

    fun setAutoContinue(enabled: Boolean) {
        autoContinue.value = enabled
        preferences.edit().putBoolean(KEY_AUTO_CONTINUE, enabled).apply()
    }

    // Turns "Моя форма" into a cross-service wave blending recommendations from the selected
    // connected services (Yandex, SoundCloud, YouTube Music, Spotify) into a single endless stream.
    // Independent from [waveSources]: turning Multi-Wave off returns "Моя форма" to pure Yandex Wave
    // with mood & familiarity tuning, while remembering which services were checked for Multi-Wave.
    val multiServiceWave = MutableStateFlow(preferences.getBoolean(KEY_MULTI_SERVICE_WAVE, false))
    val waveSources = MutableStateFlow(readWaveSources())

    private fun readWaveSources(): Set<WaveSource> {
        val raw = preferences.getString(KEY_WAVE_SOURCES, null)
        if (raw != null) {
            val parsed = raw.split(',')
                .mapNotNull { name -> WaveSource.entries.firstOrNull { it.name == name.trim() } }
                .toCollection(LinkedHashSet())
            if (parsed.isNotEmpty()) return parsed
        }
        return WaveSource.entries.toSet()
    }

    fun setWaveSources(sources: Set<WaveSource>) {
        if (sources.isEmpty()) return
        val normalized = WaveSource.entries.filterTo(LinkedHashSet()) { it in sources }
        waveSources.value = normalized
        preferences.edit()
            .putString(KEY_WAVE_SOURCES, normalized.joinToString(",") { it.name })
            .apply()
    }

    fun setMultiServiceWave(enabled: Boolean) {
        multiServiceWave.value = enabled
        preferences.edit()
            .putBoolean(KEY_MULTI_SERVICE_WAVE, enabled)
            .apply()
    }

    /**
     * Restoring lossy tracks (MP3 and AAC cut off under 18 kHz) with a model, in the player itself.
     * The playback service reads these preferences as they change.
     */
    val restoreEnabled = MutableStateFlow(preferences.getBoolean(KEY_RESTORE_ENABLED, true))

    fun setRestoreEnabled(enabled: Boolean) {
        restoreEnabled.value = enabled
        preferences.edit().putBoolean(KEY_RESTORE_ENABLED, enabled).apply()
    }

    /** Which model restores: the light one in the app, or the strong one, once downloaded. */
    val restoreStrong = MutableStateFlow(preferences.getBoolean(KEY_RESTORE_STRONG, false))

    fun setRestoreStrong(strong: Boolean) {
        restoreStrong.value = strong
        preferences.edit().putBoolean(KEY_RESTORE_STRONG, strong).apply()
    }

    val playerFxButton = MutableStateFlow(preferences.getBoolean(KEY_PLAYER_FX_BUTTON, false))

    fun setPlayerFxButton(enabled: Boolean) {
        playerFxButton.value = enabled
        preferences.edit().putBoolean(KEY_PLAYER_FX_BUTTON, enabled).apply()
    }

    /** [trackId]'s own effects; the playback service applies them as it reaches the track. */
    fun trackFx(trackId: Long): TrackFx = TrackFx.decode(preferences.getString(TrackFx.KEY_PREFIX + trackId, null))

    fun setTrackFx(trackId: Long, fx: TrackFx) {
        val editor = preferences.edit()
        if (fx.isDefault) editor.remove(TrackFx.KEY_PREFIX + trackId) else editor.putString(TrackFx.KEY_PREFIX + trackId, fx.encode())
        editor.apply()
    }

    /** What the wave is tuned to: a seed per setting ("mood", "mode"). */
    fun yandexWavePicks(): Map<String, String> =
        preferences.getString(KEY_YANDEX_WAVE_PICKS, null).orEmpty()
            .split(';')
            .mapNotNull { entry -> entry.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }
            .toMap()

    fun setYandexWavePicks(picks: Map<String, String>) {
        preferences.edit()
            .putString(KEY_YANDEX_WAVE_PICKS, picks.entries.joinToString(";") { "${it.key}=${it.value}" })
            .apply()
    }

    fun yandexWaveSession(): String? = preferences.getString(KEY_YANDEX_WAVE_SESSION, null)

    fun setYandexWaveSession(sessionId: String?) {
        preferences.edit().putString(KEY_YANDEX_WAVE_SESSION, sessionId).apply()
    }

    fun setCoverGlowStyle(style: GlowStyle) {
        coverGlowStyle.value = style
        preferences.edit().putString(KEY_COVER_GLOW_STYLE, style.name).apply()
    }

    private fun glowStyle(key: String): GlowStyle =
        GlowStyle.entries.firstOrNull { it.name == preferences.getString(key, null) } ?: GlowStyle.Ambilight

    // Downloaded tracks' videos kept on the phone, to play offline.
    val videoDownload = MutableStateFlow(preferences.getBoolean(KEY_VIDEO_DOWNLOAD, true))

    fun setVideoDownload(enabled: Boolean) {
        videoDownload.value = enabled
        preferences.edit().putBoolean(KEY_VIDEO_DOWNLOAD, enabled).apply()
    }

    // Those videos over any network, mobile data too; off, only over Wi-Fi (an unmetered one).
    val videoDownloadAnyNetwork = MutableStateFlow(preferences.getBoolean(KEY_VIDEO_DOWNLOAD_ANY_NETWORK, false))

    fun setVideoDownloadAnyNetwork(any: Boolean) {
        videoDownloadAnyNetwork.value = any
        preferences.edit().putBoolean(KEY_VIDEO_DOWNLOAD_ANY_NETWORK, any).apply()
    }

    // Asking GitHub for a new version twice a day; see UpdateRepository.
    val updateAutoCheck = MutableStateFlow(preferences.getBoolean(KEY_UPDATE_AUTO_CHECK, true))

    fun setUpdateAutoCheck(enabled: Boolean) {
        updateAutoCheck.value = enabled
        preferences.edit().putBoolean(KEY_UPDATE_AUTO_CHECK, enabled).apply()
    }

    val lastUpdateCheck: Long
        get() = preferences.getLong(KEY_LAST_UPDATE_CHECK, 0L)

    fun markUpdateChecked() {
        preferences.edit().putLong(KEY_LAST_UPDATE_CHECK, System.currentTimeMillis()).apply()
    }

    // Crossfade between tracks, in seconds; 0 for none. Read by the playback service as it changes.
    val crossfadeSeconds = MutableStateFlow(preferences.getInt(com.example.myapplication.player.PlaybackService.KEY_CROSSFADE_SECONDS, 0))

    fun setCrossfadeSeconds(seconds: Int) {
        crossfadeSeconds.value = seconds
        preferences.edit().putInt(com.example.myapplication.player.PlaybackService.KEY_CROSSFADE_SECONDS, seconds).apply()
    }

    val equalizerEnabled = MutableStateFlow(preferences.getBoolean(KEY_EQ_ENABLED, false))
    val equalizerPreset = MutableStateFlow(preferences.getString(KEY_EQ_PRESET, "Flat") ?: "Flat")
    val homeSelectedTab = MutableStateFlow(preferences.getInt(KEY_HOME_SELECTED_TAB, 0))

    fun setHomeSelectedTab(tab: Int) {
        homeSelectedTab.value = tab
        preferences.edit().putInt(KEY_HOME_SELECTED_TAB, tab).apply()
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        equalizerEnabled.value = enabled
        preferences.edit().putBoolean(KEY_EQ_ENABLED, enabled).apply()
    }

    fun setEqualizerPreset(preset: String) {
        equalizerPreset.value = preset
        preferences.edit().putString(KEY_EQ_PRESET, preset).apply()
    }

    fun getBandLevel(band: Int): Int {
        return preferences.getInt("eq_band_$band", 0)
    }

    fun setBandLevel(band: Int, level: Int) {
        preferences.edit().putInt("eq_band_$band", level).apply()
    }

    class EqualizerInfo(
        val numBands: Int,
        val minLevel: Int,
        val maxLevel: Int,
        val frequencies: List<Int>
    )

    fun getEqualizerInfo(): EqualizerInfo {
        return try {
            val eq = Equalizer(0, 0)
            val minLevel = eq.bandLevelRange[0].toInt()
            val maxLevel = eq.bandLevelRange[1].toInt()
            val numBands = eq.numberOfBands.toInt()
            val frequencies = (0 until numBands).map { band ->
                eq.getCenterFreq(band.toShort()) / 1000
            }
            eq.release()
            EqualizerInfo(numBands, minLevel, maxLevel, frequencies)
        } catch (e: Exception) {
            EqualizerInfo(
                numBands = 5,
                minLevel = -1500,
                maxLevel = 1500,
                frequencies = listOf(60, 230, 910, 4000, 14000)
            )
        }
    }

    fun oauthTokenValue(): String = _oauthToken.value
    fun userIdValue(): String = _userId.value
    fun yandexTokenValue(): String = _yandexToken.value.ifBlank { preferences.getString(KEY_YANDEX_TOKEN, "") ?: "" }

    fun saveClientId(value: String) {
        val cleaned = value.trim()
        if (cleaned.isBlank()) return

        _clientId.value = cleaned
        preferences.edit().putString(KEY_CLIENT_ID, cleaned).apply()
    }

    fun resetClientId() {
        _clientId.value = defaultClientId
        preferences.edit().remove(KEY_CLIENT_ID).apply()
    }

    fun saveOauthToken(value: String) {
        val cleaned = normalizeOauthToken(value)
        _oauthToken.value = cleaned
        preferences.edit().putString(KEY_OAUTH_TOKEN, cleaned).apply()
    }

    fun resetOauthToken() {
        _oauthToken.value = defaultOauthToken
        preferences.edit().remove(KEY_OAUTH_TOKEN).apply()
    }

    fun saveUserId(value: String) {
        val cleaned = value.trim()
        _userId.value = cleaned
        preferences.edit().putString(KEY_USER_ID, cleaned).apply()
    }

    fun resetUserId() {
        _userId.value = defaultUserId
        preferences.edit().remove(KEY_USER_ID).apply()
    }

    fun saveYandexToken(value: String) {
        val cleaned = value.trim()
        _yandexToken.value = cleaned
        preferences.edit().putString(KEY_YANDEX_TOKEN, cleaned).apply()
    }

    fun resetYandexToken() {
        _yandexToken.value = ""
        preferences.edit().remove(KEY_YANDEX_TOKEN).apply()
        resetYandexUid()
    }

    fun saveYandexUid(value: Long) {
        _yandexUid.value = value
        preferences.edit().putLong(KEY_YANDEX_UID, value).apply()
    }

    fun resetYandexUid() {
        _yandexUid.value = 0L
        preferences.edit().remove(KEY_YANDEX_UID).apply()
    }

    private fun readOauthToken(): String {
        val stored = preferences.getString(KEY_OAUTH_TOKEN, null)?.takeIf { it.isNotBlank() }
        return stored ?: defaultOauthToken
    }

    private fun readUserId(): String {
        val stored = preferences.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() }
        return stored ?: defaultUserId
    }

    private fun normalizeOauthToken(value: String): String =
        value.trim().removePrefix("OAuth ").trim()

    private companion object {
        const val KEY_CLIENT_ID = "soundcloud_client_id"
        const val KEY_OAUTH_TOKEN = "soundcloud_oauth_token"
        const val KEY_USER_ID = "soundcloud_user_id"
        const val KEY_YANDEX_TOKEN = "yandex_music_token"
        const val KEY_YANDEX_UID = "yandex_music_uid"
        const val KEY_EQ_ENABLED = "equalizer_enabled"
        const val KEY_EQ_PRESET = "equalizer_preset"
        const val KEY_HOME_SELECTED_TAB = "home_selected_tab"
        const val KEY_PENDING_SOUNDCLOUD_LIKES = "pending_soundcloud_likes"
        const val KEY_YTM_COOKIE = "ytmusic_cookie"
        const val KEY_YTM_VISITOR = "ytmusic_visitor_data"
        const val KEY_YTM_AUTH_USER = "ytmusic_auth_user"
        const val KEY_YTM_ACCOUNT = "ytmusic_account"
        const val KEY_SHOW_DEBUG_PERCENTAGE = "show_debug_percentage"
        const val KEY_BACKGROUND_MOTION = "background_motion"
        const val KEY_PLAYER_VIDEOS = "player_videos"
        const val KEY_VIDEO_YOUTUBE = "video_youtube"
        const val KEY_VIDEO_YANDEX = "video_yandex"
        const val KEY_VIDEO_GLOW_STYLE = "video_glow_style"
        const val KEY_YANDEX_WAVE_HEARD = "yandex_wave_heard"
        const val KEY_MULTI_WAVE_HEARD_IDS = "multi_wave_heard_ids"
        const val KEY_MULTI_WAVE_HEARD_FPS = "multi_wave_heard_fps"
        const val KEY_YANDEX_WAVE_SESSION = "yandex_wave_session"
        const val KEY_YANDEX_WAVE_PICKS = "yandex_wave_picks"
        const val KEY_PLAYER_FX_BUTTON = "player_fx_button"
        const val KEY_RESTORE_ENABLED = com.example.myapplication.player.restore.RestoreModels.KEY_ENABLED
        const val KEY_RESTORE_STRONG = com.example.myapplication.player.restore.RestoreModels.KEY_STRONG
        const val KEY_AUTO_CONTINUE = "auto_continue"
        const val KEY_MULTI_SERVICE_WAVE = "multi_service_wave"
        const val KEY_WAVE_SOURCES = "wave_sources"
        const val KEY_OPEN_PLAYER_ON_TAP = "open_player_on_tap"
        const val KEY_SMOOTH_MOTION = "smooth_motion"
        const val KEY_ONBOARDING_DONE = "onboarding_done"
        const val KEY_HOME_SETUP_DONE = "home_setup_done"
        const val KEY_HOME_HERO_PREFIX = "home_hero_"
        // Home's services as the carousels' choices are kept by.
        val HOME_HERO_SERVICES = listOf("SoundCloud", "Yandex", "YouTube", "Spotify", "Downloads")
        const val KEY_CONTENTS_TAUGHT = "contents_taught"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_YT_WEB_SEARCH = "yt_web_search"
        const val KEY_FREE_SHELF_SWIPE = "free_shelf_swipe"
        const val KEY_YT_ARTIST_SHOW_ALL = "yt_artist_show_all"
        const val KEY_COVER_GLOW_STYLE = "cover_glow_style"
        const val KEY_VIDEO_DOWNLOAD = "video_download"
        const val KEY_VIDEO_DOWNLOAD_ANY_NETWORK = "video_download_any_network"
        const val KEY_PLAYER_COVER_COLORS = "player_cover_colors"
        const val KEY_SPOTIFY_AUDIO_PRIORITY = "spotify_audio_priority"
        const val KEY_UPDATE_AUTO_CHECK = "update_auto_check"
        const val KEY_LAST_UPDATE_CHECK = "last_update_check"
    }
}
