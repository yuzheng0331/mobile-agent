package dev.phoneagent.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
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
import dev.phoneagent.core.run.DouyinTaskOutcome
import dev.phoneagent.core.run.DouyinTaskStatus
import dev.phoneagent.core.run.Http
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Proof
import dev.phoneagent.core.run.RoundResult
import dev.phoneagent.core.run.RunHistory
import dev.phoneagent.core.run.RunObserver
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.StepTrace
import dev.phoneagent.core.run.WechatTaskOutcome
import dev.phoneagent.core.run.carrierInstance
import dev.phoneagent.core.run.carrierRoundSummary
import dev.phoneagent.core.run.carrierSlotLabel
import dev.phoneagent.core.run.containerInstances
import dev.phoneagent.core.run.containerRoundSummary
import dev.phoneagent.core.run.douyinBatchSummary
import dev.phoneagent.core.run.hasDouyinAction
import dev.phoneagent.core.run.parseCarrierSlots
import dev.phoneagent.core.run.parseContainerClones
import dev.phoneagent.core.run.progressMatrix
import dev.phoneagent.core.run.roundPlan
import dev.phoneagent.core.run.roundSummary
import dev.phoneagent.core.run.runRound
import dev.phoneagent.core.run.uploadedProgressEntries
import dev.phoneagent.core.run.wechatBatchSummary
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
    private val douyinCommentsPerAccount get() = commentAccounts.getInt("douyinCommentsPerAccount", 1).coerceAtLeast(1)
    private val skipXhs get() = commentAccounts.getBoolean("skipXhs", false)
    private val useContainerXhs get() = commentAccounts.getBoolean("useContainerXhs", false)
    private val containerClonesRaw get() = commentAccounts.getString("containerClones", DEFAULT_CONTAINER_CLONES).orEmpty()
    private val carrierSlotsRaw get() = commentAccounts.getString("carrierSlots", DEFAULT_CARRIER_SLOTS).orEmpty()
    private val wechatOnClone get() = commentAccounts.getBoolean("wechatOnClone", false)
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
            setOnCheckedChangeListener { _, on ->
                Background.want(context, on)
                // 2026-12-20：新用户配好对（shell 模式）后一勾「后台运行」，就顺手把 role 拿到，
                // 不用等下次 shell 重连或重启。
                if (on && !Background.hasRole(context) && Shell.server != null) {
                    Thread {
                        Background.restoreRole(context)
                        handler.post { refresh() }
                    }.start()
                }
            }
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
                angelPrimary += this
                setOnClickListener { login(accountInput.text.toString(), passwordInput.text.toString()) }
            })
            addView(loginStatus)
            addView(TextView(context).apply {
                text = "—— 任务参数 ——"
                angelSections += this
                textSize = 14f
            })
            addView(TextView(context).apply { text = "每个抖音号发几条评论" })
            addView(EditText(context).apply {
                hint = "每个号发几条评论"
                contentDescription = "每个号发几条评论"
                setSingleLine(true)
                inputType = InputType.TYPE_CLASS_NUMBER
                setText(douyinCommentsPerAccount.toString())
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        val value = s?.toString()?.trim()?.toIntOrNull()?.takeIf { it > 0 } ?: 1
                        commentAccounts.edit().putInt("douyinCommentsPerAccount", value).apply()
                    }
                    override fun afterTextChanged(s: Editable?) {}
                })
            })
            listOf("xhs" to "小红书").forEach { (platform, name) ->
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
            addView(TextView(context).apply {
                text = "—— 运行选项 ——"
                angelSections += this
                textSize = 14f
            })
            addView(inBackground)
            addView(CheckBox(context).apply {
                text = "小红书加跑系统分身"
                isChecked = commentAccounts.getBoolean("runOnClone", false)
                setOnCheckedChangeListener { _, on ->
                    commentAccounts.edit().putBoolean("runOnClone", on).apply()
                }
                runOnClone = this
            })
        addView(CheckBox(context).apply {
            text = "测试模式（不写网站：不上传、不提交）"
            val prefs = context.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE)
            isChecked = prefs.getBoolean("dryRun", true)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("dryRun", checked).apply() }
            dryRun = this
        })
            addView(CheckBox(context).apply {
                text = "我用自己的应用分身管小红书（手动跑小红书）"
                isChecked = skipXhs
                setOnCheckedChangeListener { _, on ->
                    commentAccounts.edit().putBoolean("skipXhs", on).apply()
                    refreshPacks()
                    status.text = if (on) "小红书任务已跳过（你用自己的分身管）" else ""
                }
            })
            addView(TextView(context).apply {
                text = "—— 任务 ——"
                angelSections += this
                textSize = 14f
            })
            addView(Button(context).apply {
                text = "跑所有小红书任务（逐条）"
                setOnClickListener {
                    Log.i(TAG, "run all xhs tasks clicked")
                    runAllXhsTasks()
                }
            })
            addView(Button(context).apply {
                text = "跑所有抖音任务（逐条）"
                setOnClickListener {
                    Log.i(TAG, "run all douyin tasks clicked")
                    runAllDouyinTasks()
                }
            })
            addView(Button(context).apply {
                text = "跑全部（除微信）"
                angelPrimary += this
                setOnClickListener {
                    Log.i(TAG, "run all except wechat clicked")
                    runAllExceptWechat()
                }
            })
            addView(Button(context).apply {
                text = "跑微信视频号任务（当前号）"
                setOnClickListener { runAllWechatTasks() }
            })
            addView(TextView(context).apply {
                text = "注意：小红书后台运行可能不稳定；微信自动化单号仍可能被检测，建议用小号。"
                angelNotes += this
                textSize = 14f
            })
            addView(status)
            addView(TextView(context).apply {
                text = "—— 查看 ——"
                angelSections += this
                textSize = 14f
            })
            addView(Button(context).apply {
                text = "最近的运行"
                setOnClickListener { showRecentRuns() }
            })
            addView(Button(context).apply {
                text = "完成情况（任务 × 号位）"
                setOnClickListener { showProgressMatrix() }
            })
            addView(TextView(context).apply {
                text = "—— 权限与辅助 ——"
                angelSections += this
                textSize = 14f
            })
            addView(service)
            addView(Button(context).apply {
                text = "打开无障碍设置"
                setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            })
            // Once, for background runs without a computer: the code goes in through a notification (Pairing).
            addView(Button(context).apply {
                text = "授予悬浮窗权限（悬浮停止窗 / 后台启动豆包）"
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
                text = "微信启用加速（在输入法列表里打开 Phone Agent 加速）"
                setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            })
        }
        refreshPacks()
        column.addView(TextView(this).apply {
            text = "—— 开发调试入口 ——"
            angelSections += this
            textSize = 14f
        })
        column.addView(android.view.View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2)
            setBackgroundColor(0xFFCCCCCC.toInt())
        })
        column.addView(packColumn)
        setContentView(ScrollView(this).apply { addView(column) }.also { applyAngelTheme(it, column) })
        restoreSession()
    }

    // ---- 「天使」主题（UI-angel-theme）：只管样式，不碰文案、控件顺序、监听与 pref 读写 ----

    /** 主按钮（渐变突出）、分区标题、注意提示：在 onCreate 里登记，其余控件按类型套样式。 */
    private val angelPrimary = mutableSetOf<View>()
    private val angelSections = mutableSetOf<View>()
    private val angelNotes = mutableSetOf<View>()

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun spPx(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    /**
     * 把 column 的直接子控件按分区标题分组装进圆角卡片（顺序不变：第一组是登录区，之后每个标题起一张卡），
     * 再递归给每个控件套样式。后来动态加进来的控件（refreshPacks 重建的包按钮）由 hierarchy 监听补上样式。
     */
    private fun applyAngelTheme(scroll: ScrollView, column: LinearLayout) {
        scroll.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        scroll.setEdgeEffectColor(getColor(R.color.angel_pink))
        // targetSdk 35 强制 edge-to-edge：内容让开状态栏 / 导航栏 / 输入法。
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            val ime = insets.getInsets(WindowInsets.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            insets
        }
        column.setPadding(dp(14), dp(16), dp(14), dp(28))
        val children = (0 until column.childCount).map(column::getChildAt)
        column.removeAllViews()
        var card: LinearLayout? = null
        for (child in children) {
            if (card == null || child in angelSections) {
                card = angelCard(hero = card == null)
                column.addView(card)
            }
            card.addView(child)
        }
        styleTree(column)
    }

    private fun angelCard(hero: Boolean): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(if (hero) R.drawable.angel_card_hero_bg else R.drawable.angel_card_bg)
        setPadding(dp(16), if (hero) dp(54) else dp(14), dp(16), dp(18))
        elevation = dp(3).toFloat()
        outlineAmbientShadowColor = getColor(R.color.angel_shadow)
        outlineSpotShadowColor = getColor(R.color.angel_shadow)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { bottomMargin = dp(16) }
    }

    private fun styleTree(view: View) {
        when (view) {
            is EditText -> styleInput(view)
            is CheckBox -> styleCheck(view)
            is Button -> styleButton(view, primary = view in angelPrimary)
            is TextView -> when (view) {
                in angelSections -> styleSection(view)
                in angelNotes -> styleNote(view)
                else -> styleBody(view)
            }
            is ViewGroup -> {
                for (i in 0 until view.childCount) styleTree(view.getChildAt(i))
                view.setOnHierarchyChangeListener(object : ViewGroup.OnHierarchyChangeListener {
                    override fun onChildViewAdded(parent: View?, child: View?) { child?.let(::styleTree) }
                    override fun onChildViewRemoved(parent: View?, child: View?) {}
                })
            }
            else -> styleDivider(view)
        }
    }

    private fun setMargins(view: View, top: Int, bottom: Int = 0, width: Int = LinearLayout.LayoutParams.MATCH_PARENT) {
        val lp = view.layoutParams as? LinearLayout.LayoutParams
            ?: LinearLayout.LayoutParams(width, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.width = width
        lp.topMargin = dp(top)
        lp.bottomMargin = dp(bottom)
        view.layoutParams = lp
    }

    private fun atLeast(view: TextView, sp: Float) {
        if (view.textSize < spPx(sp)) view.textSize = sp
    }

    private fun enabledColors(enabled: Int): ColorStateList = ColorStateList(
        arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
        intArrayOf(getColor(R.color.angel_disabled_text), enabled),
    )

    private fun styleSection(view: TextView) {
        view.setBackgroundResource(R.drawable.angel_section_bg)
        view.setTextColor(getColor(R.color.angel_purple_deep))
        view.textSize = 15f
        view.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        view.letterSpacing = 0.04f
        view.gravity = Gravity.CENTER
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_angel_star, 0, R.drawable.ic_angel_heart, 0)
        view.compoundDrawablePadding = dp(8)
        view.setPadding(dp(16), dp(7), dp(16), dp(7))
        setMargins(view, top = 0, bottom = 6, width = LinearLayout.LayoutParams.WRAP_CONTENT)
        (view.layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER_HORIZONTAL
    }

    private fun styleNote(view: TextView) {
        view.setBackgroundResource(R.drawable.angel_note_bg)
        view.setTextColor(getColor(R.color.angel_note_text))
        atLeast(view, 14f)
        view.setLineSpacing(dp(2).toFloat(), 1f)
        view.setPadding(dp(18), dp(10), dp(12), dp(10))
        setMargins(view, top = 12, bottom = 4)
    }

    private fun styleBody(view: TextView) {
        view.setTextColor(getColor(R.color.angel_ink))
        atLeast(view, 14f)
        view.setLineSpacing(dp(2).toFloat(), 1f)
        // 状态类文字（登录状态 / 运行结果 / 无障碍状态）放进浅紫底块，其它说明文字保持素净。
        if (view === status || view === loginStatus || view === service) {
            view.setBackgroundResource(R.drawable.angel_status_bg)
            view.setTextColor(getColor(R.color.angel_purple_deep))
            view.setPadding(dp(12), dp(8), dp(12), dp(8))
            setMargins(view, top = 10, bottom = 2)
        } else {
            setMargins(view, top = 10)
        }
    }

    private fun styleInput(view: EditText) {
        view.setBackgroundResource(R.drawable.angel_input_bg)
        view.setTextColor(getColor(R.color.angel_ink))
        view.setHintTextColor(getColor(R.color.angel_hint))
        view.highlightColor = getColor(R.color.angel_pink_soft)
        atLeast(view, 15f)
        view.minHeight = dp(48)
        view.setPadding(dp(14), dp(10), dp(14), dp(10))
        setMargins(view, top = 6, bottom = 2)
    }

    private fun styleCheck(view: CheckBox) {
        view.setTextColor(enabledColors(getColor(R.color.angel_ink)))
        view.buttonTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(getColor(R.color.angel_pink_deep), getColor(R.color.angel_lavender_deep)),
        )
        atLeast(view, 15f)
        view.minHeight = dp(44)
        view.setPadding(dp(6), dp(4), 0, dp(4))
        setMargins(view, top = 2)
    }

    private fun styleButton(view: Button, primary: Boolean) {
        view.stateListAnimator = null
        view.isAllCaps = false
        view.minHeight = dp(if (primary) 52 else 46)
        view.minimumHeight = dp(if (primary) 52 else 46)
        view.setPadding(dp(16), dp(8), dp(16), dp(8))
        if (primary) {
            view.setBackgroundResource(R.drawable.angel_btn_primary)
            view.setTextColor(enabledColors(android.graphics.Color.WHITE))
            view.textSize = 16f
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            view.letterSpacing = 0.06f
            view.elevation = dp(4).toFloat()
            view.outlineAmbientShadowColor = getColor(R.color.angel_pink_deep)
            view.outlineSpotShadowColor = getColor(R.color.angel_pink_deep)
            setMargins(view, top = 12, bottom = 4)
        } else {
            view.setBackgroundResource(R.drawable.angel_btn_secondary)
            view.setTextColor(enabledColors(getColor(R.color.angel_purple_deep)))
            atLeast(view, 15f)
            view.elevation = 0f
            setMargins(view, top = 8)
        }
    }

    private fun styleDivider(view: View) {
        view.setBackgroundResource(R.drawable.angel_divider)
        val lp = view.layoutParams as? LinearLayout.LayoutParams
            ?: LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2))
        lp.height = dp(2)
        lp.topMargin = dp(8)
        lp.bottomMargin = dp(4)
        view.layoutParams = lp
    }

    /** A session saved by an earlier login, restored so a restart doesn't require logging in again. */
    private fun restoreSession() {
        val config = SiteConfigStore(this).load() ?: return
        val session = PrefsSessionStore(this).load() ?: return
        val client = Client(config.base, config.domain, UrlConnectionTransport(), config.anonKey)
        siteHttp = SiteHttp(client, session, PrefsSessionStore(this), UrlConnectionTransport())
        loginStatus.text = if (session.expiresAtMs <= System.currentTimeMillis())
            "会话已过期，请重新登录：${session.userId}" else "已登录：${session.userId}"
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
        // 2026-12-20：重启后 App 先起来、无障碍服务后连上——服务连上时也要刷新那行“无障碍服务：已开启”。
        AgentService.onStateChange = { runOnUiThread(::refresh) }
        refresh()
        retryRoleRestore()
    }

    override fun onPause() {
        Background.onChange = null
        AgentService.onStateChange = null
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

    // 2026-12-20：恢复流程里有无线调试连接（最长 15 秒），不能在主线程跑——
    // 否则 onResume 会被卡 >5 秒，系统判 ANR 直接杀进程。
    @Volatile private var roleRetryBusy = false

    private fun retryRoleRestore(attempt: Int = 0) {
        roleRetry?.let { handler.removeCallbacks(it) }
        roleRetry = null
        if (!Background.wanted(this) || !Background.lostRole(this)) return
        if (roleRetryBusy) return
        roleRetryBusy = true
        Thread {
            runCatching {
                // 没有 shell 服务就先把它拉起来：配过一次对之后密钥在 filesDir/adb，重连不需要用户操作。
                if (Shell.server == null) {
                    Log.i(TAG, "后台模式：先起 shell 服务（配对过就会自己连上）")
                    AdbLauncher.start(this)
                }
            }.onFailure { Log.i(TAG, "后台模式：起 shell 服务出错：$it") }
            val restored = runCatching { Background.restoreRole(this) }
                .onFailure { Log.i(TAG, "后台模式：恢复授权出错：$it") }
                .getOrDefault(false)
            roleRetryBusy = false
            if (restored) {
                Log.i(TAG, "后台模式：授权已自动恢复")
                handler.post { refresh() }
                return@Thread
            }
            if (attempt >= 10) {
                Log.i(TAG, "后台模式：自动恢复放弃（试了 $attempt 次），等用户配对无线调试")
                return@Thread
            }
            handler.post {
                if (!Background.wanted(this) || !Background.lostRole(this)) return@post
                val next = Runnable { retryRoleRestore(attempt + 1) }
                roleRetry = next
                handler.postDelayed(next, 30_000)
            }
        }.start()
    }

    private fun refresh() {
        service.text = if (AgentService.instance != null) "无障碍服务：已开启" else "无障碍服务：未开启"
        inBackground.text = "后台运行（在虚拟屏上跑，你可以照常用手机）" + when {
            Background.hasRole(this) -> ""
            Shell.server != null -> "：shell 模式"
            Background.lostRole(this) -> "：授权没了，连着 Wi-Fi 跑一次后台任务就会恢复"
            else -> "：未授权，先配对无线调试"
        } + "\n后台跑微信：先把 微信 → 我 → 设置 → 通用(界面与显示） → 深色模式 选「普通模式」"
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

    /** T-071 完成情况矩阵：读站点全部任务 + 本地进度，渲染后显示到状态栏并写 `files/progress-report.txt`。 */
    private fun showProgressMatrix() {
        val slots = parseCarrierSlots(carrierSlotsRaw)
        val app = applicationContext
        val reportFile = java.io.File(app.filesDir, "progress-report.txt")
        val site = siteHttp
        val config = SiteConfigStore(this).load()
        if (site == null || config == null) {
            val entries = uploadedProgressEntries(Progress(PrefsProgressStore(app)).snapshot())
            val report = progressMatrix(emptyList(), entries, slots)
            runCatching { reportFile.writeText(report) }
                .onFailure { Log.w(TAG, "write progress-report.txt failed: ${it.message}") }
            status.text = "未登录，仅按本地进度统计：\n$report"
            return
        }
        status.text = "统计完成情况中…"
        worker.execute {
            val fetched = fetchSiteTaskList(site, config)
            val tasks = fetched.getOrNull().orEmpty().map { it.id to it.name }
            val entries = uploadedProgressEntries(Progress(PrefsProgressStore(app)).snapshot())
            val report = progressMatrix(tasks, entries, slots)
            runCatching { reportFile.writeText(report) }
                .onFailure { Log.w(TAG, "write progress-report.txt failed: ${it.message}") }
            val display = if (fetched.isFailure) {
                val error = fetched.exceptionOrNull()?.message ?: "未知"
                "取站点任务失败（$error），仅按本地进度统计：\n$report"
            } else {
                report
            }
            runOnUiThread { status.text = display }
        }
    }


    /** 跑微信扫码包：不取网站任务，直接用相册里最新一张（调试用，真流程要先把二维码写进相册）。 */

    private val wechatAccountPrefs by lazy { getSharedPreferences("wechat_account", MODE_PRIVATE) }

    /** 跑微信切号包：目标账号来自上面那个输入框（微信号，面板里唯一）。 */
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

    
    private fun runWechatTask() = runAllWechatTasks()

    /**
     * T-076 跑所有微信视频号任务：
     * - 按 `commentAccounts/wechatOnClone` 决定实例列表 `["main"]` 或 `["main", "clone"]`（本体在前）；
     * - 每个实例跑一遍 `wechat-task`（内含切号+视频号关注+二维码试三格），单实例失败不中断；
     * - 实例之间回桌面并 `force-stop` 微信，与小红书轮一致；
     * - 每次写入相册的二维码在 `executePackOnce` 的 `finally` 里清理（成功/失败/取消都删，删失败只记日志）。
     */
    private fun runAllWechatTasks() {
        val device = AgentService.instance ?: return run { status.text = "请先开启无障碍服务" }
        val site = siteHttp
        val config = SiteConfigStore(this).load()
        val manualLink = ""
        if ((site == null || config == null) && manualLink.isEmpty()) {
            status.text = if (site == null) "未登录，没法跑网站任务" else "未配置站点"
            return
        }
        val includeClone = wechatOnClone
        val ctx = buildRoundContext(device)
        status.text = "取微信视频号任务列表中…"
        worker.execute {
            val tasks: List<Task> = if (site != null && config != null) {
                val fetched = fetchSiteTaskList(site, config)
                if (fetched.isFailure) {
                    // 取任务失败（token 过期、断网等）但填了手动链接：退回手动链接继续跑，不中止
                    val error = fetched.exceptionOrNull()?.message ?: "未知"
                    if (manualLink.isEmpty()) {
                        runOnUiThread { status.text = "取任务失败：$error" }
                        return@execute
                    }
                    runOnUiThread { status.text = "取任务失败：$error —— 改用手动链接继续" }
                }
                val active = fetched.getOrNull().orEmpty().filter {
                    it.status == "active" && it.platform == "微信" && !it.name.contains("扫码") && it.linkUrl.orEmpty().contains("http")
                }
                if (active.isNotEmpty()) {
                    active
                } else if (manualLink.isNotEmpty()) {
                    listOf(
                        Task(
                            id = "debug-wechat-task",
                            name = "微信视频号调试",
                            platform = "微信",
                            points = 0,
                            status = "active",
                            linkType = "video",
                            linkUrl = manualLink,
                            deadline = null,
                        ),
                    )
                } else {
                    emptyList()
                }
            } else {
                listOf(
                    Task(
                        id = "debug-wechat-task",
                        name = "微信视频号调试",
                        platform = "微信",
                        points = 0,
                        status = "active",
                        linkType = "video",
                        linkUrl = manualLink,
                        deadline = null,
                    ),
                )
            }
            if (tasks.isEmpty()) {
                runOnUiThread { status.text = "没有可跑的微信视频号任务" }
                return@execute
            }
            val pack = loadPackAsset("wechat-task")
            if (pack == null) {
                runOnUiThread { status.text = "wechat-task 包加载失败" }
                return@execute
            }

            val outcomes = mutableListOf<WechatTaskOutcome>()
            val startedAt = android.os.SystemClock.uptimeMillis()
            Log.i(TAG, "ALL_WECHAT start count=${tasks.size} includeClone=$includeClone")
            traceFile("wechat-all-tasks count=${tasks.size} includeClone=$includeClone", truncate = true)

            val (_, stopped) = withStopOverlay(ctx.app, "微信(${tasks.size})") { hint ->
                for ((idx, task) in tasks.withIndex()) {
                    if (stopRequested) break
                    val displayName = task.name.trim().ifBlank { task.id }
                    val prefix = "[${idx + 1}/${tasks.size}] ${shortTaskName(task)} "
                    Log.i(TAG, "ALL_WECHAT task ${idx + 1}/${tasks.size} id=${task.id} name=${task.name}")
                    traceFile("TASK ${idx + 1}/${tasks.size} ${task.id}")

                    if (task.linkUrl.isNullOrBlank()) {
                        Log.i(TAG, "ALL_WECHAT fail task=${task.id} reason=缺少任务链接")
                        traceFile("FAIL 缺少任务链接")
                        outcomes += WechatTaskOutcome(displayName, "", listOf("缺少任务链接"))
                        continue
                    }

                    if (site != null && site.current().expiresAtMs <= System.currentTimeMillis() + 600_000L) {
                        runCatching { site.refreshNow() }
                    }

                    val outcome = runCatching {
                        runWechatFor(
                            task = task,
                            pack = pack,
                            includeClone = includeClone,
                            ctx = ctx,
                            truncateTrace = false,
                            titlePrefix = prefix,
                            extraHeaderLine = if (idx == 0) hint else null,
                            firstTask = idx == 0,
                        )
                    }
                    if (stopRequested) break
                    outcome.onSuccess { res ->
                        outcomes += WechatTaskOutcome(displayName, res.summary, res.failureLines)
                    }.onFailure { e ->
                        val msg = e.message ?: e::class.simpleName ?: "运行出错"
                        Log.e(TAG, "ALL_WECHAT task crashed task=${task.id}", e)
                        traceFile("FAIL ${task.id} $msg")
                        outcomes += WechatTaskOutcome(displayName, "", listOf(msg))
                    }
                }
            }

            val summary = wechatBatchSummary(outcomes, includeClone)
            val failedCount = outcomes.count { !it.ok }
            val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
            Log.i(TAG, "ALL_WECHAT end tasks=${outcomes.size}/${tasks.size} failed=$failedCount total=${tookMs}ms stopped=$stopped")
            traceFile(if (stopped) "END 已手动停止 tasks=${outcomes.size}/${tasks.size}" else "END tasks=${outcomes.size} failed=$failedCount")
            device.hideHint()
            if (stopped) {
                device.showHint("Phone Agent 已手动停止")
                Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                runOnUiThread {
                    status.text = if (outcomes.isEmpty()) "已手动停止" else "已手动停止\n$summary"
                }
            } else {
                if (failedCount > 0) {
                    device.showHint("Phone Agent 微信视频号任务有 $failedCount 条失败，请查看状态栏")
                    Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                }
                runOnUiThread { status.text = summary }
            }
        }
    }

    /** 对单条微信视频号任务按 `roundPlan(includeClone)`（本体在前）逐实例执行 `wechat-task`，实例间回桌面并 force-stop 微信。 */
    private fun runWechatFor(
        task: Task,
        pack: Pack,
        includeClone: Boolean,
        ctx: RoundContext,
        truncateTrace: Boolean = true,
        titlePrefix: String = "",
        extraHeaderLine: String? = null,
        firstTask: Boolean = false,
    ): MainRoundOutcome {
        val device = ctx.device
        val app = ctx.app
        val plan = roundPlan(includeClone)
        val baseVars = taskVariables(task, parseQuota(task.name)) + ("firstRun" to JsonPrimitive(firstTask))
        val progress = Progress(PrefsProgressStore(app))
        val proof = buildProof(ctx.isDryRun, device, progress, "微信", app)
        val cadence = Cadence(CadenceParams(InstallId.of(app)), seed = System.nanoTime(), sleep = Thread::sleep)
        val ocr = "ocr" in pack.needs
        if (firstTask && !ctx.background) {
            // 单号包：整批任务只在第一条前把微信带到前台一次（避免每条都弹分身选择器）；后台模式在 executePackOnce 设好虚拟屏后再拉
            runCatching { device.launch("com.tencent.mm") }
            device.awaitSettle(900)
            // vivo 有系统分身时会弹「选择要使用的应用」：点本体「微信」
            runCatching {
                val fr = device.capture()
                if (fr.packageName?.contains("intentresolver") == true) {
                    val node = fr.tree?.walk()?.firstOrNull { it.text == "微信" }
                    if (node != null) device.click(node)
                }
            }
            device.awaitSettle(1500)
            runCatching {
                val all = device.windowsOnAllDisplays
                val dump = if (all == null) "null" else (0 until all.size()).joinToString("; ") { i ->
                    val id = all.keyAt(i)
                    "d$id=" + device.windowSummary(id)
                }
                Log.i(TAG, "后台 launch 后窗口分布: 虚拟屏=$display $dump")
            }
        }
        device.useOcr(ocr)
        val startedAt = android.os.SystemClock.uptimeMillis()
        val lines = java.util.Collections.synchronizedList(mutableListOf<String>())
        if (extraHeaderLine != null) lines += extraHeaderLine
        Log.i(TAG, "WECHAT_ROUND start ${pack.id} task=${task.id} plan=$plan")
        traceFile(pack.id, truncate = truncateTrace)
        runOnUiThread {
            val head = "运行中：${titlePrefix}${pack.id}"
            status.text = if (extraHeaderLine != null) "$head\n$extraHeaderLine" else head
        }
        val roundResult = runRound(
            instances = plan,
            resetBetween = { resetBetweenInstances(device, pack.requires) },
            stop = { stopRequested },
        ) { inst ->
            val instLabel = if (inst == "clone") "分身" else "本体"
            val title = if (plan.size > 1) "运行中：${titlePrefix}${pack.id}（$instLabel）" else "运行中：${titlePrefix}${pack.id}"
            Log.i(TAG, "WECHAT_ROUND instance ${pack.id} inst=$inst")
            traceFile("INSTANCE $inst")
            if (plan.size > 1) {
                lines += "—— $instLabel ——"
                val snapshot = synchronized(lines) { lines.joinToString("\n") }
                runOnUiThread { status.text = "$title\n$snapshot" }
            }
            executePackOnce(
                pack = pack,
                variables = baseVars,
                instance = inst,
                device = device,
                progress = progress,
                proof = proof,
                cadence = cadence,
                background = ctx.background,
                ocr = ocr,
                width = ctx.width,
                height = ctx.height,
                statusBar = ctx.statusBar,
                dpi = ctx.dpi,
                app = app,
                lines = lines,
                runningTitle = title,
            )
        }
        val summary = roundSummary(progress, task.id, "微信")
        val failureLines = roundResult.failures.map { failure ->
            val label = if (failure.instance == "clone") "分身" else "本体"
            "$label 失败：${failure.error}"
        }
        val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
        Log.i(TAG, "WECHAT_ROUND end ${pack.id} $summary failures=${roundResult.failures.size} total=${tookMs}ms")
        // 微信不 force-stop：下轮本体直接用活着的微信（冷启动会弹系统分身选择器）
        traceFile(if (stopRequested) "END 已手动停止（$summary）" else "END $summary")
        device.hideHint()
        val header = (listOf(summary) + failureLines).joinToString("\n")
        val body = synchronized(lines) { lines.joinToString("\n") }
        return MainRoundOutcome(roundResult, summary, failureLines, header, body)
    }

    private data class FetchedSiteTask(
        val error: String?,
        val task: Task?,
        val pack: Pack?,
        val resolvedAppUrl: String?,
        val skippedWechat: Int,
        val skippedXhs: Int,
    )

    private data class RoundContext(
        val device: AgentService,
        val background: Boolean,
        val isDryRun: Boolean,
        val commentAccount: String,
        val width: Int,
        val height: Int,
        val statusBar: Int,
        val dpi: Int,
        val app: android.content.Context,
    )

    private data class MainRoundOutcome(
        val roundResult: RoundResult,
        val summary: String,
        val failureLines: List<String>,
        val header: String,
        val body: String,
    )

    private data class CarrierRoundOutcome(
        val roundResult: RoundResult,
        val summary: String,
        val body: String,
    )

    private fun buildRoundContext(device: AgentService): RoundContext {
        val metrics = windowManager.maximumWindowMetrics
        val statusBar = metrics.windowInsets.getInsets(WindowInsets.Type.statusBars()).top
        return RoundContext(
            device = device,
            background = inBackground.isChecked,
            isDryRun = dryRun?.isChecked == true,
            commentAccount = commentAccounts.getString("commentAccount.xhs", "") ?: "",
            width = metrics.bounds.width(),
            height = metrics.bounds.height() - statusBar,
            statusBar = statusBar,
            dpi = resources.displayMetrics.densityDpi,
            app = applicationContext,
        )
    }

    private fun loadPackAsset(packId: String): Pack? =
        runCatching { Packs.parse(assets.open("$packId.json").bufferedReader().readText()) }.getOrNull()

    private fun resolveXhsAppUrl(task: Task): String? =
        if (task.platform == "小红书" && task.linkUrl?.contains("xhslink") == true) {
            runCatching {
                val url = task.linkUrl?.let { Regex("""https?://xhslink\.(?:cn|com)/o/[A-Za-z0-9]+""").find(it)?.value }
                XhsShortLink.noteId(url?.let { UrlConnectionTransport().resolve(it) })?.let { "xhsdiscover://item/$it" }
            }.getOrNull()
        } else null

    private fun fetchSiteTaskList(site: SiteHttp, config: SiteConfig): Result<List<Task>> {
        val client = Client(config.base, config.domain, UrlConnectionTransport(), config.anonKey)
        // A token from yesterday would 401; refresh first when it has expired, and once more if the call fails.
        if (site.current().expiresAtMs <= System.currentTimeMillis()) site.refreshNow()
        var fetched = client.tasks(site.current())
        if (fetched.isFailure && site.refreshNow()) fetched = client.tasks(site.current())
        return fetched
    }

    private fun fetchSiteTask(site: SiteHttp, config: SiteConfig, packId: String): FetchedSiteTask {
        val fetched = fetchSiteTaskList(site, config)
        // 微信任务允许缺链接进入入口校验，明确提示 task.url 缺失。
        val wantPlatform = when {
            packId == "wechat-task" -> "微信"
            packId.startsWith("xhs") -> "小红书"
            else -> "抖音"
        }
        val skippedWechat = if (packId == "wechat-task") 0 else fetched.getOrNull().orEmpty().count {
            it.status == "active" && it.platform == "微信" && !it.name.contains("扫码") && it.linkUrl.orEmpty().contains("http")
        }
        val skippedXhs = if (!skipXhs) 0 else fetched.getOrNull().orEmpty().count {
            it.status == "active" && it.platform == "小红书"
        }
        val task = fetched.getOrNull()?.firstOrNull {
            it.status == "active" && it.platform == wantPlatform && (packId == "wechat-task" || !it.linkUrl.isNullOrBlank()) &&
                (!skipXhs || it.platform != "小红书") &&
                (packId == "wechat-task" || it.platform != "微信") &&
                // 评论包只挑真有评论要求的任务（名字里有「评」），否则会把点赞任务当评论任务跑
                (!packId.endsWith("-comment") || it.name.contains("评"))
        }
        val pack = task?.let { loadPackAsset(packId) }
        val resolvedAppUrl = task?.let(::resolveXhsAppUrl)
        val error = if (fetched.isFailure) fetched.exceptionOrNull()?.message ?: "未知" else null
        return FetchedSiteTask(error, task, pack, resolvedAppUrl, skippedWechat, skippedXhs)
    }

    private fun runSiteTask(packId: String = "douyin-task") {
        val site = siteHttp ?: return run { status.text = "未登录，没法跑网站任务" }
        val config = SiteConfigStore(this).load() ?: return run { status.text = "未配置站点" }
        val commentAccount = if (packId.startsWith("xhs")) commentAccounts.getString("commentAccount.xhs", "") else ""
        val commentsPerAccount = douyinCommentsPerAccount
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
                        taskVariables(
                            fetched.task,
                            parseQuota(fetched.task.name),
                            resolvedAppUrl = fetched.resolvedAppUrl,
                            commentAccount = commentAccount,
                            commentsPerAccount = commentsPerAccount,
                        ),
                        platform = fetched.task.platform,
                    )
                }
                if (fetched.skippedWechat > 0) status.append("\n微信任务暂时短路，跳过 ${fetched.skippedWechat} 条")
                if (fetched.skippedXhs > 0) status.append("\n小红书任务已跳过 ${fetched.skippedXhs} 条（使用自己的应用分身）")
            }
        }
    }

    private fun stopOverlayFor(app: android.content.Context): StopOverlay =
        synchronized(this@MainActivity.javaClass) {
            stopOverlay ?: StopOverlay(app).also { stopOverlay = it }
        }

    /**
     * T-072 统一管理一轮任务的悬浮停止窗生命周期与 [stopRequested] 复位：
     * - 开始时复位 [stopRequested] 并尝试显示悬浮停止窗；无权限时不弹窗，只在状态栏提示；
     * - 结束时（成功 / 失败 / 被取消 / 异常）一律隐藏悬浮窗并复位 [stopRequested]；
     * - 返回 `(结果, 本轮是否被手动停止)`。
     */
    private inline fun <T> withStopOverlay(
        app: android.content.Context,
        taskLabel: String? = null,
        block: (noOverlayHint: String?) -> T,
    ): Pair<T, Boolean> {
        stopRequested = false
        val overlay = stopOverlayFor(app)
        val shown = overlay.show(taskLabel) {
            stopRequested = true
            Log.i(TAG, "manual stop requested via overlay")
        }
        val hint = if (shown) null else "悬浮停止窗：授予悬浮窗权限后可用"
        if (hint != null) {
            runOnUiThread { status.text = hint }
        }
        return try {
            val value = block(hint)
            value to stopRequested
        } finally {
            overlay.hide()
            stopRequested = false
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
        val ctx = buildRoundContext(device)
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
            val (outcome, stopped) = withStopOverlay(ctx.app, shortTaskName(fetched.task)) { hint ->
                runMainFor(fetched.task, fetched.pack, fetched.resolvedAppUrl, includeClone, ctx, extraHeaderLine = hint)
            }
            if (stopped) {
                device.showHint("Phone Agent 已手动停止")
                Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                runOnUiThread { status.text = if (outcome.body.isEmpty()) "已手动停止" else "已手动停止\n${outcome.body}" }
            } else {
                if (outcome.failureLines.isNotEmpty()) {
                    device.showHint("Phone Agent ${outcome.summary}（${outcome.failureLines.joinToString("；")}）")
                    Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                }
                runOnUiThread { status.text = if (outcome.body.isEmpty()) outcome.header else "${outcome.header}\n${outcome.body}" }
            }
        }
    }

    /** 一键全跑（本体+系统分身 + 分身槽位）：在同一停止窗会话里串行执行，点一次「停」两段都停。 */
    private fun runMainAndCarrierRound() {
        val slots = parseCarrierSlots(carrierSlotsRaw)
        if (skipXhs && slots.isEmpty()) {
            status.text = "小红书任务已跳过，且未配置分身槽位"
            return
        }
        val site = siteHttp ?: return run { status.text = "未登录，没法跑网站任务" }
        val config = SiteConfigStore(this).load() ?: return run { status.text = "未配置站点" }
        val device = AgentService.instance ?: return run { status.text = "请先开启无障碍服务" }
        val includeClone = useOwnClone
        val ctx = buildRoundContext(device)
        status.text = "取任务中…"
        worker.execute {
            val fetchedMain = if (!skipXhs) fetchSiteTask(site, config, "xhs-task") else null
            val fetchedCarrier = if (slots.isNotEmpty()) fetchSiteTask(site, config, "xhs-carrier-task") else null
            val firstTask = fetchedMain?.task ?: fetchedCarrier?.task
            if (firstTask == null) {
                val err = fetchedMain?.error ?: fetchedCarrier?.error
                runOnUiThread {
                    status.text = if (err != null) "取任务失败：$err" else "没有可跑的网站任务"
                }
                return@execute
            }
            val sections = mutableListOf<String>()
            var hasFailure = false
            val (_, stopped) = withStopOverlay(ctx.app, shortTaskName(firstTask)) { hint ->
                var hintUsed = false
                if (fetchedMain?.task != null && fetchedMain.pack != null) {
                    val outcome = runMainFor(
                        fetchedMain.task,
                        fetchedMain.pack,
                        fetchedMain.resolvedAppUrl,
                        includeClone,
                        ctx,
                        extraHeaderLine = hint,
                    )
                    hintUsed = true
                    if (outcome.failureLines.isNotEmpty()) hasFailure = true
                    sections += if (outcome.body.isEmpty()) outcome.header else "${outcome.header}\n${outcome.body}"
                }
                if (!stopRequested && fetchedCarrier?.task != null && fetchedCarrier.pack != null && slots.isNotEmpty()) {
                    val outcome = runCarrierFor(
                        fetchedCarrier.task,
                        fetchedCarrier.pack,
                        fetchedCarrier.resolvedAppUrl,
                        slots,
                        ctx,
                        truncateTrace = !hintUsed,
                        extraHeaderLine = if (hintUsed) null else hint,
                    )
                    if (!outcome.roundResult.allOk) hasFailure = true
                    sections += if (outcome.body.isEmpty()) outcome.summary else "${outcome.summary}\n${outcome.body}"
                }
            }
            val joined = sections.joinToString("\n")
            if (stopped) {
                device.showHint("Phone Agent 已手动停止")
                Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                runOnUiThread { status.text = if (joined.isEmpty()) "已手动停止" else "已手动停止\n$joined" }
            } else {
                if (hasFailure) {
                    device.showHint("Phone Agent 本轮有失败项，请查看状态栏")
                    Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                }
                runOnUiThread { status.text = joined.ifEmpty { "完成" } }
            }
        }
    }

    /** 对单条小红书任务执行本体（+可选系统分身）一轮（原 `runXhsRound` 里 fetch 之后的主体）。 */
    private fun runMainFor(
        task: Task,
        pack: Pack,
        resolvedAppUrl: String?,
        includeClone: Boolean,
        ctx: RoundContext,
        truncateTrace: Boolean = true,
        titlePrefix: String = "",
        extraHeaderLine: String? = null,
    ): MainRoundOutcome {
        val device = ctx.device
        val app = ctx.app
        val plan = roundPlan(includeClone)
        val quota = parseQuota(task.name)
        Log.i(TAG, "carrier task name=${task.name} quota like=${quota.like} follow=${quota.follow} favorite=${quota.favorite}")
        val baseVars = taskVariables(task, quota, resolvedAppUrl = resolvedAppUrl, commentAccount = ctx.commentAccount)
        val progress = Progress(PrefsProgressStore(app))
        val proof = buildProof(ctx.isDryRun, device, progress, task.platform, app)
        val cadence = Cadence(CadenceParams(InstallId.of(app)), seed = System.nanoTime(), sleep = Thread::sleep)
        val ocr = "ocr" in pack.needs
        device.useOcr(ocr)
        val startedAt = android.os.SystemClock.uptimeMillis()
        val lines = java.util.Collections.synchronizedList(mutableListOf<String>())
        if (extraHeaderLine != null) lines += extraHeaderLine
        Log.i(TAG, "ROUND start ${pack.id} task=${task.id} plan=$plan")
        traceFile(pack.id, truncate = truncateTrace)
        runOnUiThread {
            val head = "运行中：${titlePrefix}${pack.id}"
            status.text = if (extraHeaderLine != null) "$head\n$extraHeaderLine" else head
        }
        val roundResult = runRound(
            instances = plan,
            resetBetween = { resetBetweenInstances(device, pack.requires) },
            stop = { stopRequested },
        ) { inst ->
            val instLabel = if (inst == "clone") "分身" else "本体"
            val title = if (plan.size > 1) "运行中：${titlePrefix}${pack.id}（$instLabel）" else "运行中：${titlePrefix}${pack.id}"
            Log.i(TAG, "ROUND instance ${pack.id} inst=$inst")
            traceFile("INSTANCE $inst")
            if (plan.size > 1) {
                lines += "—— $instLabel ——"
                val snapshot = synchronized(lines) { lines.joinToString("\n") }
                runOnUiThread { status.text = "$title\n$snapshot" }
            }
            executePackOnce(
                pack = pack,
                variables = baseVars,
                instance = inst,
                device = device,
                progress = progress,
                proof = proof,
                cadence = cadence,
                background = ctx.background,
                ocr = ocr,
                width = ctx.width,
                height = ctx.height,
                statusBar = ctx.statusBar,
                dpi = ctx.dpi,
                app = app,
                lines = lines,
                runningTitle = title,
            )
        }
        val summary = roundSummary(progress, task.id, task.platform)
        val failureLines = roundResult.failures.map { failure ->
            val label = if (failure.instance == "clone") "分身" else "本体"
            "$label 失败：${failure.error}"
        }
        val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
        Log.i(TAG, "ROUND end ${pack.id} $summary failures=${roundResult.failures.size} total=${tookMs}ms")
        if (!stopRequested) cleanupAfterRound(device, listOf("com.xingin.xhs"))
        traceFile(if (stopRequested) "END 已手动停止（$summary）" else "END $summary")
        device.hideHint()
        val header = (listOf(summary) + failureLines).joinToString("\n")
        val body = synchronized(lines) { lines.joinToString("\n") }
        return MainRoundOutcome(roundResult, summary, failureLines, header, body)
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
            val (roundResult, stopped) = withStopOverlay(app, shortTaskName(task)) { hint ->
                if (hint != null) lines += hint
                runOnUiThread {
                    status.text = if (hint != null) "运行中：${pack.id}\n$hint" else "运行中：${pack.id}"
                }
                runRound(
                    instances = instances,
                    resetBetween = { resetBetweenInstances(device, pack.requires) },
                    stop = { stopRequested },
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
            }
            val summary = containerRoundSummary(roundResult)
            val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
            Log.i(TAG, "CONTAINER_ROUND end ${pack.id} $summary failures=${roundResult.failures.size} total=${tookMs}ms")
            traceFile(if (stopped) "END 已手动停止（$summary）" else "END $summary")
            device.hideHint()
            val body = synchronized(lines) { lines.joinToString("\n") }
            if (stopped) {
                device.showHint("Phone Agent 已手动停止")
                Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                runOnUiThread { status.text = if (body.isEmpty()) "已手动停止" else "已手动停止\n$body" }
            } else {
                if (!roundResult.allOk) {
                    device.showHint("Phone Agent $summary")
                    Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                }
                runOnUiThread { status.text = if (body.isEmpty()) summary else "$summary\n$body" }
            }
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
        val ctx = buildRoundContext(device)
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
            val (outcome, stopped) = withStopOverlay(ctx.app, shortTaskName(fetched.task)) { hint ->
                runCarrierFor(fetched.task, fetched.pack, fetched.resolvedAppUrl, slots, ctx, extraHeaderLine = hint)
            }
            if (stopped) {
                device.showHint("Phone Agent 已手动停止")
                Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                runOnUiThread { status.text = if (outcome.body.isEmpty()) "已手动停止" else "已手动停止\n${outcome.body}" }
            } else {
                if (!outcome.roundResult.allOk) {
                    device.showHint("Phone Agent ${outcome.summary}")
                    Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                }
                runOnUiThread { status.text = if (outcome.body.isEmpty()) outcome.summary else "${outcome.summary}\n${outcome.body}" }
            }
        }
    }

    /** 对单条小红书任务按分身槽位逐个跑 `xhs-carrier-task`（原 `runCarrierRound` 里 fetch 之后的主体）。 */
    private fun runCarrierFor(
        task: Task,
        pack: Pack,
        resolvedAppUrl: String?,
        slots: List<CarrierSlot>,
        ctx: RoundContext,
        truncateTrace: Boolean = true,
        titlePrefix: String = "",
        extraHeaderLine: String? = null,
    ): CarrierRoundOutcome {
        val device = ctx.device
        val app = ctx.app
        val carrierQuota = parseQuota(task.name)
        device.debugLog("carrier quota name='${task.name}' follow=${carrierQuota.follow} like=${carrierQuota.like} favorite=${carrierQuota.favorite} unknown=${carrierQuota.unknown}")
        val baseVars = taskVariables(task, carrierQuota, resolvedAppUrl = resolvedAppUrl, commentAccount = ctx.commentAccount)
        val slotByInstance = LinkedHashMap<String, CarrierSlot>()
        for (slot in slots) {
            slotByInstance.putIfAbsent(carrierInstance(slot), slot)
        }
        val instances = slotByInstance.keys.toList()
        val resetPackages = (pack.requires + slotByInstance.values.map { it.pkg }).distinct()
        val progress = Progress(PrefsProgressStore(app))
        val proof = buildProof(ctx.isDryRun, device, progress, task.platform, app)
        val cadence = Cadence(CadenceParams(InstallId.of(app)), seed = System.nanoTime(), sleep = Thread::sleep)
        val ocr = "ocr" in pack.needs
        device.useOcr(ocr)
        val startedAt = android.os.SystemClock.uptimeMillis()
        val lines = java.util.Collections.synchronizedList(mutableListOf<String>())
        if (extraHeaderLine != null) lines += extraHeaderLine
        Log.i(TAG, "CARRIER_ROUND start ${pack.id} task=${task.id} instances=$instances")
        traceFile(pack.id, truncate = truncateTrace)
        runOnUiThread {
            val head = "运行中：${titlePrefix}${pack.id}"
            status.text = if (extraHeaderLine != null) "$head\n$extraHeaderLine" else head
        }
        val roundResult = runRound(
            instances = instances,
            resetBetween = { resetBetweenInstances(device, resetPackages) },
            stop = { stopRequested },
        ) { inst ->
            val slot = slotByInstance.getValue(inst)
            val label = carrierSlotLabel(slot)
            val title = if (instances.size > 1) "运行中：${titlePrefix}${pack.id}（$label）" else "运行中：${titlePrefix}${pack.id}"
            Log.i(TAG, "CARRIER_ROUND slot ${pack.id} label=$label inst=$inst")
            traceFile("INSTANCE $inst")
            if (instances.size > 1) {
                lines += "—— $label ——"
                val snapshot = synchronized(lines) { lines.joinToString("\n") }
                runOnUiThread { status.text = "$title\n$snapshot" }
            }
            val slotVars = baseVars + ("task" to JsonObject(
                ((baseVars["task"] as? JsonObject)?.toMap() ?: emptyMap()) +
                    ("carrierKind" to JsonPrimitive(slot.kind)) +
                    ("carrierPkg" to JsonPrimitive(slot.pkg)) +
                    ("carrierClone" to JsonPrimitive(slot.clone)) +
                    // 各容器首页的标志文字（backUntil 用）：只在首页出现、详情页没有的词
                    ("carrierHomeText" to JsonPrimitive(
                        when (slot.pkg) {
                            "info.red.virtual" -> "新增分身"
                            "com.xmei.xiyoufs" -> "本机应用"
                            "com.bly.dkplat" -> "做积分任务"
                            else -> ""
                        },
                    )),
            ))
            executePackOnce(
                pack = pack,
                variables = slotVars,
                instance = inst,
                device = device,
                progress = progress,
                proof = proof,
                cadence = cadence,
                background = ctx.background,
                ocr = ocr,
                width = ctx.width,
                height = ctx.height,
                statusBar = ctx.statusBar,
                dpi = ctx.dpi,
                app = app,
                lines = lines,
                runningTitle = title,
            )
        }
        val summary = carrierRoundSummary(roundResult)
        val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
        Log.i(TAG, "CARRIER_ROUND end ${pack.id} $summary failures=${roundResult.failures.size} total=${tookMs}ms")
        if (!stopRequested) cleanupAfterRound(device, pack.requires + slots.map { it.pkg })
        traceFile(if (stopRequested) "END 已手动停止（$summary）" else "END $summary")
        device.hideHint()
        val body = synchronized(lines) { lines.joinToString("\n") }
        return CarrierRoundOutcome(roundResult, summary, body)
    }

    /**
     * T-070 跑所有小红书任务（逐条）：拉取站点上全部 active 的小红书任务，在单线程 `worker` 上按顺序逐条跑两段
     *（第一段本体+系统分身 `xhs-task`，第二段分身槽位 `xhs-carrier-task`），单条失败不中断，全部结束后汇总。
     */
    private fun runAllXhsTasks() {
        if (skipXhs) {
            status.text = "小红书任务已跳过（使用自己的应用分身）"
            return
        }
        val site = siteHttp ?: return run { status.text = "未登录，没法跑网站任务" }
        val config = SiteConfigStore(this).load() ?: return run { status.text = "未配置站点" }
        val device = AgentService.instance ?: return run { status.text = "请先开启无障碍服务" }
        val includeClone = useOwnClone
        val slots = parseCarrierSlots(carrierSlotsRaw).filter { false }   // 发布版：砍掉槽位段
        val ctx = buildRoundContext(device)
        status.text = "取小红书任务列表中…"
        worker.execute {
            val fetched = fetchSiteTaskList(site, config)
            if (fetched.isFailure) {
                val error = fetched.exceptionOrNull()?.message ?: "未知"
                runOnUiThread { status.text = "取任务失败：$error" }
                return@execute
            }
            val tasks = fetched.getOrNull().orEmpty().filter {
                it.status == "active" && it.platform == "小红书" && !it.linkUrl.isNullOrBlank()
            }
            if (tasks.isEmpty()) {
                runOnUiThread { status.text = "没有可跑的小红书任务" }
                return@execute
            }
            val mainPack = loadPackAsset("xhs-task")
            if (mainPack == null) {
                runOnUiThread { status.text = "xhs-task 包加载失败" }
                return@execute
            }
            val carrierPack = if (slots.isNotEmpty()) {
                loadPackAsset("xhs-carrier-task") ?: run {
                    runOnUiThread { status.text = "xhs-carrier-task 包加载失败" }
                    return@execute
                }
            } else null

            val progress = Progress(PrefsProgressStore(ctx.app))
            val taskSummaries = mutableListOf<String>()
            val detailLines = mutableListOf<String>()
            var totalFailures = 0
            val startedAt = android.os.SystemClock.uptimeMillis()
            Log.i(TAG, "ALL_XHS start count=${tasks.size} includeClone=$includeClone slots=${slots.size}")
            traceFile("xhs-all-tasks count=${tasks.size}", truncate = true)

            val (_, stopped) = withStopOverlay(ctx.app, "小红书(${tasks.size})") { hint ->
                if (hint != null) detailLines += hint
                for ((idx, task) in tasks.withIndex()) {
                    if (stopRequested) break
                    val shortName = shortTaskName(task)
                    val prefix = "[${idx + 1}/${tasks.size}] $shortName "
                    Log.i(TAG, "ALL_XHS task ${idx + 1}/${tasks.size} id=${task.id} name=${task.name}")
                    traceFile("TASK ${idx + 1}/${tasks.size} ${task.id}")

                    // 长批跑过程中若会话快过期，先主动续期，避免后半段交卷 401。
                    if (site.current().expiresAtMs <= System.currentTimeMillis() + 600_000L) {
                        runCatching { site.refreshNow() }
                    }

                    val beforeUploaded = uploadedTaskKeys(progress, task.id, task.platform)
                    var taskFailures = 0
                    val resolvedAppUrl = resolveXhsAppUrl(task)

                    // 第一段：本体 + 系统分身（xhs-task）
                    val mainOutcome = runCatching {
                        runMainFor(
                            task = task,
                            pack = mainPack,
                            resolvedAppUrl = resolvedAppUrl,
                            includeClone = includeClone,
                            ctx = ctx,
                            truncateTrace = false,
                            titlePrefix = prefix,
                            extraHeaderLine = if (idx == 0) hint else null,
                        )
                    }
                    mainOutcome.onSuccess { res ->
                        taskFailures += res.roundResult.failures.size
                        detailLines += "$prefix[本体] ${res.header}"
                    }.onFailure { e ->
                        taskFailures += 1
                        val msg = e.message ?: e::class.simpleName ?: "运行出错"
                        Log.e(TAG, "ALL_XHS main failed task=${task.id}", e)
                        traceFile("MAIN_ERROR $msg")
                        detailLines += "$prefix[本体] 异常：$msg"
                    }

                    // 第二段：分身槽位（xhs-carrier-task）
                    if (!stopRequested && carrierPack != null && slots.isNotEmpty()) {
                        val carrierOutcome = runCatching {
                            runCarrierFor(
                                task = task,
                                pack = carrierPack,
                                resolvedAppUrl = resolvedAppUrl,
                                slots = slots,
                                ctx = ctx,
                                truncateTrace = false,
                                titlePrefix = prefix,
                            )
                        }
                        carrierOutcome.onSuccess { res ->
                            taskFailures += res.roundResult.failures.size
                            detailLines += "$prefix[槽位] ${res.summary}"
                        }.onFailure { e ->
                            taskFailures += 1
                            val msg = e.message ?: e::class.simpleName ?: "运行出错"
                            Log.e(TAG, "ALL_XHS carrier failed task=${task.id}", e)
                            traceFile("CARRIER_ERROR $msg")
                            detailLines += "$prefix[槽位] 异常：$msg"
                        }
                    }

                    val afterUploaded = uploadedTaskKeys(progress, task.id, task.platform)
                    val succeeded = (afterUploaded - beforeUploaded).size
                    totalFailures += taskFailures
                    val itemSummary = formatTaskBatchItem(shortName, succeeded, taskFailures)
                    taskSummaries += itemSummary
                    Log.i(TAG, "ALL_XHS task end ${idx + 1}/${tasks.size} $itemSummary")
                    if (stopRequested) break
                }
            }

            val summary = "任务：${taskSummaries.joinToString("、")}"
            val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
            Log.i(TAG, "ALL_XHS end $summary totalFailures=$totalFailures total=${tookMs}ms stopped=$stopped")
            traceFile(if (stopped) "END 已手动停止 tasks=${taskSummaries.size}/${tasks.size}" else "END tasks=${tasks.size} failures=$totalFailures")
            device.hideHint()
            val body = detailLines.joinToString("\n")
            if (stopped) {
                device.showHint("Phone Agent 已手动停止")
                Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                runOnUiThread {
                    val tail = listOf(summary, body).filter { it.isNotEmpty() }.joinToString("\n")
                    status.text = if (tail.isEmpty()) "已手动停止" else "已手动停止\n$tail"
                }
            } else {
                if (totalFailures > 0) {
                    device.showHint("Phone Agent $summary")
                    Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                }
                runOnUiThread { status.text = if (body.isEmpty()) summary else "$summary\n$body" }
            }
        }
    }

    /** 一键跑全部（除微信）：抖音逐条 → 小红书逐条，都排在同一单线程 worker 上串行执行。 */
    private fun runAllExceptWechat() {
        Log.i(TAG, "run all except wechat start")
        runOnUiThread { status.text = "跑全部（除微信）：抖音 → 小红书" }
        runAllDouyinTasks()
        runAllXhsTasks()
    }

    /**
     * T-075 跑所有抖音任务（逐条）：拉取站点上全部 active 的抖音任务，全部统一走 `douyin-task` 包
     *（包内按 `task.actions.*` 决定关注/点赞/收藏/评论）；不含 关/赞/藏/评 的跳过并计入汇总；单条失败不中断。
     */
    private fun runAllDouyinTasks() {
        val site = siteHttp ?: return run { status.text = "未登录，没法跑网站任务" }
        val config = SiteConfigStore(this).load() ?: return run { status.text = "未配置站点" }
        val device = AgentService.instance ?: return run { status.text = "请先开启无障碍服务" }
        val ctx = buildRoundContext(device)
        val commentsPerAccount = douyinCommentsPerAccount
        status.text = "取抖音任务列表中…"
        worker.execute {
            val fetched = fetchSiteTaskList(site, config)
            if (fetched.isFailure) {
                val error = fetched.exceptionOrNull()?.message ?: "未知"
                runOnUiThread { status.text = "取任务失败：$error" }
                return@execute
            }
            val tasks = fetched.getOrNull().orEmpty().filter {
                it.status == "active" && it.platform == "抖音"
            }
            if (tasks.isEmpty()) {
                runOnUiThread { status.text = "没有可跑的抖音任务" }
                return@execute
            }
            val pack = loadPackAsset("douyin-task")
            if (pack == null) {
                runOnUiThread { status.text = "douyin-task 包加载失败" }
                return@execute
            }

            val progress = Progress(PrefsProgressStore(ctx.app))
            val proof = buildProof(ctx.isDryRun, device, progress, "抖音", ctx.app)
            val cadence = Cadence(CadenceParams(InstallId.of(ctx.app)), seed = System.nanoTime(), sleep = Thread::sleep)
            val ocr = "ocr" in pack.needs
            device.useOcr(ocr)

            val outcomes = mutableListOf<DouyinTaskOutcome>()
            val startedAt = android.os.SystemClock.uptimeMillis()
            Log.i(TAG, "ALL_DOUYIN start count=${tasks.size}")
            traceFile("douyin-all-tasks count=${tasks.size}", truncate = true)

            val (_, stopped) = withStopOverlay(ctx.app, "抖音(${tasks.size})") { hint ->
                for ((idx, task) in tasks.withIndex()) {
                    if (stopRequested) break
                    val displayName = task.name.trim().ifBlank { task.id }
                    val prefix = "[${idx + 1}/${tasks.size}] ${shortTaskName(task)} "
                    Log.i(TAG, "ALL_DOUYIN task ${idx + 1}/${tasks.size} id=${task.id} name=${task.name}")
                    traceFile("TASK ${idx + 1}/${tasks.size} ${task.id}")

                    if (!hasDouyinAction(task.name)) {
                        Log.i(TAG, "ALL_DOUYIN skip task=${task.id} reason=没有互动要求")
                        traceFile("SKIP 没有互动要求")
                        outcomes += DouyinTaskOutcome(displayName, DouyinTaskStatus.SKIPPED, "没有互动要求")
                        continue
                    }
                    if (task.linkUrl.isNullOrBlank()) {
                        Log.i(TAG, "ALL_DOUYIN fail task=${task.id} reason=缺少任务链接")
                        traceFile("FAIL 缺少任务链接")
                        outcomes += DouyinTaskOutcome(displayName, DouyinTaskStatus.FAILED, "缺少任务链接")
                        continue
                    }

                    // 长批跑过程中若会话快过期，先主动续期，避免后半段交卷 401。
                    if (site.current().expiresAtMs <= System.currentTimeMillis() + 600_000L) {
                        runCatching { site.refreshNow() }
                    }

                    val vars = taskVariables(
                        task = task,
                        quota = parseQuota(task.name),
                        commentsPerAccount = commentsPerAccount,
                    )
                    val taskLines = java.util.Collections.synchronizedList(mutableListOf<String>())
                    if (idx == 0 && hint != null) taskLines += hint
                    val title = "运行中：${prefix}${pack.id}"
                    runOnUiThread {
                        status.text = if (idx == 0 && hint != null) "$title\n$hint" else title
                    }
                    val runOutcome = runCatching {
                        executePackOnce(
                            pack = pack,
                            variables = vars,
                            instance = "main",
                            device = device,
                            progress = progress,
                            proof = proof,
                            cadence = cadence,
                            background = ctx.background,
                            ocr = ocr,
                            width = ctx.width,
                            height = ctx.height,
                            statusBar = ctx.statusBar,
                            dpi = ctx.dpi,
                            app = ctx.app,
                            lines = taskLines,
                            runningTitle = title,
                        )
                    }
                    if (stopRequested) break
                    val failure = runOutcome.fold(
                        onSuccess = { it },
                        onFailure = { e ->
                            Log.e(TAG, "ALL_DOUYIN task crashed task=${task.id}", e)
                            e.message ?: e::class.simpleName ?: "运行出错"
                        },
                    )
                    if (failure == null) {
                        traceFile("DONE ${task.id}")
                        outcomes += DouyinTaskOutcome(displayName, DouyinTaskStatus.DONE)
                    } else {
                        traceFile("FAIL ${task.id} $failure")
                        outcomes += DouyinTaskOutcome(displayName, DouyinTaskStatus.FAILED, failure)
                    }
                }
            }

            val summary = douyinBatchSummary(outcomes)
            val failedCount = outcomes.count { it.status == DouyinTaskStatus.FAILED }
            val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
            Log.i(TAG, "ALL_DOUYIN end tasks=${outcomes.size}/${tasks.size} failed=$failedCount total=${tookMs}ms stopped=$stopped")
            traceFile(if (stopped) "END 已手动停止 tasks=${outcomes.size}/${tasks.size}" else "END tasks=${outcomes.size} failed=$failedCount")
            device.hideHint()
            if (stopped) {
                device.showHint("Phone Agent 已手动停止")
                Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                runOnUiThread {
                    status.text = if (outcomes.isEmpty()) "已手动停止" else "已手动停止\n$summary"
                }
            } else {
                if (failedCount > 0) {
                    device.showHint("Phone Agent 抖音任务有 $failedCount 条失败，请查看状态栏")
                    Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                }
                runOnUiThread { status.text = summary }
            }
        }
    }

    private fun shortTaskName(task: Task): String =
        task.name.trim().ifBlank { task.id }.take(8)

    private fun uploadedTaskKeys(progress: Progress, taskId: String, platform: String): Set<String> {
        val wantPlatform = platform.replace("|", "_").replace("·", "_")
        val wantTask = taskId.replace("|", "_").replace("·", "_")
        return progress.snapshot().entries.asSequence()
            .filter { (rawKey, state) ->
                if (state != "uploaded") return@filter false
                val parts = rawKey.split('|')
                parts.size == 4 && parts[0] == wantPlatform && parts[3] == wantTask && parts[2].isNotBlank()
            }
            .map { it.key }
            .toSet()
    }

    private fun formatTaskBatchItem(label: String, succeeded: Int, failed: Int): String {
        val detail = when {
            succeeded == 0 && failed == 0 -> "全跳过"
            succeeded > 0 && failed > 0 -> "${succeeded}成功${failed}失败"
            succeeded > 0 -> "${succeeded}成功"
            else -> "${failed}失败"
        }
        return "$label($detail)"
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

    /** 一轮跑完后收尾：回桌面（目标先进后台），再结束容器与克隆进程，回收内存。不碰任何数据。 */
    private fun cleanupAfterRound(device: AgentService, packages: List<String>) {
        if (packages.isEmpty()) return
        Log.i(TAG, "round cleanup start: $packages")
        runCatching {
            device.startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        device.awaitSettle(800)
        for (pkg in packages.distinct()) Log.i(TAG, "round cleanup kill $pkg ok=${forceStopPackage(pkg)}")
        device.awaitSettle(500)
    }

    private fun forceStopPackage(targetPackage: String): Boolean {
        if (targetPackage.isBlank() || targetPackage == packageName) return false
        if (runCatching { Shell.server?.forceStop(targetPackage) == true }.getOrDefault(false)) return true
        // 没有 shell 服务时退一步：killBackgroundProcesses（需要 KILL_BACKGROUND_PROCESSES 普通权限）。
        // 目标必须已在后台，所以调用方要先回桌面。
        val killed = runCatching {
            (getSystemService(android.app.ActivityManager::class.java))?.killBackgroundProcesses(targetPackage)
        }.isSuccess
        if (killed) Log.i(TAG, "force-stop $targetPackage via killBackgroundProcesses")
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
        if (background && !Background.hasRole(app) && Shell.server != null) Background.restoreRole(app)
        // Neither role nor shell server: run on the main display rather than not at all.
        val display = when {
            !background -> 0
            // 2026-12-18：后台微信改走 shell 自建屏（Shell.display 缓存的常驻屏）；
            // 角色模式的自建屏在 ShellServer 进程里看不到（Background.owns 为假），Shell.start 用不了；
            // 而 shell 的 am start --display（不加 NEW_TASK）起微信才稳定
            pack.id == "wechat-task" && Shell.server != null -> Shell.display(width, height, dpi) ?: 0
            else -> Background.display(app, width, height, dpi) ?: 0
        }
        if (background && display == 0) lines += "后台运行不可用（${AdbLauncher.problem ?: "没有授权，也没有 shell 服务"}），改在前台跑"
        // In the background the user may be typing: never take their keyboard away.
        val fast = ocr && display == 0 && device.useFastCores(true)
        if (ocr && !fast) lines += if (display != 0) "后台运行：OCR 只能用部分 CPU 核" else "未启用加速：OCR 只能用部分 CPU 核，会慢约 30%"
        device.display = display
        device.displayTop = statusBar
        if (background && pack.id == "wechat-task") {
            // 后台模式每条任务都会新建虚拟屏（跑完即销毁），微信要在本屏上重新拉起；
            // 微信若还挂在主屏，系统会复用主屏的任务，虚拟屏里就没有窗口 —— 先 force-stop 再拉。
            if (forceStopPackage("com.tencent.mm")) device.awaitSettle(800)
            runCatching { device.launch("com.tencent.mm") }
            device.awaitSettle(900)
            runCatching {
                val fr = device.capture()
                if (fr.packageName?.contains("intentresolver") == true) {
                    val node = fr.tree?.walk()?.firstOrNull { it.text == "微信" }
                    if (node != null) device.click(node)
                }
            }
            device.awaitSettle(1500)
        }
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
            Runner(device, http = siteHttp, proof = proof, progress = if (proof === DryProof) null else progress, instances = LauncherAppsCatalog(app), initial = runVariables, cadence = cadence, cancel = { stopRequested }, observer = object : RunObserver {
                override fun onStep(trace: StepTrace) {
                    device.hideHint()
                    val line = timing(trace)
                    Log.i(TAG, "RUN step ${trace.index} ${trace.outcome} ${trace.findMs + trace.actMs + trace.settleMs + trace.checkMs}ms | $line")
                    traceFile(line)
                    // 失败即时截图（只在 debug 构建）：排查时能看到"出错那一刻"的画面，
                    // 而不是事后手动截的。只存本机 files/debug-fails/，不上传、不进轨迹、每轮开始清空。
                    if (BuildConfig.DEBUG && trace.outcome != Outcome.SUCCESS && trace.action != "cancel") {
                        runCatching { saveDebugShot(app, device, trace, display) }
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
                if (pictures != null) {
                    val deleted = runCatching { pictures.deleteImage(handle) }
                        .onFailure { Log.w(TAG, "临时二维码删除异常：$handle", it) }
                        .getOrDefault(false)
                    if (!deleted) {
                        Log.w(TAG, "临时二维码删除失败：$handle")
                    }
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
            val link = ""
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
                if (background && !Background.hasRole(app) && Shell.server != null) Background.restoreRole(app)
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
                val (result, stopped) = withStopOverlay(app, pack.id) { hint ->
                    if (hint != null) lines += hint
                    try {
                        val runVariables = variables + ("task" to JsonObject(
                            ((variables["task"] as? JsonObject)?.toMap() ?: emptyMap()) +
                                ("inst" to JsonPrimitive(instance)) + // task.inst controls launch; task.instance remains the progress label.
                                ("instance" to JsonPrimitive(when {
                                    pack.id.endsWith("-container") -> "容器"
                                    pack.id.endsWith("-clone") -> "分身"
                                    else -> "本体"
                                })),
                        ))
                        Runner(device, http = siteHttp, proof = proof, progress = if (proof === DryProof) null else progress, instances = LauncherAppsCatalog(app), initial = runVariables, cadence = cadence, cancel = { stopRequested }, observer = object : RunObserver {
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
                }
                // A required app the user has open on the main display: it left the virtual one (wrong app), or the run
                // would not start it there (launch failed), as that would take it from the user.
                traceFile("END ${if (stopped) "已手动停止" else (result.reason ?: "完成")}")
                val last = result.steps.lastOrNull()
                val inUse = device.foreground(0).takeIf { display != 0 && it in pack.requires }
                    ?.let { runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(it, 0)) }.getOrDefault(it) }
                val reason = if (stopped) {
                    "已手动停止"
                } else {
                    result.reason?.let {
                        when {
                            inUse != null && last?.outcome == Outcome.WRONG_APP -> "$it（$inUse 在主屏打开了，后台任务没法再操作它）"
                            inUse != null && last?.outcome == Outcome.ACTION_FAILED && last.action == "launch" -> "$it（$inUse 正在主屏使用，后台任务不会把它拉走；离开它后再试）"
                            else -> it
                        }
                    }
                }
                val tookMs = android.os.SystemClock.uptimeMillis() - startedAt
                Log.i(TAG, "RUN end ${pack.id} ${reason ?: "完成"} total=${tookMs}ms")
                device.hideHint()
                // The target app hides this screen, so say why it stopped over it, on the service's overlay
                // strip: vivo drops toasts from a background app. It goes away by itself.
                reason?.let {
                    device.showHint(if (stopped) "Phone Agent 已手动停止" else "Phone Agent 已停止：$it")
                    Handler(Looper.getMainLooper()).postDelayed({ device.hideHint() }, STOP_HINT_MS)
                }
                runOnUiThread { status.text = (reason ?: "完成") + "\n" + lines.joinToString("\n") }
            } catch (e: Exception) {
                Log.e(TAG, "RUN failed ${pack.id}", e)
                runOnUiThread { status.text = "运行出错：${e.message ?: e::class.simpleName}" }
            } finally {
                qrHandle?.let { handle ->
                    val deleted = runCatching { pictures.deleteImage(handle) }
                        .onFailure { Log.w(TAG, "临时二维码删除异常：$handle", it) }
                        .getOrDefault(false)
                    if (!deleted) {
                        Log.w(TAG, "临时二维码删除失败：$handle")
                    }
                }
            }
        }
    }

    private companion object {
        // The process's, not this activity's: the system destroys a background activity when memory
        // runs low (it did mid-run on 2026-10-26), and the run must go on to its end and restore the keyboard.
        val worker = Executors.newSingleThreadExecutor()
        @Volatile var stopRequested = false
        private var stopOverlay: StopOverlay? = null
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
    private fun saveDebugShot(app: android.content.Context, device: dev.phoneagent.core.run.Device, trace: StepTrace, display: Int = 0) {
        val pixels = device.capture(display).screenshot ?: return   // 后台模式拍虚拟屏，不是主屏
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
