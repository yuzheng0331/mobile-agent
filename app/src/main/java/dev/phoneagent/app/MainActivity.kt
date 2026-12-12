package dev.phoneagent.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.Log
import android.provider.Settings
import android.view.WindowInsets
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.phoneagent.app.shell.AdbLauncher
import dev.phoneagent.app.shell.Pairing
import dev.phoneagent.app.shell.Shell
import dev.phoneagent.app.site.DryProof
import dev.phoneagent.app.site.PrefsProgressStore
import dev.phoneagent.app.site.PrefsSessionStore
import dev.phoneagent.app.site.SiteBootstrap
import dev.phoneagent.app.site.SiteConfig
import dev.phoneagent.app.site.SiteConfigStore
import dev.phoneagent.app.site.SiteProof
import dev.phoneagent.app.site.UrlConnectionTransport
import dev.phoneagent.core.link.XhsShortLink
import dev.phoneagent.core.pack.Pack
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.quota.parseQuota
import dev.phoneagent.core.qr.QrCode
import dev.phoneagent.core.run.Cadence
import dev.phoneagent.core.run.CadenceParams
import dev.phoneagent.core.run.CarrierSlot
import dev.phoneagent.core.run.Http
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Proof
import dev.phoneagent.core.run.RunHistory
import dev.phoneagent.core.run.RunObserver
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.StepTrace
import dev.phoneagent.core.run.carrierInstance
import dev.phoneagent.core.run.carrierRoundSummary
import dev.phoneagent.core.run.carrierSlotLabel
import dev.phoneagent.core.run.containerInstances
import dev.phoneagent.core.run.containerRoundSummary
import dev.phoneagent.core.run.parseCarrierSlots
import dev.phoneagent.core.run.parseContainerClones
import dev.phoneagent.core.run.roundPlan
import dev.phoneagent.core.run.roundSummary
import dev.phoneagent.core.run.runRound
import dev.phoneagent.core.site.Client
import dev.phoneagent.core.site.Credentials
import dev.phoneagent.core.site.SiteHttp
import dev.phoneagent.core.site.Task
import dev.phoneagent.core.site.taskVariables
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.concurrent.Executors

/** Bundled packs with a run button each, plus a link to the accessibility settings. */
class MainActivity : Activity() {

    private lateinit var service: TextView
    private lateinit var status: TextView
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private lateinit var runOnClone: CheckBox
    private lateinit var inBackground: CheckBox
    private lateinit var loginStatus: TextView

    /** The logged-in user's site, once there is a session; null runs the pack without `site` steps. */
    private var siteHttp: SiteHttp? = null
    /** 测试模式：一切照跑，但不向网站写任何东西（不上传、不提交）。 */
    private var dryRun: CheckBox? = null
    private val commentAccounts by lazy { getSharedPreferences("comment_accounts", MODE_PRIVATE) }
    private val skipXhs get() = commentAccounts.getBoolean("skipXhs", false)
    private val useContainerXhs get() = commentAccounts.getBoolean("useContainerXhs", false)
    private val containerClonesRaw get() = commentAccounts.getString("containerClones", DEFAULT_CONTAINER_CLONES).orEmpty()
    private val carrierSlotsRaw get() = commentAccounts.getString("carrierSlots", DEFAULT_CARRIER_SLOTS).orEmpty()
    private val useOwnClone get() = runOnClone.isChecked

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        service = TextView(this).apply { textSize = 16f }
        status = TextView(this).apply { textSize = 16f }
        loginStatus = TextView(this).apply { textSize = 16f; text = "未登录" }
        val accountInput = EditText(this).apply { hint = "账号" }
        val passwordInput = EditText(this).apply { hint = "密码"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        // Runs on a virtual display while the user goes on using the phone (Background: role or shell mode).
        inBackground = CheckBox(this).apply {
            textSize = 16f
            isChecked = Background.wanted(context)
            setOnCheckedChangeListener { _, on -> Background.want(context, on) }
        }
        val packColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val packs = loadPacks()
        val xhsCommentButton = Button(this).apply {
            text = "跑一条小红书评论任务"
            setOnClickListener { runSiteTask("xhs-comment") }
        }
        val xhsTaskButton = Button(this).apply {
            text = "跑一条小红书互动任务"
            setOnClickListener { runXhsRound() }
        }
        fun refreshPacks() {
            val xhsVisibility = if (skipXhs) View.GONE else View.VISIBLE
            xhsCommentButton.visibility = xhsVisibility
            xhsTaskButton.visibility = xhsVisibility
            packColumn.removeAllViews()
            packs.forEach { (name, pack, problems) ->
                val id = pack?.id ?: name.removeSuffix(".json")
                if (skipXhs && id.startsWith("xhs-")) return@forEach
                if (id == "xhs-container" && !useContainerXhs) return@forEach
                packColumn.addView(Button(this).apply {
                    text = pack?.aliases?.firstOrNull() ?: name
                    isEnabled = pack != null && problems.isEmpty()
                    setOnClickListener { run(pack!!) }
                })
                if (problems.isNotEmpty()) packColumn.addView(TextView(this).apply { text = "$name 无法加载：\n${problems.joinToString("\n")}" })
            }
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(accountInput)
            addView(passwordInput)
            addView(Button(context).apply {
                text = "登录"
                setOnClickListener { login(accountInput.text.toString(), passwordInput.text.toString()) }
            })
            addView(loginStatus)
            listOf("douyin" to "抖音", "xhs" to "小红书").forEach { (platform, name) ->
                val title = "${name}评论号账号名"
                val key = "commentAccount.$platform"
                addView(TextView(context).apply { text = title })
                addView(EditText(context).apply {
                    hint = title
                    contentDescription = title
                    setSingleLine(true)
                    setText(commentAccounts.getString(key, ""))
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                            commentAccounts.edit().putString(key, s.toString()).apply()
                        }
                        override fun afterTextChanged(s: Editable?) {}
                    })
                })
            }
            addView(CheckBox(context).apply {
                text = "我用自己的应用分身管小红书"
                isChecked = skipXhs
                setOnCheckedChangeListener { _, on ->
                    commentAccounts.edit().putBoolean("skipXhs", on).apply()
                    refreshPacks()
                    status.text = if (on) "小红书任务已跳过（你用自己的分身管）" else ""
                }
            })
            addView(CheckBox(context).apply {
                text = "用容器分身跑小红书（自用）"
                isChecked = useContainerXhs
                setOnCheckedChangeListener { _, on ->
                    commentAccounts.edit().putBoolean("useContainerXhs", on).apply()
                    refreshPacks()
                }
            })
            addView(Button(context).apply {
                text = "跑一条网站任务"
                setOnClickListener { runSiteTask() }
            })
            addView(Button(context).apply {
                text = "跑一条评论任务"
                setOnClickListener { runSiteTask("douyin-comment") }
            })
            addView(xhsCommentButton)
            addView(xhsTaskButton)
            addView(TextView(context).apply {
                text = "悟空分身（逗号分隔）"
                textSize = 14f
            })
            addView(EditText(context).apply {
                hint = DEFAULT_CONTAINER_CLONES
                contentDescription = "悟空分身（逗号分隔）"
                setSingleLine(true)
                setText(containerClonesRaw)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        commentAccounts.edit().putString("containerClones", s?.toString() ?: "").apply()
                    }
                })
            })
            addView(Button(context).apply {
                text = "跑一条容器互动任务"
                setOnClickListener {
                    android.util.Log.i("PhoneAgent", "container button clicked")
                    runContainerRound()
                    android.util.Log.i("PhoneAgent", "container round returned")
                }
            })
            addView(TextView(context).apply {
                text = "分身槽位（每行：类型|包名|分身名）"
                textSize = 14f
            })
            addView(EditText(context).apply {
                hint = DEFAULT_CARRIER_SLOTS
                contentDescription = "分身槽位（每行：类型|包名|分身名）"
                setSingleLine(false)
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                minLines = 5
                setText(carrierSlotsRaw)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        commentAccounts.edit().putString("carrierSlots", s?.toString() ?: "").apply()
                    }
                })
            })
            addView(Button(context).apply {
                text = "跑一条分身互动任务"
                setOnClickListener {
                    Log.i(TAG, "carrier button clicked")
                    runCarrierRound()
                }
            })
            addView(TextView(context).apply {
                text = "微信切号（填微信号，如 xyf563005）"
                textSize = 14f
            })
            addView(EditText(context).apply {
                hint = "微信号"
                setText(wechatAccountPrefs.getString("wechatAccount", ""))
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun afterTextChanged(s: android.text.Editable?) {
                        wechatAccountPrefs.edit().putString("wechatAccount", s?.toString() ?: "").apply()
                    }
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                })
            })
            addView(Button(context).apply {
                text = "跑一条扫码任务（微信）"
                setOnClickListener { runScanTask() }
            })
            addView(EditText(context).apply {
                hint = "微信任务链接"
                contentDescription = "微信任务链接"
                setSingleLine(true)
                setText(wechatAccountPrefs.getString("wechatLink", ""))
                addTextChangedListener(object : TextWatcher {
                    override fun afterTextChanged(s: Editable?) {
                        wechatAccountPrefs.edit().putString("wechatLink", s?.toString() ?: "").apply()
                    }
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                })
            })
            addView(Button(context).apply {
                text = "切到指定微信账号"
                setOnClickListener { runWechatSwitch() }
            })
            addView(Button(context).apply {
                text = "微信关注（当前视频页）"
                setOnClickListener { runScanTask("wechat-follow-account") }
            })
            addView(Button(context).apply {
                text = "微信视频号任务（用当前任务链接）"
                setOnClickListener { runWechatTask() }
            })
            addView(service)
            addView(inBackground)
            addView(CheckBox(context).apply {
                text = "跑分身"
                isChecked = commentAccounts.getBoolean("runOnClone", false)
                setOnCheckedChangeListener { _, on ->
                    commentAccounts.edit().putBoolean("runOnClone", on).apply()
                }
                runOnClone = this
            })
        addView(CheckBox(context).apply {
            text = "测试模式（不写网站：不上传、不提交）"
            isChecked = true
            dryRun = this
        })
            addView(Button(context).apply {
                text = "最近的运行"
                setOnClickListener { showRecentRuns() }
            })
            addView(status)
            addView(Button(context).apply {
                text = "打开无障碍设置"
                setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            })
            // Once, for background runs without a computer: the code goes in through a notification (Pairing).
            addView(Button(context).apply {
                text = "授予悬浮窗权限（后台启动豆包用）"
                setOnClickListener {
                    if (Settings.canDrawOverlays(this@MainActivity)) {
                        status.text = "已授予"
                    } else {
                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    }
                }
            })
            addView(Button(context).apply {
                text = "配对无线调试（后台运行用，只需一次）"
                setOnClickListener {
                    if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
                    }
                    Pairing.show(context)
                    startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                }
            })
            // Optional: OCR tasks run ~30% faster with our (keyboard-less) input method enabled.
            addView(Button(context).apply {
                text = "启用加速（在输入法列表里打开 Phone Agent 加速）"
                setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            })
        }
        refreshPacks()
        column.addView(packColumn)
        setContentView(ScrollView(this).apply { addView(column) })
        restoreSession()
    }

    /** A session saved by an earlier login, restored so a restart doesn't require logging in again. */
    private fun restoreSession() {
        val config = SiteConfigStore(this).load() ?: return
        val session = PrefsSessionStore(this).load() ?: return
        val client = Client(config.base, config.domain, UrlConnectionTransport(), config.anonKey)
        siteHttp = SiteHttp(client, session, PrefsSessionStore(this), UrlConnectionTransport())
        loginStatus.text = "已登录：${session.userId}"
    }

    private fun login(account: String, password: String) {
        val siteUrl = BuildConfig.SITE_URL
        if (siteUrl.isBlank()) {
            loginStatus.text = "未配置站点（local.properties 里加 SITE_URL）"
            return
        }
        loginStatus.text = "登录中…"
        worker.execute {
            val transport = UrlConnectionTransport()
            val result = SiteBootstrap(transport).discover(siteUrl).fold(
                onSuccess = { endpoints ->
                    val client = Client(endpoints.base, endpoints.domain, transport, endpoints.anonKey)
                    client.login(Credentials(account, password)).map { session -> Triple(endpoints, client, session) }
                },
                onFailure = { Result.failure(it) },
            )
            runOnUiThread {
                result.onSuccess { (endpoints, client, session) ->
                    SiteConfigStore(this).save(SiteConfig(endpoints.base, endpoints.domain, endpoints.anonKey))
                    PrefsSessionStore(this).save(session)
                    siteHttp = SiteHttp(client, session, PrefsSessionStore(this), UrlConnectionTransport())
                    loginStatus.text = "已登录：${session.userId}"
                }.onFailure { e ->
                    loginStatus.text = "登录失败：${e.message}"
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The launcher may get the role back while this screen is up.
        Background.onChange = { runOnUiThread(::refresh) }
        refresh()
        retryRoleRestore()
    }

    override fun onPause() {
        Background.onChange = null
        roleRetry?.let { handler.removeCallbacks(it) }
        roleRetry = null
        super.onPause()
    }

    /**
     * 后台授权丢了就自己试着拿回来（T-021 后补）：用户勾了后台运行、曾经拿到过角色、现在没了，
     * 就走 shell 服务重新分配。拿不到就每 30 秒再试，最多 10 次；都失败才留提示。
     * 不弹窗、不打断——用户随时可以正常用手机。
     */
    private var roleRetry: Runnable? = null

    private fun retryRoleRestore(attempt: Int = 0) {
        roleRetry?.let { handler.removeCallbacks(it) }
        roleRetry = null
        if (!Background.wanted(this) || !Background.lostRole(this)) return
        // 没有 shell 服务就先把它拉起来：配过一次对之后密钥在 filesDir/adb，重连不需要用户操作。
        if (Shell.server == null) {
            Log.i(TAG, "后台模式：先起 shell 服务（配对过就会自己连上）")
            runCatching { AdbLauncher.start(this) }
        }
        if (Background.restoreRole(this)) {
            Log.i(TAG, "后台模式：授权已自动恢复")
            refresh()
            return
        }
        if (attempt >= 10) {
            Log.i(TAG, "后台模式：自动恢复放弃（试了 $attempt 次），等用户配对无线调试")
            return
        }
        val next = Runnable { retryRoleRestore(attempt + 1) }
        roleRetry = next
        handler.postDelayed(next, 30_000)
    }

    private fun refresh() {
        service.text = if (AgentService.instance != null) "无障碍服务：已开启" else "无障碍服务：未开启"
        inBackground.text = "后台运行（在虚拟屏上跑，你可以照常用手机）" + when {
            Background.hasRole(this) -> ""
            Shell.server != null -> "：shell 模式"
            Background.lostRole(this) -> "：授权没了，连着 Wi-Fi 跑一次后台任务就会恢复"
            else -> "：未授权，先配对无线调试"
        }
    }

    /** 从网站取第一条 active 任务，按任务卡拼变量，跑 `douyin-task` 包(T-018)。 */

    /**
     * 把运行轨迹写进 `filesDir/last-run.txt`，每次运行开始时先把上一份归档到 `filesDir/runs/<yyyyMMdd-HHmmss>.txt`（最多留 20 份）。
     * 只写步骤名、耗时、结果码和停止原因——不含界面文字、截图，符合 I3。
     */
    private fun traceFile(line: String, truncate: Boolean = false) {
        val file = java.io.File(filesDir, "last-run.txt")
        if (truncate) {
            RunHistory.archive(file, java.io.File(filesDir, "runs/"))
            runCatching { file.writeText("") }
        } else {
            runCatching { file.appendText(line + "\n") }
        }
    }

    private fun showRecentRuns() {
        status.text = RunHistory.recentSummary(java.io.File(filesDir, "last-run.txt"), java.io.File(filesDir, "runs/"))
    }


    /** 跑微信扫码包：不取网站任务，直接用相册里最新一张（调试用，真流程要先把二维码写进相册）。 */

    private val wechatAccountPrefs by lazy { getSharedPreferences("wechat_account", MODE_PRIVATE) }

    /** 跑微信切号包：目标账号来自上面那个输入框（微信号，面板里唯一）。 */
    private fun runWechatSwitch() {
        val wxid = wechatAccountPrefs.getString("wechatAccount", "").orEmpty().trim()
        if (wxid.isEmpty()) {
            status.text = "没填微信切号的微信号，已跳过"
            return
        }
        val pack = runCatching { Packs.parse(assets.open("wechat-switch-account.json").bufferedReader().readText()) }.getOrNull()
        if (pack == null) {
            status.text = "wechat-switch-account 包加载失败"
            return
        }
        val vars = mapOf("task" to buildJsonObject { put("wechatAccount", wxid) })
        run(pack, vars, platform = "微信")
    }

    private fun runScanTask(packId: String = "wechat-scan-album") {
        val pack = runCatching { Packs.parse(assets.open("$packId.json").bufferedReader().readText()) }.getOrNull()
        if (pack == null) {
            status.text = "$packId 包加载失败"
            return
        }
        val vars = mapOf("task" to buildJsonObject {
            put("id", "debug-" + System.currentTimeMillis())
            put("title", "微信调试")
        })
        run(pack, vars, platform = "微信")
    }

    private fun runWechatTask() = runSiteTask("wechat-task")

    private data class FetchedSiteTask(
        val error: String?,
        val task: Task?,
        val pack: Pack?,
        val resolvedAppUrl: String?,
        val skippedWechat: Int,
        val skippedXhs: Int,
    )

    private fun fetchSiteTask(site: SiteHttp, config: SiteConfig, packId: String): FetchedSiteTask {
        val client = Client(config.base, config.domain, UrlConnectionTransport(), config.anonKey)
        // A token from yesterday would 401; refresh first when it has expired, and once more if the call fails.
        if (site.current().expiresAtMs <= System.currentTimeMillis()) site.refreshNow()
        var fetched = client.tasks(site.current())
        if (fetched.isFailure && site.refreshNow()) fetched = client.tasks(site.current())
        // 微信任务允许缺链接进入入口校验，明确提示 task.url 缺失。
        val wantPlatform = when {
            packId == "wechat-task" -> "微信"
            packId.startsWith("xhs") -> "小红书"
            else -> "抖音"
        }
        val skippedWechat = if (packId == "wechat-task") 0 else fetched.getOrNull().orEmpty().count {
            it.status == "active" && it.platform == "微信"
        }
        val skippedXhs = if (!skipXhs) 0 else fetched.getOrNull().orEmpty().count {
            it.status == "active" && it.platform == "小红书"
        }
        val task = fetched.getOrNull()?.firstOrNull {
            it.status == "active" && it.platform == wantPlatform && (packId == "wechat-task" || !it.linkUrl.isNullOrBlank()) &&
                (!skipXhs || it.platform != "小红书") &&
                (packId == "wechat-task" || it.platform != "微信")
        }
        val pack = task?.let {
            runCatching { Packs.parse(assets.open("$packId.json").bufferedReader().readText()) }.getOrNull()
        }
        val resolvedAppUrl = if (task?.platform == "小红书" && task.linkUrl?.contains("xhslink") == true) {
            runCatching {
                val url = task.linkUrl?.let { Regex("""https?://xhslink\.(?:cn|com)/o/[A-Za-z0-9]+""").find(it)?.value }
                XhsShortLink.noteId(url?.let { UrlConnectionTransport().resolve(it) })?.let { "xhsdiscover://item/$it" }
            }.getOrNull()
        } else null
        val error = if (fetched.isFailure) fetched.exceptionOrNull()?.message ?: "未知" else null
        return FetchedSiteTask(error, task, pack, resolvedAppUrl, skippedWechat, skippedXhs)
    }

    private fun runSiteTask(packId: String = "douyin-task") {
        val site = siteHttp ?: return run { status.text = "未登录，没法跑网站任务" }
        val config = SiteConfigStore(this).load() ?: return run { status.text = "未配置站点" }
        val commentPlatform = if (packId.startsWith("xhs")) "xhs" else "douyin"
        val commentAccount = commentAccounts.getString("commentAccount.$commentPlatform", "")
        status.text = "取任务中…"
        worker.execute {
            val fetched = fetchSiteTask(site, config, packId)
            runOnUiThread {
                when {
                    fetched.error != null -> status.text = "取任务失败：${fetched.error}"
                    fetched.task == null -> status.text = "没有可跑的网站任务"
                    fetched.pack == null -> status.text = "$packId 包加载失败"
                    else -> run(
                        fetched.pack,
                        taskVariables(fetched.task, parseQuota(fetched.task.name), resolvedAppUrl = fetched.resolvedAppUrl, commentAccount = commentAccount),
                        platform = fetched.task.platform,
                    )
                }
                if (fetched.skippedWechat > 0) status.append("\n微信任务暂时短路，跳过 ${fetched.skippedWechat} 条")
                if (fetched.skippedXhs > 0) status.append("\n小红书任务已跳过 ${fetched.skippedXhs} 条（使用自己的应用分身）")
            }
        }
    }

    /**
     * T-063 小红书一轮编排：按 `useOwnClone` 决定跑 `["main"]` 还是 `["main", "clone"]`（本体在前），
     * 两个实例之间回桌面并 `force-stop` 目标 App，单实例失败不中断整轮，结束汇总按进度表计数。
     */
    private fun runXhsRound() {
        if (skipXhs) {
            status.text = "小红书任务已跳过 1 条（使用自己的应用分身）"
            return
        }
        val site = siteHttp ?: return run { status.text = "未登录，没法跑网站任务" }
        val config = SiteConfigStore(this).load() ?: return run { status.text = "未配置站点" }
        val device = AgentService.instance ?: return run { status.text = "请先开启无障碍服务" }
        val includeClone = useOwnClone
        val background = inBackground.isChecked
        val isDryRun = dryRun?.isChecked == true
        val commentAccount = commentAccounts.getString("commentAccount.xhs", "")
        val metrics = windowManager.maximumWindowMetrics
        val statusBar = metrics.windowInsets.getInsets(WindowInsets.Type.statusBars()).top
        val dpi = resources.displayMetrics.densityDpi
        val app = applicationContext
        status.text = "取任务中…"
        worker.execute {
            val fetched = fetchSiteTask(site, config, "xhs-task")
            if (fetched.error != null || fetched.task == null || fetched.pack == null) {
                runOnUiThread {
                    status.text = when {
                        fetched.error != null -> "取任务失败：${fetched.error}"
                        fetched.task == null -> "没有可跑的网站任务"
                        else -> "xhs-task 包加载失败"
                    }
                    if (fetched.skippedWechat > 0) status.append("\n微信任务暂时短路，跳过 ${fetched.skippedWechat} 条")
                    if (fetched.skippedXhs > 0) status.append("\n小红书任务已跳过 ${fetched.skippedXhs} 条（使用自己的应用分身）")
                }
                return@execute
            }
            val task = fetched.task
            val pack = fetched.pack
            val plan = roundPlan(includeClone)
            val quota = parseQuota(task.name)
            Log.i(TAG, "carrier task name=${task.name} quota like=${quota.like} follow=${quota.follow} favorite=${quota.favorite}")
            val baseVars = taskVariables(task, quota, resolvedAppUrl = fetched.resolvedAppUrl, commentAccount = commentAccount)
            val progress = Progress(PrefsProgressStore(app))
            val proof = buildProof(isDryRun, device, progress, task.platform, app)
            val cadence = Cadence(CadenceParams(InstallId.of(app)), seed = System.nanoTime(), sleep = Thread::sleep)
            val ocr = "ocr" in pack.needs
            device.useOcr(ocr)
            val startedAt = android.os.SystemClock.uptimeMillis()
            val lines = java.util.Collections.synchronizedList(mutableListOf<String>())
            Log.i(TAG, "ROUND start ${pack.id} task=${task.id} plan=$plan")
            traceFile(pack.id, truncate = true)
            runOnUiThread { status.text = "运行中：${pack.id}" }
            val roundResult = runRound(
                instances = plan,
                resetBetween = { resetBetweenInstances(device, pack.requires) },
            ) { inst ->
                val instLabel = if (inst == "clone") "分身" else "本体"
                Log.i(TAG, "ROUND instance ${pack.id} inst=$inst")
                traceFile("INSTANCE $inst")
                if (plan.size > 1) {
                    lines += "—— $instLabel ——"
                    val snapshot = synchronized(lines) { lines.joinToString("\n") }
                    runOnUiThread { status.text = "运行中：${pack.id}（$instLabel）\n$snapshot" }
                }
                executePackOnce(
                    pack = pack,
                    variables = baseVars,
                    instance = inst,
                    device = device,
                    progress = progress,
                    proof = proof,
                    cadence = cadence,
                    background = background,
                    ocr = ocr,
                    width = metrics.bounds.width(),
                    height = metrics.bounds.height() - statusBar,
                    statusBar = statusBar,
                    dpi = dpi,
                    app = app,
                    lines = lines,
                    runningTitle = if (plan.size > 1) "运行中：${pack.id}（$instLabel）" else "运行中：${pack.id}",
                )
            }
            val summary = roundSummary(progress, task.id, task.platform)
            val failureLines = roundResult.failures.map { failure ->
                val label = if (failure.instance == "clone") "分身" else "本体"
                "$label 失败：${failure.error}"
            }
            val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
            Log.i(TAG, "ROUND end ${pack.id} $summary failures=${roundResult.failures.size} total=${tookMs}ms")
            traceFile("END $summary")
            device.hideHint()
            if (failureLines.isNotEmpty()) {
                device.showHint("Phone Agent $summary（${failureLines.joinToString("；")}）")
                Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
            }
            val header = (listOf(summary) + failureLines).joinToString("\n")
            val body = synchronized(lines) { lines.joinToString("\n") }
            runOnUiThread { status.text = if (body.isEmpty()) header else "$header\n$body" }
        }
    }

    /**
     * T-064 悟空分身多开一轮编排：复用 `fetchSiteTask` 取小红书任务与 `taskVariables` 注入路径，
     * 按输入框解析出的分身名逐个跑 `xhs-container-task`（注入 `task.inst = container:info.red.virtual#<clone>`
     * 与 `task.containerClone = <clone>`），单个分身失败不中断，结束按逐条结果汇总。
     */
    private fun runContainerRound() {
        val clones = parseContainerClones(containerClonesRaw)
        android.util.Log.i("PhoneAgent", "container: clones=${clones} raw=${containerClonesRaw}")
        if (clones.isEmpty()) {
            status.text = "没填悟空分身名（请用逗号分隔，例如 $DEFAULT_CONTAINER_CLONES）"
            return
        }
        val site = siteHttp ?: return run { android.util.Log.i("PhoneAgent", "container: no site session"); status.text = "未登录，没法跑网站任务" }
        val config = SiteConfigStore(this).load() ?: return run { android.util.Log.i("PhoneAgent", "container: no site config"); status.text = "未配置站点" }
        val device = AgentService.instance ?: return run { android.util.Log.i("PhoneAgent", "container: no accessibility service"); status.text = "请先开启无障碍服务" }
        val background = inBackground.isChecked
        val isDryRun = dryRun?.isChecked == true
        val commentAccount = commentAccounts.getString("commentAccount.xhs", "")
        val metrics = windowManager.maximumWindowMetrics
        val statusBar = metrics.windowInsets.getInsets(WindowInsets.Type.statusBars()).top
        val dpi = resources.displayMetrics.densityDpi
        val app = applicationContext
        status.text = "取任务中…"
        worker.execute {
            val fetched = fetchSiteTask(site, config, "xhs-container-task")
            android.util.Log.i("PhoneAgent", "container fetch: error=${fetched.error} task=${fetched.task?.id} pack=${fetched.pack?.id}")
            if (fetched.error != null || fetched.task == null || fetched.pack == null) {
                runOnUiThread {
                    status.text = when {
                        fetched.error != null -> "取任务失败：${fetched.error}"
                        fetched.task == null -> "没有可跑的网站任务"
                        else -> "xhs-container-task 包加载失败"
                    }
                    if (fetched.skippedWechat > 0) status.append("\n微信任务暂时短路，跳过 ${fetched.skippedWechat} 条")
                    if (fetched.skippedXhs > 0) status.append("\n小红书任务已跳过 ${fetched.skippedXhs} 条（使用自己的应用分身）")
                }
                return@execute
            }
            val task = fetched.task
            val pack = fetched.pack
            val baseVars = taskVariables(task, parseQuota(task.name), resolvedAppUrl = fetched.resolvedAppUrl, commentAccount = commentAccount)
            val taskUrl = ((baseVars["task"] as? JsonObject)?.get("url") as? JsonPrimitive)?.content
            if ("qr" in pack.needs && taskUrl.isNullOrBlank()) {
                runOnUiThread { status.text = "这条任务缺少 task.url：请选用带链接的任务" }
                return@execute
            }
            val containerPkg = pack.requires.firstOrNull() ?: WUKONG_PACKAGE
            val instances = containerInstances(containerPkg, clones)
            val progress = Progress(PrefsProgressStore(app))
            val proof = buildProof(isDryRun, device, progress, task.platform, app)
            val cadence = Cadence(CadenceParams(InstallId.of(app)), seed = System.nanoTime(), sleep = Thread::sleep)
            val ocr = "ocr" in pack.needs
            device.useOcr(ocr)
            val startedAt = android.os.SystemClock.uptimeMillis()
            val lines = java.util.Collections.synchronizedList(mutableListOf<String>())
            Log.i(TAG, "CONTAINER_ROUND start ${pack.id} task=${task.id} clones=$clones instances=$instances")
            traceFile(pack.id, truncate = true)
            runOnUiThread { status.text = "运行中：${pack.id}" }
            val roundResult = runRound(
                instances = instances,
                resetBetween = { resetBetweenInstances(device, pack.requires) },
            ) { inst ->
                val clone = inst.substringAfter('#', inst)
                Log.i(TAG, "CONTAINER_ROUND clone ${pack.id} clone=$clone inst=$inst")
                traceFile("INSTANCE $inst")
                if (instances.size > 1) {
                    lines += "—— $clone ——"
                    val snapshot = synchronized(lines) { lines.joinToString("\n") }
                    runOnUiThread { status.text = "运行中：${pack.id}（$clone）\n$snapshot" }
                }
                val cloneVars = baseVars + ("task" to JsonObject(
                    ((baseVars["task"] as? JsonObject)?.toMap() ?: emptyMap()) +
                        ("containerClone" to JsonPrimitive(clone)),
                ))
                executePackOnce(
                    pack = pack,
                    variables = cloneVars,
                    instance = inst,
                    device = device,
                    progress = progress,
                    proof = proof,
                    cadence = cadence,
                    background = background,
                    ocr = ocr,
                    width = metrics.bounds.width(),
                    height = metrics.bounds.height() - statusBar,
                    statusBar = statusBar,
                    dpi = dpi,
                    app = app,
                    lines = lines,
                    runningTitle = if (instances.size > 1) "运行中：${pack.id}（$clone）" else "运行中：${pack.id}",
                )
            }
            val summary = containerRoundSummary(roundResult)
            val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
            Log.i(TAG, "CONTAINER_ROUND end ${pack.id} $summary failures=${roundResult.failures.size} total=${tookMs}ms")
            traceFile("END $summary")
            device.hideHint()
            if (!roundResult.allOk) {
                device.showHint("Phone Agent $summary")
                Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
            }
            val body = synchronized(lines) { lines.joinToString("\n") }
            runOnUiThread { status.text = if (body.isEmpty()) summary else "$summary\n$body" }
        }
    }

    /**
     * T-065 分身槽位编排：复用 `fetchSiteTask` 取小红书任务与 `runRound`，
     * 按多行输入框解析出的容器/独立安装槽位逐个跑 `xhs-carrier-task`
     *（注入 `task.carrierKind`、`task.carrierPkg`、`task.carrierClone` 与隔离进度键的 `task.inst`），
     * 单槽位失败不中断整轮，结束按简写名逐条汇总。
     */
    private fun runCarrierRound() {
        val slots = parseCarrierSlots(carrierSlotsRaw)
        Log.i(TAG, "carrier: slots=$slots")
        if (slots.isEmpty()) {
            status.text = "没填分身槽位（每行：类型|包名|分身名）"
            return
        }
        val site = siteHttp ?: return run { Log.i(TAG, "carrier: no site session"); status.text = "未登录，没法跑网站任务" }
        val config = SiteConfigStore(this).load() ?: return run { Log.i(TAG, "carrier: no site config"); status.text = "未配置站点" }
        val device = AgentService.instance ?: return run { Log.i(TAG, "carrier: no accessibility service"); status.text = "请先开启无障碍服务" }
        val background = inBackground.isChecked
        val isDryRun = dryRun?.isChecked == true
        val commentAccount = commentAccounts.getString("commentAccount.xhs", "")
        val metrics = windowManager.maximumWindowMetrics
        val statusBar = metrics.windowInsets.getInsets(WindowInsets.Type.statusBars()).top
        val dpi = resources.displayMetrics.densityDpi
        val app = applicationContext
        status.text = "取任务中…"
        worker.execute {
            val fetched = fetchSiteTask(site, config, "xhs-carrier-task")
            Log.i(TAG, "carrier fetch: error=${fetched.error} task=${fetched.task?.id} pack=${fetched.pack?.id}")
            if (fetched.error != null || fetched.task == null || fetched.pack == null) {
                runOnUiThread {
                    status.text = when {
                        fetched.error != null -> "取任务失败：${fetched.error}"
                        fetched.task == null -> "没有可跑的网站任务"
                        else -> "xhs-carrier-task 包加载失败"
                    }
                    if (fetched.skippedWechat > 0) status.append("\n微信任务暂时短路，跳过 ${fetched.skippedWechat} 条")
                    if (fetched.skippedXhs > 0) status.append("\n小红书任务已跳过 ${fetched.skippedXhs} 条（使用自己的应用分身）")
                }
                return@execute
            }
            val task = fetched.task
            val pack = fetched.pack
            val baseVars = taskVariables(task, parseQuota(task.name), resolvedAppUrl = fetched.resolvedAppUrl, commentAccount = commentAccount)
            val slotByInstance = LinkedHashMap<String, CarrierSlot>()
            for (slot in slots) {
                slotByInstance.putIfAbsent(carrierInstance(slot), slot)
            }
            val instances = slotByInstance.keys.toList()
            val resetPackages = (pack.requires + slotByInstance.values.map { it.pkg }).distinct()
            val progress = Progress(PrefsProgressStore(app))
            val proof = buildProof(isDryRun, device, progress, task.platform, app)
            val cadence = Cadence(CadenceParams(InstallId.of(app)), seed = System.nanoTime(), sleep = Thread::sleep)
            val ocr = "ocr" in pack.needs
            device.useOcr(ocr)
            val startedAt = android.os.SystemClock.uptimeMillis()
            val lines = java.util.Collections.synchronizedList(mutableListOf<String>())
            Log.i(TAG, "CARRIER_ROUND start ${pack.id} task=${task.id} instances=$instances")
            traceFile(pack.id, truncate = true)
            runOnUiThread { status.text = "运行中：${pack.id}" }
            val roundResult = runRound(
                instances = instances,
                resetBetween = { resetBetweenInstances(device, resetPackages) },
            ) { inst ->
                val slot = slotByInstance.getValue(inst)
                val label = carrierSlotLabel(slot)
                Log.i(TAG, "CARRIER_ROUND slot ${pack.id} label=$label inst=$inst")
                traceFile("INSTANCE $inst")
                if (instances.size > 1) {
                    lines += "—— $label ——"
                    val snapshot = synchronized(lines) { lines.joinToString("\n") }
                    runOnUiThread { status.text = "运行中：${pack.id}（$label）\n$snapshot" }
                }
                val slotVars = baseVars + ("task" to JsonObject(
                    ((baseVars["task"] as? JsonObject)?.toMap() ?: emptyMap()) +
                        ("carrierKind" to JsonPrimitive(slot.kind)) +
                        ("carrierPkg" to JsonPrimitive(slot.pkg)) +
                        ("carrierClone" to JsonPrimitive(slot.clone)),
                ))
                executePackOnce(
                    pack = pack,
                    variables = slotVars,
                    instance = inst,
                    device = device,
                    progress = progress,
                    proof = proof,
                    cadence = cadence,
                    background = background,
                    ocr = ocr,
                    width = metrics.bounds.width(),
                    height = metrics.bounds.height() - statusBar,
                    statusBar = statusBar,
                    dpi = dpi,
                    app = app,
                    lines = lines,
                    runningTitle = if (instances.size > 1) "运行中：${pack.id}（$label）" else "运行中：${pack.id}",
                )
            }
            val summary = carrierRoundSummary(roundResult)
            val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
            Log.i(TAG, "CARRIER_ROUND end ${pack.id} $summary failures=${roundResult.failures.size} total=${tookMs}ms")
            traceFile("END $summary")
            device.hideHint()
            if (!roundResult.allOk) {
                device.showHint("Phone Agent $summary")
                Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
            }
            val body = synchronized(lines) { lines.joinToString("\n") }
            runOnUiThread { status.text = if (body.isEmpty()) summary else "$summary\n$body" }
        }
    }

    /** 两个实例之间的状态复位：回桌面（ACTION_MAIN + CATEGORY_HOME），并 force-stop 目标 App。 */
    private fun resetBetweenInstances(device: AgentService, packages: List<String>) {
        Log.i(TAG, "ROUND reset home & force-stop packages=$packages")
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { device.startActivity(home) }
            .onFailure { Log.w(TAG, "ROUND reset home failed: ${it.message}") }
        device.awaitSettle(RESET_SETTLE_MS)
        val am = getSystemService(android.app.ActivityManager::class.java)
        for (pkg in packages) {
            val stopped = forceStopPackage(pkg)
            // shell 服务不可用时，退一步用 killBackgroundProcesses：回桌面后目标已在后台，
            // 这一下足够让它下次冷启动（剪贴板提示只在冷启动时读）。
            val killed = runCatching { am?.killBackgroundProcesses(pkg) ?: false }.getOrDefault(false)
            Log.i(TAG, "ROUND reset force-stop pkg=$pkg ok=$stopped killBg=$killed")
        }
        device.awaitSettle(RESET_SETTLE_MS)
    }

    private fun forceStopPackage(targetPackage: String): Boolean {
        if (targetPackage.isBlank() || targetPackage == packageName) return false
        if (runCatching { Shell.server?.forceStop(targetPackage) == true }.getOrDefault(false)) return true
        return runCatching {
            val process = ProcessBuilder("am", "force-stop", targetPackage).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText()
            val ok = process.waitFor() == 0 && "Error" !in output && "SecurityException" !in output
            if (!ok) Log.w(TAG, "force-stop $targetPackage via am failed (${process.exitValue()}): ${output.trim()}")
            ok
        }.onFailure {
            Log.w(TAG, "force-stop $targetPackage failed: ${it.message}")
        }.getOrDefault(false)
    }

    private fun buildProof(
        isDryRun: Boolean,
        device: AgentService,
        progress: Progress,
        platform: String,
        app: android.content.Context,
    ): Proof? = if (isDryRun) {
        DryProof
    } else {
        siteHttp?.let { site ->
            SiteConfigStore(app).load()?.let { config ->
                SiteProof(
                    device,
                    Client(config.base, config.domain, UrlConnectionTransport(), config.anonKey),
                    site,
                    progress,
                    platform,
                    site.current().userId,
                )
            }
        }
    }

    private fun executePackOnce(
        pack: Pack,
        variables: Map<String, JsonElement>,
        instance: String,
        device: AgentService,
        progress: Progress,
        proof: Proof?,
        cadence: Cadence,
        background: Boolean,
        ocr: Boolean,
        width: Int,
        height: Int,
        statusBar: Int,
        dpi: Int,
        app: android.content.Context,
        lines: MutableList<String>,
        runningTitle: String,
    ): String? {
        val qrUrl = if (pack.id == "wechat-task" || "qr" in pack.needs) {
            val url = ((variables["task"] as? JsonObject)?.get("url") as? JsonPrimitive)?.content
            if (url.isNullOrBlank()) return "这条任务缺少 task.url：请选用带链接的任务"
            url
        } else null
        val pictures = if (qrUrl != null) PictureLibrary(app) else null
        var qrHandle: String? = null
        // No role and no shell server: start one over wireless debugging (it also gives the role back).
        if (background && !Background.hasRole(app) && Shell.server == null) AdbLauncher.start(app)
        // Neither role nor shell server: run on the main display rather than not at all.
        val display = if (!background) 0 else Background.display(app, width, height, dpi) ?: 0
        if (background && display == 0) lines += "后台运行不可用（${AdbLauncher.problem ?: "没有授权，也没有 shell 服务"}），改在前台跑"
        // In the background the user may be typing: never take their keyboard away.
        val fast = ocr && display == 0 && device.useFastCores(true)
        if (ocr && !fast) lines += if (display != 0) "后台运行：OCR 只能用部分 CPU 核" else "未启用加速：OCR 只能用部分 CPU 核，会慢约 30%"
        device.display = display
        device.displayTop = statusBar
        val result = try {
            if (qrUrl != null && pictures != null) {
                qrHandle = pictures.saveImage(
                    QrPng.render(QrCode.encode(qrUrl)),
                    "${pack.id}-${System.currentTimeMillis()}.png",
                ).getOrThrow()
            }
            val runVariables = variables + ("task" to JsonObject(
                ((variables["task"] as? JsonObject)?.toMap() ?: emptyMap()) +
                    ("inst" to JsonPrimitive(instance)) + // task.inst controls launch; task.instance remains the progress label.
                    ("instance" to JsonPrimitive(when {
                        instance.startsWith("container:") || pack.id.endsWith("-container") || pack.id.contains("-container-") -> "容器"
                        instance.startsWith("standalone:") -> "独立"
                        instance == "clone" || pack.id.endsWith("-clone") -> "分身"
                        else -> "本体"
                    })),
            ))
            Runner(device, http = siteHttp, proof = proof, progress = progress, instances = LauncherAppsCatalog(app), initial = runVariables, cadence = cadence, observer = object : RunObserver {
                override fun onStep(trace: StepTrace) {
                    device.hideHint()
                    val line = timing(trace)
                    Log.i(TAG, "RUN step ${trace.index} ${trace.outcome} ${trace.findMs + trace.actMs + trace.settleMs + trace.checkMs}ms | $line")
                    traceFile(line)
                    // 失败即时截图（只在 debug 构建）：排查时能看到"出错那一刻"的画面，
                    // 而不是事后手动截的。只存本机 files/debug-fails/，不上传、不进轨迹、每轮开始清空。
                    if (BuildConfig.DEBUG && trace.outcome != Outcome.SUCCESS) {
                        runCatching { saveDebugShot(app, device, trace) }
                    }
                    lines += line
                    val snapshot = synchronized(lines) { lines.joinToString("\n") }
                    runOnUiThread { status.text = "$runningTitle\n$snapshot" }
                }

                // The service's overlay strip: vivo drops toasts while this activity is in the background.
                // A dialog on the virtual display can't be seen, let alone closed, by the user.
                override fun onStuck(reason: String) {
                    device.showHint(
                        if (display != 0) "Phone Agent 后台任务卡住：$reason"
                        else "Phone Agent：$reason\n如果有弹窗，请手动关掉，关掉后会自动重试（最多等 20 秒）",
                    )
                }
            }).run(pack)
        } finally {
            device.display = 0
            if (Background.owns(display)) Background.release()
            // Back to the user's keyboard whatever happened (a crash is covered on the next service start).
            if (fast) device.useFastCores(false)
            qrHandle?.let { handle ->
                if (pictures != null && !pictures.deleteImage(handle)) {
                    Log.w(TAG, "临时二维码删除失败")
                    lines += "临时二维码删除失败，请在相册中手动删除"
                }
            }
        }
        val last = result.steps.lastOrNull()
        val inUse = device.foreground(0).takeIf { display != 0 && it in pack.requires }
            ?.let { runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(it, 0)) }.getOrDefault(it) }
        return result.reason?.let {
            when {
                inUse != null && last?.outcome == Outcome.WRONG_APP -> "$it（$inUse 在主屏打开了，后台任务没法再操作它）"
                inUse != null && last?.outcome == Outcome.ACTION_FAILED && last.action == "launch" -> "$it（$inUse 正在主屏使用，后台任务不会把它拉走；离开它后再试）"
                else -> it
            }
        }
    }

    private fun run(pack: Pack, initial: Map<String, JsonElement> = emptyMap(), platform: String = pack.id) {
        if (skipXhs && pack.id.startsWith("xhs-")) {
            status.text = "小红书任务已跳过 1 条（使用自己的应用分身）"
            return
        }
        if (pack.id == "xhs-container" && !useContainerXhs) {
            status.text = "容器分身未启用，已跳过"
            return
        }
        val device = AgentService.instance ?: return run { status.text = "请先开启无障碍服务" }
        val variables = if (pack.id == "wechat-task" && "task" !in initial) {
            val link = wechatAccountPrefs.getString("wechatLink", "").orEmpty().trim()
            if (link.isEmpty()) {
                status.text = "没填微信任务链接"
                return
            }
            mapOf("task" to buildJsonObject {
                put("id", "debug-wechat-task")
                put("title", "微信调试")
                put("url", link)
            })
        } else initial
        // 评论/互动包都靠 `task`（链接、评论号）。从包列表直接跑时没有任务，早退比崩掉好。
        val needsTask = runCatching {
            assets.open("${pack.id}.json").bufferedReader().readText().contains("{task.")
        }.getOrDefault(false)
        if (needsTask && "task" !in variables) {
            return run { status.text = "这条包需要一条任务（含链接）：请用下面的按钮跑，或在站点里选一条任务" }
        }
        // 声明了 needs:["qr"] 的包（微信视频号、容器路线）在跑之前把任务链接写成二维码进相册：
        // 容器里的 App 收不到系统深链，扫一扫是唯一能落到标准笔记页的入口。
        val qrUrl = if (pack.id == "wechat-task" || "qr" in pack.needs) {
            val url = ((variables["task"] as? JsonObject)?.get("url") as? JsonPrimitive)?.content
            if (url.isNullOrBlank()) {
                status.text = "这条任务缺少 task.url：请选用带链接的任务"
                return
            }
            url
        } else null
        val progress = Progress(PrefsProgressStore(applicationContext))
        val startedAt = android.os.SystemClock.uptimeMillis()
        Log.i(TAG, "RUN start ${pack.id} platform=$platform")
        // The virtual display gets no status bar: make it that much shorter, so apps lay out as on the main display.
        val metrics = windowManager.maximumWindowMetrics
        val statusBar = metrics.windowInsets.getInsets(WindowInsets.Type.statusBars()).top
        val background = inBackground.isChecked
        val instance = if (pack.id.endsWith("-clone") || runOnClone.isChecked) "clone" else "main"
        val app = applicationContext
        val dpi = resources.displayMetrics.densityDpi
        status.text = "运行中：${pack.id}"
        val ocr = "ocr" in pack.needs
        device.useOcr(ocr)
        worker.execute {
            val pictures = PictureLibrary(app)
            var qrHandle: String? = null
            try {
                if (qrUrl != null) {
                    qrHandle = pictures.saveImage(
                        QrPng.render(QrCode.encode(qrUrl)),
                        "wechat-task-${System.currentTimeMillis()}.png",
                    ).getOrThrow()
                }
                // No role and no shell server: start one over wireless debugging (it also gives the role back).
                if (background && !Background.hasRole(app) && Shell.server == null) AdbLauncher.start(app)
                // Neither role nor shell server: run on the main display rather than not at all.
                val display = if (!background) 0 else Background.display(app, metrics.bounds.width(), metrics.bounds.height() - statusBar, dpi) ?: 0
                val lines = mutableListOf<String>()
                if (background && display == 0) lines += "后台运行不可用（${AdbLauncher.problem ?: "没有授权，也没有 shell 服务"}），改在前台跑"
                // In the background the user may be typing: never take their keyboard away.
                val fast = ocr && display == 0 && device.useFastCores(true)
                if (ocr && !fast) lines += if (display != 0) "后台运行：OCR 只能用部分 CPU 核" else "未启用加速：OCR 只能用部分 CPU 核，会慢约 30%"
                device.display = display
                device.displayTop = statusBar
                // 与 Runner 共用同一个 SiteHttp：它刷新后的会话才是最新的，SiteProof 必须读那一份。
                val proof = if (dryRun?.isChecked == true) {
                    DryProof
                } else {
                    siteHttp?.let { site ->
                        SiteConfigStore(app).load()?.let { config ->
                            SiteProof(
                                device,
                                Client(config.base, config.domain, UrlConnectionTransport(), config.anonKey),
                                site,
                                progress,
                                platform,
                                site.current().userId,
                            )
                        }
                    }
                }
                // T-021：节奏参数按本机安装 UUID 派生（同一台机器稳定），随机序列仍每轮不同。
                val cadence = Cadence(CadenceParams(InstallId.of(this)), seed = System.nanoTime(), sleep = Thread::sleep)
                Log.i(TAG, "RUN begin ${pack.id} at ${startedAt}")
                traceFile(pack.id, truncate = true)
                val result = try {
                    val runVariables = variables + ("task" to JsonObject(
                        ((variables["task"] as? JsonObject)?.toMap() ?: emptyMap()) +
                            ("inst" to JsonPrimitive(instance)) + // task.inst controls launch; task.instance remains the progress label.
                            ("instance" to JsonPrimitive(when {
                                pack.id.endsWith("-container") -> "容器"
                                pack.id.endsWith("-clone") -> "分身"
                                else -> "本体"
                            })),
                    ))
                    Runner(device, http = siteHttp, proof = proof, progress = progress, instances = LauncherAppsCatalog(app), initial = runVariables, cadence = cadence, observer = object : RunObserver {
                        override fun onStep(trace: StepTrace) {
                            device.hideHint()
                            val line = timing(trace)
                            Log.i(TAG, "RUN step ${trace.index} ${trace.outcome} ${trace.findMs + trace.actMs + trace.settleMs + trace.checkMs}ms | $line")
                            traceFile(line)
                            runOnUiThread { lines += line; status.text = "运行中：${pack.id}\n" + lines.joinToString("\n") }
                        }

                        // The service's overlay strip: vivo drops toasts while this activity is in the background.
                        // A dialog on the virtual display can't be seen, let alone closed, by the user.
                        override fun onStuck(reason: String) {
                            device.showHint(
                                if (display != 0) "Phone Agent 后台任务卡住：$reason"
                                else "Phone Agent：$reason\n如果有弹窗，请手动关掉，关掉后会自动重试（最多等 20 秒）",
                            )
                        }
                    }).let { runner ->
                        try {
                            runner.run(pack)
                        } catch (e: Exception) {
                            Log.e(TAG, "RUN crashed ${pack.id}", e)
                            runOnUiThread { status.text = "运行出错：${e.message ?: e::class.simpleName}" }
                            return@execute
                        }
                    }
                } finally {
                    device.display = 0
                    if (Background.owns(display)) Background.release()
                    // Back to the user's keyboard whatever happened (a crash is covered on the next service start).
                    if (fast) device.useFastCores(false)
                }
                // A required app the user has open on the main display: it left the virtual one (wrong app), or the run
                // would not start it there (launch failed), as that would take it from the user.
                traceFile("END ${result.reason ?: "完成"}")
                val last = result.steps.lastOrNull()
                val inUse = device.foreground(0).takeIf { display != 0 && it in pack.requires }
                    ?.let { runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(it, 0)) }.getOrDefault(it) }
                val reason = result.reason?.let {
                    when {
                        inUse != null && last?.outcome == Outcome.WRONG_APP -> "$it（$inUse 在主屏打开了，后台任务没法再操作它）"
                        inUse != null && last?.outcome == Outcome.ACTION_FAILED && last.action == "launch" -> "$it（$inUse 正在主屏使用，后台任务不会把它拉走；离开它后再试）"
                        else -> it
                    }
                }
                val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
                Log.i(TAG, "RUN end ${pack.id} ${reason ?: "完成"} total=${tookMs}ms")
                device.hideHint()
                // The target app hides this screen, so say why it stopped over it, on the service's overlay
                // strip: vivo drops toasts from a background app. It goes away by itself.
                reason?.let {
                    device.showHint("Phone Agent 已停止：$it")
                    Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                }
                runOnUiThread { status.text = (reason ?: "完成") + "\n" + lines.joinToString("\n") }
            } catch (e: Exception) {
                Log.e(TAG, "RUN failed ${pack.id}", e)
                runOnUiThread { status.text = "运行出错：${e.message ?: e::class.simpleName}" }
            } finally {
                qrHandle?.let { handle ->
                    if (!pictures.deleteImage(handle)) {
                        Log.w(TAG, "临时二维码删除失败")
                        runOnUiThread { status.append("\n临时二维码删除失败，请在相册中手动删除") }
                    }
                }
            }
        }
    }

    private companion object {
        // The process's, not this activity's: the system destroys a background activity when memory
        // runs low (it did mid-run on 2026-10-26), and the run must go on to its end and restore the keyboard.
        val worker = Executors.newSingleThreadExecutor()
        const val TAG = "PhoneAgent"
        const val STOP_HINT_MS = 6_000L
        const val RESET_SETTLE_MS = 1_500L
        const val DEFAULT_CONTAINER_CLONES = "0-小红书,1-小红书"
        val DEFAULT_CARRIER_SLOTS = listOf(
            "container|info.red.virtual|0-小红书",
            "container|info.red.virtual|1-小红书",
            "container|com.xmei.xiyoufs|0-小红书",
            "container|com.xmei.xiyoufs|1-小红书",
            "standalone|dkplugin.mnq.nmk|",
        ).joinToString("\n")
        const val WUKONG_PACKAGE = "info.red.virtual"
    }

    /**
     * 失败即时截图（只在 debug 构建调用）：把"出错那一刻"的画面存到 files/debug-fails/。
     * 只在本机排查时用，不上传、不进轨迹；目录只留最近 20 张。
     */
    private fun saveDebugShot(app: android.content.Context, device: dev.phoneagent.core.run.Device, trace: StepTrace) {
        val pixels = device.capture(0).screenshot ?: return
        val bmp = android.graphics.Bitmap.createBitmap(
            pixels.argb, pixels.width, pixels.height, android.graphics.Bitmap.Config.ARGB_8888,
        )
        val dir = java.io.File(app.filesDir, "debug-fails").apply { mkdirs() }
        val stamp = java.text.SimpleDateFormat("HHmmss", java.util.Locale.US).format(java.util.Date())
        val file = java.io.File(dir, "step%02d-%s-%s.png".format(trace.index, trace.outcome, stamp))
        java.io.FileOutputStream(file).use { out -> bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out) }
        bmp.recycle()
        Log.i(TAG, "debug shot saved: ${file.name}")
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(20)?.forEach { it.delete() }
    }
    private fun timing(it: StepTrace) =
        if (it.note != null) "第 ${it.index + 1} 步 ${it.action}：${it.note}"
        else "第 ${it.index + 1} 步 ${it.action}：找 ${it.findMs} / 动 ${it.actMs} / 等 ${it.settleMs} / 查 ${it.checkMs} ms，${it.outcome}"

    /** Every `*.json` asset, parsed and validated; a broken pack shows its problems instead of a button. */
    private fun loadPacks(): List<Triple<String, Pack?, List<String>>> =
        assets.list("").orEmpty().filter { it.endsWith(".json") }.map { name ->
            runCatching { Packs.parse(assets.open(name).bufferedReader().readText()) }.fold(
                onSuccess = { Triple(name, it, validate(it)) },
                onFailure = { Triple(name, null, listOf(it.message ?: "无法解析")) },
            )
        }
}
