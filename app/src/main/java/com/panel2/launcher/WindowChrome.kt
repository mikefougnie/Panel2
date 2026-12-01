package com.panel2.launcher

import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.max
import kotlin.math.min

enum class ChromeButton { CLOSE, MINIMIZE, MAXIMIZE }

/** A window's title bar as found on screen. */
data class Caption(
    val windowId: Int,
    val pkg: String,
    val rect: Rect,
    /** Left edge of Android's own buttons, which get covered so they can't be hit by accident. */
    val systemButtonsLeft: Int,
)

/**
 * Draws Parrot-style title bars over freeform app windows: coloured close / minimise / maximise
 * dots on the left and the app's name in the middle. The bar itself lets touches through, so
 * dragging it still moves the window; the dots press Android's real buttons underneath.
 */
class ChromeManager(private val service: PanelService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val owner = OverlayOwner().also { it.start() }
    private val sets = HashMap<Int, ChromeSet>()
    private var suppressed = false
    private val density = service.resources.displayMetrics.density

    private fun dp(v: Int) = (v * density).toInt()

    // ----- finding title bars -----

    private fun kindOf(node: AccessibilityNodeInfo): ChromeButton? {
        val words = (node.contentDescription?.toString().orEmpty() + " " + node.text?.toString().orEmpty())
            .trim().lowercase()
        if (words.isEmpty() || words.length > 24) return null
        return when {
            words == "close" || words == "close window" || words == "close app" -> ChromeButton.CLOSE
            "minimi" in words -> ChromeButton.MINIMIZE
            "maximi" in words || "full screen" in words || "fullscreen" in words ||
                "restore" in words || words == "expand" -> ChromeButton.MAXIMIZE
            else -> null
        }
    }

    private data class Found(val kind: ChromeButton, val bounds: Rect, val node: AccessibilityNodeInfo)

    private fun scanButtons(windows: List<AccessibilityWindowInfo>): List<Found> {
        val out = ArrayList<Found>()
        windows.forEach { w ->
            if (w.type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) return@forEach
            val root = runCatching { w.root }.getOrNull() ?: return@forEach
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            var visited = 0
            while (queue.isNotEmpty() && visited < 400) {
                val n = queue.removeFirst()
                visited++
                kindOf(n)?.let { k ->
                    val b = Rect()
                    n.getBoundsInScreen(b)
                    if (!b.isEmpty) out += Found(k, b, n)
                }
                for (i in 0 until n.childCount) n.getChild(i)?.let { queue.add(it) }
            }
        }
        return out
    }

    /** Title bars of freeform windows (ones with a close button along their top edge). */
    fun findCaptions(windows: List<AccessibilityWindowInfo>): List<Caption> {
        val buttons = scanButtons(windows)
        if (buttons.none { it.kind == ChromeButton.CLOSE }) return emptyList()
        val apps = windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        val result = ArrayList<Caption>()
        apps.forEach { w ->
            val b = Rect()
            w.getBoundsInScreen(b)
            val mine = buttons.filter { f ->
                f.bounds.centerX() in b.left..b.right &&
                    f.bounds.centerY() in (b.top - dp(8))..(b.top + dp(64))
            }
            if (mine.none { it.kind == ChromeButton.CLOSE }) return@forEach
            val pkg = runCatching { w.root?.packageName?.toString() }.getOrNull() ?: return@forEach
            val top = min(b.top, mine.minOf { it.bounds.top } - dp(6))
            val bottom = max(mine.maxOf { it.bounds.bottom } + dp(6), top + dp(36))
            val rect = Rect(b.left, top, b.right, bottom)
            // Don't draw over another window that sits on top of this one.
            val covered = apps.any { o ->
                if (o.id == w.id || o.layer <= w.layer) return@any false
                val ob = Rect()
                o.getBoundsInScreen(ob)
                Rect.intersects(ob, rect)
            }
            if (!covered) result += Caption(w.id, pkg, rect, mine.minOf { it.bounds.left } - dp(56))
        }
        return result
    }

    /** Presses Android's own title-bar button for a window. */
    fun press(caption: Caption, kind: ChromeButton, windows: List<AccessibilityWindowInfo>): Boolean {
        val target = scanButtons(windows).firstOrNull { f ->
            f.kind == kind && Rect.intersects(f.bounds, caption.rect)
        } ?: return false
        var n: AccessibilityNodeInfo? = target.node
        while (n != null && !n.isClickable) n = n.parent
        return n?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    // ----- drawing -----

    fun update(captions: List<Caption>) {
        val ids = captions.map { it.windowId }.toSet()
        sets.keys.filter { it !in ids }.forEach { sets.remove(it)?.remove() }
        captions.forEach { cap -> sets.getOrPut(cap.windowId) { ChromeSet() }.show(cap, !suppressed) }
    }

    fun setSuppressed(value: Boolean) {
        if (suppressed == value) return
        suppressed = value
        sets.values.forEach { it.setVisible(!value) }
    }

    fun clear() {
        sets.values.forEach { it.remove() }
        sets.clear()
    }

    fun destroy() {
        clear()
        owner.destroy()
    }

    private fun params(touchable: Boolean) = WindowManager.LayoutParams(
        1, 1,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
        if (Build.VERSION.SDK_INT >= 28) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        title = "Panel2 window title"
    }

    private fun composeView(content: @Composable () -> Unit) = ComposeView(service).also { v ->
        v.setViewTreeLifecycleOwner(owner)
        v.setViewTreeSavedStateRegistryOwner(owner)
        v.setContent {
            val settings by Prefs.state.collectAsState()
            Panel2Theme(settings) { content() }
        }
    }

    private inner class ChromeSet {
        private val state = mutableStateOf<Caption?>(null)
        private val barParams = params(touchable = false)
        private val buttonParams = params(touchable = true)
        private val blockParams = params(touchable = true)
        private var attached = false
        private var visible = true

        private val bar = composeView { state.value?.let { TitleBar(it) } }
        private val buttons = composeView {
            state.value?.let { cap -> TitleButtons { kind -> service.pressChrome(cap, kind) } }
        }
        private val blocker = View(service)

        fun show(cap: Caption, visibleNow: Boolean) {
            if (attached && state.value == cap) {
                // Nothing moved: don't touch the windows (that would trigger another update).
                if (visible != visibleNow) setVisible(visibleNow)
                return
            }
            state.value = cap
            val r = cap.rect
            barParams.x = r.left; barParams.y = r.top
            barParams.width = r.width(); barParams.height = r.height()
            buttonParams.x = r.left; buttonParams.y = r.top
            buttonParams.width = min(dp(100), r.width()); buttonParams.height = r.height()
            val blockLeft = cap.systemButtonsLeft.coerceIn(r.left + buttonParams.width, r.right)
            blockParams.x = blockLeft; blockParams.y = r.top
            blockParams.width = max(1, r.right - blockLeft); blockParams.height = r.height()
            visible = visibleNow
            if (!attached) {
                runCatching {
                    wm.addView(bar, barParams)
                    wm.addView(blocker, blockParams)
                    wm.addView(buttons, buttonParams)
                    attached = true
                }
            } else {
                runCatching {
                    wm.updateViewLayout(bar, barParams)
                    wm.updateViewLayout(blocker, blockParams)
                    wm.updateViewLayout(buttons, buttonParams)
                }
            }
            applyVisibility()
        }

        fun setVisible(v: Boolean) {
            visible = v
            applyVisibility()
        }

        private fun applyVisibility() {
            val vis = if (visible) View.VISIBLE else View.GONE
            bar.visibility = vis
            buttons.visibility = vis
            blocker.visibility = vis
        }

        fun remove() {
            if (!attached) return
            runCatching { wm.removeViewImmediate(bar) }
            runCatching { wm.removeViewImmediate(blocker) }
            runCatching { wm.removeViewImmediate(buttons) }
            attached = false
        }
    }
}

private val ParrotRed = Color(0xFFFF5F57)
private val ParrotYellow = Color(0xFFFEBC2E)
private val ParrotGreen = Color(0xFF28C840)

@Composable
private fun TitleBar(cap: Caption) {
    val c = LocalPanelColors.current
    val app = AppRepository.get(cap.pkg)
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.panelTop.copy(alpha = 1f), c.panelBottom.copy(alpha = 1f))))
            .drawBehind {
                drawLine(c.panelEdge, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.padding(start = 100.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            app?.icon?.let { Image(it, null, Modifier.size(18.dp)) }
            Spacer(Modifier.width(8.dp))
            Text(
                app?.label ?: cap.pkg,
                color = c.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TitleButtons(onPress: (ChromeButton) -> Unit) {
    val c = LocalPanelColors.current
    Row(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.panelTop.copy(alpha = 1f), c.panelBottom.copy(alpha = 1f))))
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Dot(ParrotRed, ChromeButton.CLOSE, "Close", onPress)
        Dot(ParrotYellow, ChromeButton.MINIMIZE, "Minimize", onPress)
        Dot(ParrotGreen, ChromeButton.MAXIMIZE, "Maximize or restore", onPress)
    }
}

@Composable
private fun Dot(color: Color, kind: ChromeButton, label: String, onPress: (ChromeButton) -> Unit) {
    Box(
        Modifier
            .fillMaxHeight()
            .width(22.dp)
            .clickable(onClickLabel = label) { onPress(kind) },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(16.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(8.dp)) {
                val ink = Color.Black.copy(alpha = 0.55f)
                val w = 1.4.dp.toPx()
                when (kind) {
                    ChromeButton.CLOSE -> {
                        drawLine(ink, Offset(0f, 0f), Offset(size.width, size.height), w, StrokeCap.Round)
                        drawLine(ink, Offset(size.width, 0f), Offset(0f, size.height), w, StrokeCap.Round)
                    }
                    ChromeButton.MINIMIZE ->
                        drawLine(ink, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), w, StrokeCap.Round)
                    ChromeButton.MAXIMIZE -> {
                        drawLine(ink, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), w, StrokeCap.Round)
                        drawLine(ink, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), w, StrokeCap.Round)
                    }
                }
            }
        }
    }
}
