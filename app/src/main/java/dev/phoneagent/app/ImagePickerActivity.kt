package dev.phoneagent.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.util.LruCache
import android.util.Size
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Future
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

internal fun imagePickerRange(anchor: Int, position: Int, count: Int): IntRange =
    if (anchor in 0 until count && position in 0 until count) minOf(anchor, position)..maxOf(anchor, position)
    else IntRange.EMPTY

/** Framework-only gallery. Selection order is preserved when returning to the WebView. */
class ImagePickerActivity : Activity() {
    private val images = ArrayList<Uri>()
    private val selected = linkedSetOf<Uri>()
    private val workers = ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS,
        ArrayBlockingQueue<Runnable>(64), ThreadPoolExecutor.DiscardOldestPolicy())
    private val cache = object : LruCache<Uri, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 16).coerceAtMost(16L * 1024 * 1024).toInt()
    ) {
        override fun sizeOf(key: Uri, value: Bitmap) = value.allocationByteCount
    }
    private lateinit var grid: DragGrid
    private lateinit var adapter: ImagesAdapter
    private lateinit var add: Button
    private lateinit var message: TextView
    private lateinit var access: Button
    private var multiple = false
    private var permissionRequested = false
    private var firstResume = true
    private var queryGeneration = 0
    private var query: Future<*>? = null
    private val accent = Color.rgb(103, 58, 183)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        multiple = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
        savedInstanceState?.getStringArrayList("selection")?.forEach { selected.add(Uri.parse(it)) }
        permissionRequested = savedInstanceState?.getBoolean("permissionRequested") ?: false
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(Button(this).apply {
            text = "取消"
            setOnClickListener { finish() }
        })
        bar.addView(TextView(this).apply {
            text = "选择图片"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
        }, LinearLayout.LayoutParams(0, dp(56), 1f))
        add = Button(this).apply {
            setOnClickListener { returnImages(selected.toList()) }
        }
        bar.addView(add)
        root.addView(bar)
        message = TextView(this).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setTextColor(Color.DKGRAY)
        }
        root.addView(message)
        access = Button(this).apply {
            text = "授予图片访问权限"
            setOnClickListener { requestImageAccess() }
        }
        root.addView(access)
        adapter = ImagesAdapter()
        grid = DragGrid(this).apply {
            numColumns = 4
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            horizontalSpacing = dp(2)
            verticalSpacing = dp(2)
            adapter = this@ImagePickerActivity.adapter
            setRecyclerListener { view ->
                (view.tag as? Holder)?.let {
                    it.task?.cancel(true)
                    it.uri = null
                }
            }
            setOnItemClickListener { _, _, position, _ ->
                val uri = images[position]
                if (!multiple) returnImages(listOf(uri)) else {
                    if (!selected.remove(uri)) selected.add(uri)
                    refreshSelection()
                }
            }
        }
        root.addView(grid, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(root)
        refreshSelection()
        if (hasImageAccess()) loadImages() else if (!permissionRequested) {
            requestImageAccess()
        } else showDenied()
    }

    override fun onResume() {
        super.onResume()
        if (firstResume) firstResume = false else {
            if (hasImageAccess()) loadImages() else showDenied()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putStringArrayList("selection", ArrayList(selected.map(Uri::toString)))
        outState.putBoolean("permissionRequested", permissionRequested)
        super.onSaveInstanceState(outState)
    }

    override fun onStop() {
        grid.stopGesture()
        super.onStop()
    }

    private fun hasImageAccess(): Boolean = when {
        Build.VERSION.SDK_INT >= 34 -> checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) ==
            PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        Build.VERSION.SDK_INT >= 33 -> checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        else -> checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED // Android 11/12
    }

    private fun requestImageAccess() {
        val permissions = if (Build.VERSION.SDK_INT >= 34) arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        ) else if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        if (permissionRequested && !hasImageAccess() && permissions.none { shouldShowRequestPermissionRationale(it) }) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            return
        }
        val request = {
            permissionRequested = true
            requestPermissions(permissions, 1)
        }
        if (permissions.any { shouldShowRequestPermissionRationale(it) }) {
            AlertDialog.Builder(this).setMessage("允许读取图片后，才能在此选择并添加图片。")
                .setPositiveButton("继续") { _, _ -> request() }
                .setNegativeButton("取消", null).show()
        } else request()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1) {
            if (hasImageAccess()) loadImages() else showDenied()
        }
    }

    private fun showDenied() {
        grid.stopGesture()
        queryGeneration++
        query?.cancel(true)
        images.clear()
        selected.clear()
        adapter.notifyDataSetChanged()
        refreshSelection()
        message.text = "未获得图片访问权限，请授权后重试，或点击取消返回。"
        message.visibility = View.VISIBLE
        access.text = "授予图片访问权限"
        access.visibility = View.VISIBLE
    }

    private fun loadImages() {
        val generation = ++queryGeneration
        query?.cancel(true)
        message.text = "正在加载图片…"
        message.visibility = View.VISIBLE
        query = workers.submit {
            val result = runCatching {
                val found = ArrayList<Uri>()
                contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DATE_ADDED), null, null,
                    "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC")?.use { cursor ->
                    val id = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    while (cursor.moveToNext() && !Thread.currentThread().isInterrupted) {
                        found.add(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cursor.getLong(id)))
                    }
                }
                found
            }
            runOnUiThread {
                if (isDestroyed || isFinishing || generation != queryGeneration) return@runOnUiThread
                if (!hasImageAccess() || result.exceptionOrNull() is SecurityException) {
                    showDenied()
                    return@runOnUiThread
                }
                images.clear()
                grid.stopGesture()
                images.addAll(result.getOrDefault(arrayListOf()))
                selected.retainAll(images.toHashSet())
                adapter.notifyDataSetChanged()
                refreshSelection()
                val partial = Build.VERSION.SDK_INT >= 34 &&
                    checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED
                message.text = when {
                    result.isFailure -> "读取图片失败，请返回后重试。"
                    images.isEmpty() -> "没有图片"
                    partial -> "仅显示已授权的照片"
                    else -> ""
                }
                message.visibility = if (message.text.isEmpty()) View.GONE else View.VISIBLE
                access.text = "选择更多可访问的照片"
                access.visibility = if (partial) View.VISIBLE else View.GONE
            }
        }
    }

    private fun refreshSelection() {
        add.text = "添加（${selected.size}）"
        add.isEnabled = selected.isNotEmpty()
        for (i in 0 until grid.childCount) {
            val holder = grid.getChildAt(i).tag as? Holder ?: continue
            decorate(holder)
        }
    }

    private fun decorate(holder: Holder) {
        val checked = holder.uri in selected
        holder.check.visibility = if (checked) View.VISIBLE else View.GONE
        holder.border.background = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            if (checked) setStroke(dp(3), accent)
        }
        holder.root.isSelected = checked
        holder.root.contentDescription = "图片 ${holder.position + 1}${if (checked) "，已选择" else ""}"
    }

    private fun returnImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val result = Intent().apply {
            data = uris.first()
            clipData = ClipData.newUri(contentResolver, "image", uris.first()).apply {
                uris.drop(1).forEach { addItem(ClipData.Item(it)) }
            }
            putParcelableArrayListExtra("uris", ArrayList(uris))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        setResult(RESULT_OK, result)
        finish()
    }

    override fun onDestroy() {
        queryGeneration++
        grid.stopGesture()
        workers.shutdownNow()
        cache.evictAll()
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private class SquareCell(context: Context) : FrameLayout(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY))
        }
    }

    private class Holder(val root: FrameLayout, val image: ImageView, val border: View, val check: TextView) {
        var uri: Uri? = null
        var position = 0
        var task: Future<*>? = null
    }

    private inner class ImagesAdapter : BaseAdapter() {
        override fun getCount() = images.size
        override fun getItem(position: Int) = images[position]
        override fun getItemId(position: Int) = ContentUris.parseId(images[position])
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val holder = convertView?.tag as? Holder ?: run {
                val cell = SquareCell(this@ImagePickerActivity).apply {
                    layoutParams = AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    setBackgroundColor(Color.LTGRAY)
                }
                val image = ImageView(this@ImagePickerActivity).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                val border = View(this@ImagePickerActivity)
                val check = TextView(this@ImagePickerActivity).apply {
                    text = "✓"
                    textSize = 20f
                    gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                    setBackgroundColor(accent)
                }
                cell.addView(image, FrameLayout.LayoutParams(-1, -1))
                cell.addView(border, FrameLayout.LayoutParams(-1, -1))
                cell.addView(check, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP or Gravity.END))
                Holder(cell, image, border, check).also { cell.tag = it }
            }
            val uri = images[position]
            holder.position = position
            if (holder.uri != uri) {
                holder.task?.cancel(true)
                holder.uri = uri
                holder.image.tag = uri
                holder.image.setImageBitmap(null)
                val thumbnail = cache.get(uri)
                if (thumbnail != null) holder.image.setImageBitmap(thumbnail) else {
                    workers.purge()
                    holder.task = workers.submit {
                        val bitmap = try {
                            contentResolver.loadThumbnail(uri, Size(240, 240), null)
                        } catch (_: Exception) { null }
                        if (bitmap != null && !Thread.currentThread().isInterrupted && !isDestroyed) {
                            cache.put(uri, bitmap)
                            runOnUiThread {
                                if (!isDestroyed && holder.image.tag == uri) holder.image.setImageBitmap(bitmap)
                            }
                        }
                    }
                }
            }
            decorate(holder)
            return holder.root
        }
    }

    private inner class DragGrid(context: Context) : GridView(context) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var anchor = INVALID_POSITION
        private var dragging = false
        private var lastPosition = INVALID_POSITION
        private val longPress = Runnable {
            if (anchor != INVALID_POSITION) {
                // Cancel GridView's pending click/scroll before taking ownership of the gesture.
                val cancel = MotionEvent.obtain(0, 0, MotionEvent.ACTION_CANCEL, downX, downY, 0)
                super.onTouchEvent(cancel)
                cancel.recycle()
                dragging = true
                parent?.requestDisallowInterceptTouchEvent(true)
                selectThrough(anchor)
            }
        }

        fun stopGesture() {
            removeCallbacks(longPress)
            dragging = false
            anchor = INVALID_POSITION
            lastPosition = INVALID_POSITION
            parent?.requestDisallowInterceptTouchEvent(false)
        }

        private fun selectThrough(position: Int) {
            if (position == lastPosition) return
            val range = imagePickerRange(anchor, position, images.size)
            if (range.isEmpty()) return
            lastPosition = position
            for (index in range) selected.add(images[index])
            refreshSelection()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (!multiple) return super.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    stopGesture()
                    downX = event.x
                    downY = event.y
                    anchor = pointToPosition(downX.toInt(), downY.toInt())
                    if (anchor != INVALID_POSITION) postDelayed(longPress,
                        minOf(350, ViewConfiguration.getLongPressTimeout()).toLong())
                }
                MotionEvent.ACTION_MOVE -> {
                    if (dragging) {
                        selectThrough(pointToPosition(event.x.toInt(), event.y.toInt()))
                        return true
                    }
                    if (kotlin.math.abs(event.x - downX) > slop || kotlin.math.abs(event.y - downY) > slop) {
                        removeCallbacks(longPress)
                        anchor = INVALID_POSITION
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                    val wasDragging = dragging
                    stopGesture()
                    if (wasDragging) return true
                }
            }
            return super.onTouchEvent(event)
        }
    }
}
