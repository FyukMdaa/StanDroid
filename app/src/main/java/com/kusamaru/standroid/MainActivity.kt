package com.kusamaru.standroid

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.kusamaru.standroid.bottomfragment.NicoHistoryBottomFragment
import com.kusamaru.standroid.databinding.ActivityMainBinding
import com.kusamaru.standroid.fragment.LoginFragment
import com.kusamaru.standroid.nicoapi.nicolive.NicoLiveHTML
import com.kusamaru.standroid.nicoapi.nicovideo.dataclass.NicoVideoData
import com.kusamaru.standroid.nicolive.CommentFragment
import com.kusamaru.standroid.nicolive.ProgramListFragment
import com.kusamaru.standroid.nicolive.compose.JCNicoLiveCommentOnlyFragment
import com.kusamaru.standroid.nicolive.compose.JCNicoLiveFragment
import com.kusamaru.standroid.nicovideo.NicoVideoFragment
import com.kusamaru.standroid.nicovideo.NicoVideoSelectFragment
import com.kusamaru.standroid.nicovideo.compose.JCNicoVideoCommentOnlyFragment
import com.kusamaru.standroid.nicovideo.compose.JCNicoVideoFragment
import com.kusamaru.standroid.nicovideo.fragment.NicoVideoCacheFragment
import com.kusamaru.standroid.service.NicoVideoPlayService
import com.kusamaru.standroid.service.NicoVideoPlayServiceHandoff
import com.kusamaru.standroid.service.startLivePlayService
import com.kusamaru.standroid.service.startVideoPlayService
import com.kusamaru.standroid.setting.SettingsFragment
import com.kusamaru.standroid.tool.*
import kotlinx.coroutines.*
import java.util.*


/**
 * アプリ起動時に一番最初に起動するActivity。
 * putExtra()で起動画面（Fragment）を直接指定できます。
 * - app_shortcut / String
 *     - nicolive
 *         - ニコ生
 *     - nicovideo
 *         - ニコ動
 *     - cache
 *         - キャッシュ一覧
 *     - jk
 *         - ニコニコ実況
 *
 * ```kotlin
 * // キャッシュ一覧を直接開く例
 * val intent = Intent(context, MainActivity::class.java)
 * intent.putExtra("app_shortcut", "cache")
 * startActivity(intent)
 * ```
 *
 * ■ 生放送、動画再生画面を起動する方法
 *
 * putExtra()の第一引数に「liveId」か「videoId」をつけ、第二引数には各IDをセットすることで起動できます。
 *
 * その他の値もIntentに入れてくれれば、Fragmentに詰めて設置します。
 *
 * 他アプリから たちみどろいど で きしめん を再生する例
 *
 * ```kotlin
 * val intent = Intent()
 * intent.setClassName("com.kusamaru.standroid", "com.kusamaru.standroid.MainActivity")
 * intent.putExtra("videoId", "sm157")
 * startActivity(intent)
 * ```
 *
 * */
class MainActivity : AppCompatActivity() {

    private lateinit var prefSetting: SharedPreferences

    /** findViewById駆逐 */
    val viewBinding by lazy { ActivityMainBinding.inflate(layoutInflater) }

    /**
     * 言語変更機能をつける
     * 端末の設定で日本語でもこのアプリだけ英語で使うみたいな使い方ができます。
     * */
    override fun attachBaseContext(newBase: Context?) {
        super.attachBaseContext(LanguageTool.setLanguageContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefSetting = PreferenceManager.getDefaultSharedPreferences(this)

        val darkModeSupport = DarkModeSupport(this)
        darkModeSupport.setMainActivityTheme(this)

        setContentView(viewBinding.root)
        setSupportActionBar(viewBinding.activityMainToolBar)

        //ダークモード対応
        if (isDarkMode(this)) {
            viewBinding.mainActivityBottomNavigationView.backgroundTintList = ColorStateList.valueOf(getThemeColor(darkModeSupport.context))
            supportActionBar?.setBackgroundDrawable(ColorDrawable(getThemeColor(darkModeSupport.context)))
        }

        /**
         * 共有から起動した
         *
         * ただし、画面回転した場合は動かさない
         * */
        if (savedInstanceState == null) {
            // 共有から起動
            lunchShareIntent()
            // ブラウザから起動
            launchBrowser()
            // ホーム画面に追加から起動した際
            launchPlayer()
        }


        // 新しいUIの説明表示
        initNewUIDescription()

        // 生放送・動画ID初期化
        initIDInput()

        // 履歴ボタン・接続ボタン等初期化
        initButton()

        // クラッシュレポート保存など
        initCrashReportGenerator()

        registerScreenLockReceiver()

        // 画面切り替え
        viewBinding.mainActivityBottomNavigationView.setOnNavigationItemSelectedListener { item ->
            when (item.itemId) {
                R.id.menu_login -> {
                    if (isConnectionInternet(this)) {
                        setFragment(LoginFragment())
                    }
                }
                R.id.menu_community -> {
                    if (isConnectionInternet(this)) {
                        showProgramListFragment()
                    }
                }
                R.id.menu_setting -> {
                    // 自作ライブラリ https://github.com/takusan23/SearchPreferenceFragment
                    val searchSettingsFragment = SettingsFragment()
                    setFragment(searchSettingsFragment)
                }
                R.id.menu_nicovideo -> {
                    if (isConnectionInternet(this)) {
                        showVideoListFragment()
                    }
                }
                R.id.menu_cache -> {
                    setFragment(NicoVideoCacheFragment())
                }
            }
            true
        }

        // 画面回転時・・・はsavedInstanceStateがnull以外になる。これないと画面回転時にFragmentを再生成（2個目作成）するはめになりますよ！
        if (savedInstanceState == null) {
            // モバイルデータ接続のときは常にキャッシュ一覧を開くの設定が有効かどうか
            val isMobileDataShowCacheList = prefSetting.getBoolean("setting_mobile_data_show_cache", false)
            if (isMobileDataShowCacheList && isConnectionMobileDataInternet(this)) {
                // キャッシュ表示
                viewBinding.mainActivityBottomNavigationView.selectedItemId = R.id.menu_cache
            } else {
                // 起動時の画面
                val launchFragmentName = prefSetting.getString("setting_launch_fragment", "live") ?: "live"
                // selectedItemIdでsetOnNavigationItemSelectedListener{}呼ばれるって。はよいえ
                when (launchFragmentName) {
                    "live" -> viewBinding.mainActivityBottomNavigationView.selectedItemId = R.id.menu_community
                    "video" -> viewBinding.mainActivityBottomNavigationView.selectedItemId = R.id.menu_nicovideo
                    "cache" -> viewBinding.mainActivityBottomNavigationView.selectedItemId = R.id.menu_cache
                    "jk" -> setFragment(ProgramListFragment().apply { arguments = Bundle().apply { putInt("fragment", R.id.nicolive_program_list_menu_nicolive_jk) } })
                }
            }
            // App Shortcutから起動
            when (intent?.getStringExtra("app_shortcut")) {
                "nicolive" -> viewBinding.mainActivityBottomNavigationView.selectedItemId = R.id.menu_community
                "nicovideo" -> viewBinding.mainActivityBottomNavigationView.selectedItemId = R.id.menu_nicovideo
                "cache" -> viewBinding.mainActivityBottomNavigationView.selectedItemId = R.id.menu_cache
                "jk" -> setFragment(ProgramListFragment().apply { arguments = Bundle().apply { putInt("fragment", R.id.nicolive_program_list_menu_nicolive_jk) } })
            }
        }

    }

    override fun onResume() {
        super.onResume()
        pipTransitionPending = false
        if (screenLockHandoff != null) restoreAfterUnlock() else restoreBackgroundVideoPlayback()
    }

    private var screenLockHandoff: com.kusamaru.standroid.service.NicoVideoPlayServiceHandoffState? = null
    private var unlockRestoreJob: Job? = null
    private var lockReceiverRegistered = false
    private val screenLockReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> tryStartScreenLockAudio(screenOffEvent = true)
                Intent.ACTION_USER_PRESENT -> restoreAfterUnlock()
            }
        }
    }

    private fun registerScreenLockReceiver() {
        val filter = android.content.IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenLockReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else registerReceiver(screenLockReceiver, filter)
        lockReceiverRegistered = true
    }

    /** Start a foreground audio service only for a playing video while the screen is locked. */
    fun tryStartScreenLockAudio(screenOffEvent: Boolean = false): Boolean {
        if (!prefSetting.getBoolean("setting_screen_lock_audio", false)) return false
        if (screenLockHandoff != null) return true
        val power = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        if (!screenOffEvent && power.isInteractive && !keyguard.isDeviceLocked) return false
        if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) && !isInPictureInPictureMode) return false
        val fragment = supportFragmentManager.findFragmentById(R.id.main_activity_fragment_layout)
        val vm = when (fragment) {
            is NicoVideoFragment -> fragment.viewModel
            is JCNicoVideoFragment -> fragment.viewModel
            else -> return false
        }
        val data = vm.nicoVideoData.value ?: return false
        if (vm.playerIsPlaying.value != true || vm.isNotPlayVideoMode.value == true) return false
        val handoff = com.kusamaru.standroid.service.NicoVideoPlayServiceHandoffState(
            data.videoId, data.isCache, vm.currentPosition,
            if (vm.isPlayListMode.value == true) vm.playlistLiveData.value?.let { ArrayList(it) } else null
        )
        screenLockHandoff = handoff
        NicoVideoPlayServiceHandoff.userStopped = false
        NicoVideoPlayServiceHandoff.clear()
        try {
            startVideoPlayService(context = this, mode = "background", videoId = data.videoId,
                isCache = data.isCache, seek = handoff.positionMs, videoQuality = vm.currentVideoQuality,
                audioQuality = vm.currentAudioQuality, playlist = handoff.playlist)
            vm.playerIsPlaying.value = false
            return true
        } catch (e: RuntimeException) {
            screenLockHandoff = null
            return false
        }
    }

    private fun restoreAfterUnlock() {
        if (screenLockHandoff == null || unlockRestoreJob?.isActive == true) return
        val power = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        if (!power.isInteractive || keyguard.isDeviceLocked || !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return
        unlockRestoreJob = lifecycleScope.launch {
            for (attempt in 0 until 30) {
                if (NicoVideoPlayServiceHandoff.state != null || NicoVideoPlayServiceHandoff.userStopped) break
                delay(100)
            }
            if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) || !power.isInteractive || keyguard.isDeviceLocked) return@launch
            if (NicoVideoPlayServiceHandoff.userStopped) {
                screenLockHandoff = null
                NicoVideoPlayServiceHandoff.userStopped = false
                return@launch
            }
            val fallback = screenLockHandoff ?: return@launch
            if (NicoVideoPlayServiceHandoff.state == null) NicoVideoPlayServiceHandoff.state = fallback
            screenLockHandoff = null
            restoreBackgroundVideoPlayback()
        }
    }

    override fun onStop() {
        if (pipTransitionPending && !isInPictureInPictureMode) {
            when (val player = supportFragmentManager.findFragmentById(R.id.main_activity_fragment_layout)) {
                is NicoVideoFragment -> player.viewModel.playerIsPlaying.value = false
                is JCNicoVideoFragment -> player.viewModel.playerIsPlaying.value = false
            }
            pipTransitionPending = false
        }
        super.onStop()
    }

    private fun restoreBackgroundVideoPlayback() {
        val handoffState = NicoVideoPlayServiceHandoff.state ?: return
        NicoVideoPlayServiceHandoff.clear()
        stopService(Intent(this, NicoVideoPlayService::class.java))

        val currentFragment = supportFragmentManager.findFragmentById(R.id.main_activity_fragment_layout)
        val restoredToExistingFragment = when (currentFragment) {
            is NicoVideoFragment -> restoreNicoVideoFragmentPlayback(
                currentVideoId = currentFragment.viewModel.playingVideoId.value,
                handoffVideoId = handoffState.videoId,
                positionMs = handoffState.positionMs,
                seek = { currentFragment.viewModel.playerSetSeekMs.value = it },
                play = { currentFragment.viewModel.playerIsPlaying.value = true }
            )
            is JCNicoVideoFragment -> restoreNicoVideoFragmentPlayback(
                currentVideoId = currentFragment.viewModel.playingVideoId.value,
                handoffVideoId = handoffState.videoId,
                positionMs = handoffState.positionMs,
                seek = { currentFragment.viewModel.playerSetSeekMs.value = it },
                play = { currentFragment.viewModel.playerIsPlaying.value = true }
            )
            else -> false
        }

        if (!restoredToExistingFragment) {
            val startPos = (handoffState.positionMs / 1000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            setNicovideoFragment(
                videoId = handoffState.videoId,
                isCache = handoffState.isCache,
                _videoList = handoffState.playlist,
                startPos = startPos
            )
        }
    }

    private fun restoreNicoVideoFragmentPlayback(
        currentVideoId: String?,
        handoffVideoId: String,
        positionMs: Long,
        seek: (Long) -> Unit,
        play: () -> Unit
    ): Boolean {
        if (currentVideoId != handoffVideoId) return false
        seek(positionMs)
        play()
        return true
    }

    /** クラッシュレポートを回収する */
    private fun initCrashReportGenerator() {
        if (CrashReportGenerator.isEnableSaveCrashReport(this)) {
            CrashReportGenerator.initCrashReportGenerator(this)
        }
    }

    /** ブラウザから起動 */
    private fun launchBrowser() {
        val url = intent.data?.toString()
        if (url != null) {
            launchIdRegexPlay(url)
        }
    }

    /**
     * MainActivityのIntentに情報を詰めることにより、[setPlayer]を代わりに設置する関数
     *
     * ただし、画面回転後に呼んではいけない
     * */
    private fun launchPlayer() {
        intent?.apply {
            val liveId = getStringExtra("liveId")
            val videoId = getStringExtra("videoId")
            if (!liveId.isNullOrEmpty()) {
                // 生放送 か 実況
                setNicoliveFragment(liveId)
            }
            if (!videoId.isNullOrEmpty()) {
                // 動画
                val startPos = getIntExtra("start_pos", 0)
                setNicovideoFragment(videoId = videoId, startPos = startPos)
            }
        }
    }

    /**
     * ニコ動の再生Fragmentを置く関数
     *
     * @param videoId 動画ID、sm157とか。きしめええええええええええん
     * @param isCache キャッシュ再生ならtrue
     * @param useInternet キャッシュが有っても強制的にインターネットから取得する場合はtrue
     * @param isEco エコノミーで取得する場合はtrue
     * @param startFullScreen 全画面で再生する場合はtrue
     * @param startPos
     * @param _videoList 連続再生が決定している場合は[NicoVideoData]の配列を入れてください。なおFragment生成後でも連続再生が可能です。
     * */
    fun setNicovideoFragment(videoId: String, isCache: Boolean? = null, isEco: Boolean? = null, useInternet: Boolean? = null, startFullScreen: Boolean? = null, _videoList: ArrayList<NicoVideoData>? = null, startPos: Int? = null) {
        val fragment: Fragment = when {
            prefSetting.getBoolean("setting_nicovideo_comment_only", false) -> JCNicoVideoCommentOnlyFragment()// コメントのみ表示
            prefSetting.getBoolean("setting_nicovideo_use_old_ui", true) -> NicoVideoFragment() // 旧UI。JetpackCompose、 Android 7 以前で表示が乱れる
            else -> JCNicoVideoFragment() // Jetpack Compose 利用版
        }
        fragment.apply {
            arguments = Bundle().apply {
                putString("id", videoId)
                isCache?.let { putBoolean("cache", it) }
                isEco?.let { putBoolean("eco", it) }
                useInternet?.let { putBoolean("internet", it) }
                startFullScreen?.let { putBoolean("fullscreen", it) }
                _videoList?.let { putSerializable("video_list", _videoList) }
                startPos?.let { putInt("start_pos", it) }
            }
        }
        if (fragment is JCNicoVideoCommentOnlyFragment) {
            setFragment(fragment, "comment_list")
        } else {
            setPlayer(fragment, videoId)
        }
    }

    /**
     * ニコ生の再生Fragmentを置く関数。設定を呼んでJetpack Compose版と分岐させます。
     *
     * ちなみに (requireActivity() as? MainActivity)でnull許容な形にしている理由ですが、MainActivity以外で落ちないようにするだけ。多分意味ない！
     *
     * @param liveId 生放送ID
     * @param isOfficial 公式どうか。わかるなら入れてくれ
     * @param isCommentOnly コメント一覧のみを表示するやつ。コメントビューアー的な
     * @param watchMode 視聴モード。以下のどれか。将来的には comment_post だけにしたい。
     * - comment_viewer (コメント投稿無し)
     * - comment_post (デフォルト)
     * - nicocas (コメント投稿にnicocasAPIを利用。てかこれまだ使えるの？)
     * */
    fun setNicoliveFragment(liveId: String, isOfficial: Boolean? = null, isCommentOnly: Boolean = false) {
        val fragment: Fragment = when {
            isCommentOnly -> JCNicoLiveCommentOnlyFragment() // コメントのみ表示
            prefSetting.getBoolean("setting_nicovideo_use_old_ui", true) -> CommentFragment() // 旧UI。JetpackCompose、 Android 7 以前で表示が乱れる
            else -> JCNicoLiveFragment() // Jetpack Compose 利用版
        }
        fragment.apply {
            arguments = Bundle().apply {
                putString("liveId", liveId)
                isOfficial?.let { putBoolean("isOfficial", it) }
            }
        }
        setPlayer(fragment, liveId)
    }

    /**
     * 生放送Fragment[com.kusamaru.standroid.nicolive.CommentFragment]、または動画Fragment[com.kusamaru.standroid.nicovideo.NicoVideoFragment]を置くための関数
     * もしMainActivityがない場合は(Service等)、MainActivityのIntentにデータを詰めて(liveId/id)起動することで開けます。
     * @param fragment 生放送Fragment か 動画Fragment。[MainActivityPlayerFragmentInterface]を実装してほしい
     * @param tag Fragmentを探すときのタグ。いまんところこのタグでFragmentを探してるコードはないはず
     * */
    fun setPlayer(fragment: Fragment, tag: String) {
        // とりまFragment終了させる
        val findFragment = supportFragmentManager.findFragmentById(R.id.main_activity_fragment_layout)
        if (findFragment != null) {
            supportFragmentManager
                .beginTransaction()
                .remove(findFragment)
                .commit()
        }
        supportFragmentManager
            .beginTransaction()
            .replace(R.id.main_activity_fragment_layout, fragment, tag)
            .commit()
    }

    /**
     * Fragmentを置く。戻るキーに対応させる場合は第二引数にnull以外を入れてね
     *
     * @param fragment おくFragment
     * @param backstack null以外を入れるとFragmentを積み上げます（履歴に入れる。戻るキー対応）
     * @param forceAdd 同じFragmentでも強制的に置き換える場合はtrue
     * */
    fun setFragment(fragment: Fragment, backstack: String? = null, forceAdd: Boolean = false) {
        // 同じFragmentの場合はやらない（例：生放送開いてるのにもう一回生放送開いたときは何もしない）
        val currentFragment = supportFragmentManager.findFragmentById(R.id.main_activity_linearlayout)
        if (currentFragment != null && currentFragment.javaClass == fragment.javaClass) {
            if (!forceAdd) {
                // Fragmentはすでに設置済みなので
                return
            }
        }
        // Fragmentセット
        supportFragmentManager.beginTransaction().apply {
            replace(R.id.main_activity_linearlayout, fragment)
            if (backstack != null) {
                addToBackStack(backstack)
            }
            commit()
        }

    }

    /**
     * 現在表示中のFragmentを返す
     * */
    fun currentFragment() = supportFragmentManager.findFragmentById(R.id.main_activity_linearlayout)

    // Android 10からアプリにフォーカスが当たらないとクリップボードの中身が取れなくなったため
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (prefSetting.getBoolean("setting_deprecated_clipbord_get_id", false)) {
            //クリップボードに番組IDが含まれてればテキストボックスに自動で入れる
            if (viewBinding.activityMainContentIdEditText.text.toString().isEmpty()) {
                setClipBoardProgramID()
            }
        }
    }

    // クリップボードの中身取得
    private fun setClipBoardProgramID() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clipdata = clipboard.primaryClip
        if (clipdata?.getItemAt(0)?.text != null) {
            val clipboardText = clipdata.getItemAt(0).text
            val idRegex = IDRegex(clipboardText.toString())
            if (idRegex != null) {
                // IDを入れるEditTextに正規表現の結果を入れる
                viewBinding.activityMainContentIdEditText.setText(idRegex)
            }
        }
    }

    // 新UIの説明出すボタン。「？」ボタン
    private fun initNewUIDescription() {
        viewBinding.mainActivityShowNewUiDescriptionImageView.setOnClickListener {
            viewBinding.activityMainNewUiTextLinearLayout.isVisible = !viewBinding.activityMainNewUiTextLinearLayout.isVisible
        }
    }

    // 番組一覧
    private fun showProgramListFragment() {
        // 保存済みセッションがあるかどうか
        if (hasUserSession(this)) {
            setFragment(ProgramListFragment())
        } else {
            // ログイン画面へ切り替える
            setFragment(LoginFragment())
            Toast.makeText(this, getString(R.string.login_required), Toast.LENGTH_SHORT).show()
        }
    }

    // 動画一覧
    private fun showVideoListFragment() {
        // 保存済みセッションがあるかどうか
        if (hasUserSession(this) || isNotLoginMode(this)) {
            setFragment(NicoVideoSelectFragment())
        } else {
            // ログイン画面へ切り替える
            setFragment(LoginFragment())
            Toast.makeText(this, getString(R.string.login_required), Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 共有から起動した場合
     *
     * ただし、画面回転のときは呼んではいけません。
     * */
    private fun lunchShareIntent() {
        if (Intent.ACTION_SEND == intent.action) {
            val extras = intent.extras
            // URL
            val url = extras?.getCharSequence(Intent.EXTRA_TEXT) ?: ""
            // 正規表現で取り出す
            launchIdRegexPlay(url.toString())
        }
    }

    /**
     * 生放送、番組ID入力画面
     * */
    private fun initIDInput() {
        // Enter押したら再生する
        viewBinding.activityMainContentIdEditText.setOnKeyListener { v, keyCode, event ->
            // 二回呼ばれる対策
            if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_ENTER) {
                launchIdRegexPlay(viewBinding.activityMainContentIdEditText.text.toString())
            }
            false
        }
    }

    // ボタン初期化
    private fun initButton() {
        viewBinding.activityMainNimadoButton.setOnClickListener {
            val intent = Intent(this, NimadoActivity::class.java)
            startActivity(intent)
        }
        viewBinding.activityMainHistoryButton.setOnClickListener {
            // 履歴ボタン
            val nicoHistoryBottomFragment = NicoHistoryBottomFragment()
            nicoHistoryBottomFragment.editText = viewBinding.activityMainContentIdEditText
            nicoHistoryBottomFragment.show(supportFragmentManager, "history")
        }
        viewBinding.activityMainConnectButton.setOnClickListener {
            // 画面切り替え
            launchIdRegexPlay(viewBinding.activityMainContentIdEditText.text.toString())
        }
    }

    /**
     * 正規表現でIDを見つけて再生画面を表示させる。
     * @param text IDが含まれている文字列。
     * */
    private fun launchIdRegexPlay(text: String) {
        // 正規表現
        val nicoIDMatcher = NICOLIVE_ID_REGEX.toPattern().matcher(text)
        val communityIDMatcher = NICOCOMMUNITY_ID_REGEX.toPattern().matcher(text)
        val nicoVideoIdMatcher = NICOVIDEO_ID_REGEX.toPattern().matcher(text)
        when {
            nicoIDMatcher.find() -> {
                // 生放送ID
                val liveId = nicoIDMatcher.group()
                if (hasUserSession(this)) {
                    setNicoliveFragment(liveId)
                }
            }
            communityIDMatcher.find() -> {
                // コミュID
                val communityId = communityIDMatcher.group()
                if (hasUserSession(this)) {
                    // エラー時
                    val errorHandler = CoroutineExceptionHandler { coroutineContext, throwable ->
                        showToast("${getString(R.string.error)}\n${throwable}")
                    }
                    lifecycleScope.launch(errorHandler) {
                        // コミュID->生放送ID
                        val nicoLiveHTML = NicoLiveHTML()
                        val response = nicoLiveHTML.getNicoLiveHTML(communityId, prefSetting.getString("user_session", ""), false)
                        val responseString = withContext(Dispatchers.Default) {
                            response.body?.string()
                        }
                        if (!response.isSuccessful) {
                            // 失敗時
                            showToast("${getString(R.string.error)}\n${response.code}")
                            return@launch
                        }
                        // パース
                        nicoLiveHTML.initNicoLiveData(nicoLiveHTML.nicoLiveHTMLtoJSONObject(responseString))
                        setNicoliveFragment(nicoLiveHTML.liveId)
                    }
                }
            }
            nicoVideoIdMatcher.find() -> {
                // 動画ID
                val videoId = nicoVideoIdMatcher.group()
                // URLから再生時間を出せる場合
                val from = text.toUri().getQueryParameter("from")?.toInt()
                setNicovideoFragment(videoId = videoId, startPos = from)
            }
            else -> {
                Toast.makeText(this, getString(R.string.regix_error), Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * [MainActivity]のBottomNavigationを非表示にする関数
     *
     * 表示するかどうかは、表示中Fragmentの[MainActivityPlayerFragmentInterface.isMiniPlayerMode]の返り値で判断してます。
     * */
    fun setVisibilityBottomNav() {
        val fragment = supportFragmentManager.findFragmentById(R.id.main_activity_fragment_layout)
        viewBinding.mainActivityBottomNavigationView.isVisible = !isInPictureInPictureMode &&
            ((fragment as? MainActivityPlayerFragmentInterface)?.isMiniPlayerMode() ?: true)
    }

    /**
     * BottomNavigationのサイズ変更
     * @param argHeight 高さ。0を入れると戻る
     * */
    fun setBottomNavigationHeight(argHeight: Int) {
        viewBinding.mainActivityBottomNavigationView.updateLayoutParams {
            height = argHeight
        }
    }

    private fun showToast(message: String) {
        runOnUiThread {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    private var pipMediaSession: android.support.v4.media.session.MediaSessionCompat? = null
    var pipTransitionPending = false
        private set
    private var autoPipEnabled = false
    private val pipPlayAction by lazy { "$packageName.PIP_PLAY" }
    private val pipPauseAction by lazy { "$packageName.PIP_PAUSE" }
    private var pipReceiverRegistered = false
    private val pipControlReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                pipPlayAction -> setPipPlaying(true)
                pipPauseAction -> setPipPlaying(false)
            }
        }
    }

    private fun currentVideoPlaying(): Boolean = when (val player = supportFragmentManager.findFragmentById(R.id.main_activity_fragment_layout)) {
        is NicoVideoFragment -> player.viewModel.playerIsPlaying.value == true
        is JCNicoVideoFragment -> player.viewModel.playerIsPlaying.value == true
        else -> false
    }

    private fun pipParams(playing: Boolean): android.app.PictureInPictureParams {
        val title = getString(if (playing) R.string.pip_pause else R.string.play)
        val intent = Intent(if (playing) pipPauseAction else pipPlayAction).setPackage(packageName)
        val pendingIntent = android.app.PendingIntent.getBroadcast(this, if (playing) 1 else 2, intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
        val icon = android.graphics.drawable.Icon.createWithResource(this,
            if (playing) R.drawable.ic_pip_pause else R.drawable.ic_pip_play)
        val action = android.app.RemoteAction(icon, title, title, pendingIntent)
        val builder = android.app.PictureInPictureParams.Builder()
            .setAspectRatio(android.util.Rational(16, 9))
            .setActions(listOf(action))
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoPipEnabled)
        }
        return builder.build()
    }

    private fun setPipPlaying(playing: Boolean) {
        when (val player = supportFragmentManager.findFragmentById(R.id.main_activity_fragment_layout)) {
            is NicoVideoFragment -> player.setPipPlaying(playing)
            is JCNicoVideoFragment -> player.setPipPlaying(playing)
        }
        updatePipPlayback(playing)
    }

    private fun unregisterPipControls() {
        if (pipReceiverRegistered) {
            unregisterReceiver(pipControlReceiver)
            pipReceiverRegistered = false
        }
    }

    /** Configure Android 12 gesture navigation before the user swipes home. */
    fun updateVideoAutoPip(isPlaying: Boolean) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S ||
            !packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        autoPipEnabled = isPlaying && (prefSetting.getBoolean("setting_leave_pip", false) ||
            prefSetting.getBoolean("setting_leave_popup", false)) &&
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)
        setPictureInPictureParams(pipParams(isPlaying))
    }

    private fun updatePipPlayback(playing: Boolean) {
        pipMediaSession?.setPlaybackState(android.support.v4.media.session.PlaybackStateCompat.Builder()
            .setActions(android.support.v4.media.session.PlaybackStateCompat.ACTION_PLAY or android.support.v4.media.session.PlaybackStateCompat.ACTION_PAUSE or android.support.v4.media.session.PlaybackStateCompat.ACTION_PLAY_PAUSE)
            .setState(if (playing) android.support.v4.media.session.PlaybackStateCompat.STATE_PLAYING else android.support.v4.media.session.PlaybackStateCompat.STATE_PAUSED, android.support.v4.media.session.PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1f).build())
        if (isInPictureInPictureMode) setPictureInPictureParams(pipParams(playing))
    }

    private fun startPipMediaSession() {
        pipMediaSession?.release()
        if (!pipReceiverRegistered) {
            val filter = android.content.IntentFilter().apply {
                addAction(pipPlayAction)
                addAction(pipPauseAction)
            }
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                registerReceiver(pipControlReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(pipControlReceiver, filter)
            }
            pipReceiverRegistered = true
        }
        pipMediaSession = android.support.v4.media.session.MediaSessionCompat(this, "StanDroidPiP").apply {
            setCallback(object : android.support.v4.media.session.MediaSessionCompat.Callback() {
                override fun onPlay() = setPipPlaying(true)
                override fun onPause() = setPipPlaying(false)
            })
            isActive = true
        }
        updatePipPlayback(currentVideoPlaying())
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipTransitionPending = false
        when (val player = supportFragmentManager.findFragmentById(R.id.main_activity_fragment_layout)) {
            is NicoVideoFragment -> player.setSystemPipMode(isInPictureInPictureMode)
            is JCNicoVideoFragment -> player.setSystemPipMode(isInPictureInPictureMode)
        }
        viewBinding.activityMainToolBar.isVisible = !isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            viewBinding.mainActivityBottomNavigationView.isVisible = false
            startPipMediaSession()
        } else {
            pipMediaSession?.release()
            pipMediaSession = null
            unregisterPipControls()
            setVisibilityBottomNav()
        }
    }

    override fun onDestroy() {
        pipMediaSession?.release()
        pipMediaSession = null
        unregisterPipControls()
        unlockRestoreJob?.cancel()
        if (lockReceiverRegistered) unregisterReceiver(screenLockReceiver)
        lockReceiverRegistered = false
        super.onDestroy()
    }

    fun enterSystemVideoPip(): Boolean {
        if (!packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            Toast.makeText(this, "この端末はピクチャー イン ピクチャーに対応していません", Toast.LENGTH_SHORT).show()
            return false
        }
        return try {
            enterPictureInPictureMode(pipParams(currentVideoPlaying()))
        } catch (e: IllegalStateException) {
            false
        }
    }

    /** アプリを離れたとき */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val player = supportFragmentManager.findFragmentById(R.id.main_activity_fragment_layout)
        val hasVideo = when (player) {
            is NicoVideoFragment -> player.viewModel.nicoVideoData.value != null
            is JCNicoVideoFragment -> player.viewModel.nicoVideoData.value != null
            else -> false
        }
        val wantsPip = prefSetting.getBoolean("setting_leave_pip", false) ||
            prefSetting.getBoolean("setting_leave_popup", false)
        if (hasVideo && wantsPip) {
            pipTransitionPending = true
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && autoPipEnabled) return
            if (!enterSystemVideoPip()) pipTransitionPending = false
            // A failed PiP request must not silently start the old overlay player.
            return
        }
        // アプリを離れたらポップアップ再生
        val isLeaveAppPopup = prefSetting.getBoolean("setting_leave_popup", false)
        // アプリを離れたらバックグラウンド再生
        val isLeaveAppBackground = prefSetting.getBoolean("setting_leave_background", false)
        // Fragment取得
        supportFragmentManager.findFragmentById(R.id.main_activity_fragment_layout).apply {
            when (this) {
                // 生放送
                is CommentFragment -> {
                    when {
                        isLeaveAppPopup -> startPopupPlay()
                        isLeaveAppBackground -> startBackgroundPlay()
                    }
                }
                is JCNicoLiveFragment -> {
                    viewModel.nicoLiveProgramData.value?.apply {
                        when {
                            isLeaveAppPopup -> startLivePlayService(context = context, mode = "popup", liveId = programId, isTokumei = viewModel.nicoLiveHTML.isPostTokumeiComment, startQuality = viewModel.currentQuality)
                            isLeaveAppBackground -> startLivePlayService(context = context, mode = "background", liveId = programId, isTokumei = viewModel.nicoLiveHTML.isPostTokumeiComment, startQuality = viewModel.currentQuality)
                        }
                    }
                }
                // 動画
                is NicoVideoFragment -> {
                    viewModel.nicoVideoData.value?.apply {
                        if (isLeaveAppBackground) {
                            viewModel.playerIsPlaying.value = false
                        }
                        when {
                            isLeaveAppBackground -> startVideoPlayService(context = context, mode = "background", videoId = videoId, isCache = isCache, videoQuality = viewModel.currentVideoQuality, audioQuality = viewModel.currentAudioQuality, seek = viewModel.currentPosition)
                        }
                    }
                }
                is JCNicoVideoFragment -> {
                    viewModel.nicoVideoData.value?.apply {
                        if (isLeaveAppBackground) {
                            viewModel.playerIsPlaying.value = false
                        }
                        when {
                            isLeaveAppBackground -> startVideoPlayService(context = context, mode = "background", videoId = videoId, isCache = isCache, videoQuality = viewModel.currentVideoQuality, audioQuality = viewModel.currentAudioQuality, seek = viewModel.currentPosition)
                        }
                    }
                }
            }
        }
    }
}
