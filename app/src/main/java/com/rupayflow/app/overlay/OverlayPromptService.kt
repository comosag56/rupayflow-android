package com.rupayflow.app.overlay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import com.rupayflow.app.RupayFlowApp
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.domain.model.CategoryType
import com.rupayflow.app.domain.model.TransactionType
import com.rupayflow.app.notifications.NotificationHelper
import com.rupayflow.app.ui.components.CategoryIcons
import com.rupayflow.app.ui.theme.RupayFlowTheme
import com.rupayflow.app.ui.theme.RupayMotion
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Android 14+ compliant `specialUse` Foreground Service that renders a sleek,
 * swipe-to-dismiss floating Compose category sheet over any active app.
 */
class OverlayPromptService : Service(), LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var windowManager: WindowManager? = null
    private var overlayView: ComposeView? = null
    private val pendingQueue = ArrayDeque<Pair<Long, Long?>>()

    private var activeTxn by mutableStateOf<TransactionEntity?>(null)
    private var allCategories by mutableStateOf<List<CategoryEntity>>(emptyList())
    private var suggestedCategoryId by mutableStateOf<Long?>(null)
    private var pendingCount by mutableStateOf(0)
    private var isVisible by mutableStateOf(false)
    private var savedPulse by mutableStateOf(false)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val fgsNotification = NotificationHelper.buildOverlayForegroundNotification(
            this,
            "Categorize your latest UPI payment"
        )
        runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                NotificationHelper.FGS_OVERLAY_NOTIFICATION_ID,
                fgsNotification,
                fgsType
            )
        }

        val txnId = intent?.getLongExtra(EXTRA_TXN_ID, -1L) ?: -1L
        val suggested = intent?.getLongExtra(EXTRA_SUGGESTED_CATEGORY_ID, -1L)?.takeIf { it > 0L }

        if (txnId <= 0L) {
            finishService()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            serviceScope.launch {
                val app = applicationContext as? RupayFlowApp
                val txn = app?.repository?.getTransactionById(txnId)
                if (txn != null) {
                    NotificationHelper.showCategorizeFallback(this@OverlayPromptService, txn)
                }
                finishService()
            }
            return START_NOT_STICKY
        }

        if (pendingQueue.none { it.first == txnId } && activeTxn?.id != txnId) {
            pendingQueue.addLast(txnId to suggested)
        }
        pendingCount = pendingQueue.size + if (activeTxn != null) 1 else 0

        if (activeTxn == null) {
            showNextInQueue()
        }
        return START_NOT_STICKY
    }

    private fun showNextInQueue() {
        val next = pendingQueue.removeFirstOrNull()
        if (next == null) {
            finishService()
            return
        }
        val (txnId, suggested) = next
        val app = applicationContext as? RupayFlowApp ?: run {
            finishService()
            return
        }

        serviceScope.launch {
            val txn = app.repository.getTransactionById(txnId)
            val categories = app.repository.categories.first()
            if (txn == null) {
                showNextInQueue()
                return@launch
            }
            savedPulse = false
            allCategories = categories
            suggestedCategoryId = suggested ?: txn.categoryId
            activeTxn = txn
            pendingCount = pendingQueue.size + 1

            attachOverlayIfNeeded()
            isVisible = true
        }
    }

    private fun attachOverlayIfNeeded() {
        if (overlayView != null) return
        val wm = windowManager ?: return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayPromptService)
            setViewTreeSavedStateRegistryOwner(this@OverlayPromptService)
            setViewTreeViewModelStoreOwner(this@OverlayPromptService)
            setContent {
                RupayFlowTheme(darkTheme = true) {
                    val txn = activeTxn
                    if (txn != null) {
                        AnimatedVisibility(
                            visible = isVisible,
                            enter = slideInVertically(
                                animationSpec = tween(280, easing = RupayMotion.EaseOutExpo)
                            ) { it / 2 } + fadeIn(tween(220)),
                            exit = slideOutVertically(
                                animationSpec = tween(180)
                            ) { it / 2 } + fadeOut(tween(150))
                        ) {
                            OverlayCategoryCard(
                                txn = txn,
                                categories = allCategories,
                                initialCategoryId = suggestedCategoryId,
                                queuedTotal = pendingCount,
                                savedConfirmation = savedPulse,
                                onSave = { catId, note, saveRule, autoSave ->
                                    handleAction(confirmSave = true) {
                                        (applicationContext as RupayFlowApp).repository.categorizeTransaction(
                                            txnId = txn.id,
                                            categoryId = catId,
                                            note = note,
                                            saveRule = saveRule,
                                            autoSaveRule = autoSave
                                        )
                                        NotificationHelper.cancelTxnAlert(this@OverlayPromptService, txn.id)
                                    }
                                },
                                onTransfer = {
                                    handleAction(confirmSave = true) {
                                        (applicationContext as RupayFlowApp).repository.markAsTransfer(txn.id)
                                        NotificationHelper.cancelTxnAlert(this@OverlayPromptService, txn.id)
                                    }
                                },
                                onIgnore = {
                                    handleAction(confirmSave = false) {
                                        (applicationContext as RupayFlowApp).repository.markIgnored(txn.id)
                                        NotificationHelper.cancelTxnAlert(this@OverlayPromptService, txn.id)
                                    }
                                },
                                onLater = {
                                    handleAction(confirmSave = false) {}
                                }
                            )
                        }
                    }
                }
            }
        }

        runCatching {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            wm.addView(view, params)
            overlayView = view
        }.onFailure {
            activeTxn?.let { NotificationHelper.showCategorizeFallback(this, it) }
            finishService()
        }
    }

    private fun handleAction(confirmSave: Boolean, work: suspend () -> Unit) {
        serviceScope.launch {
            work()
            if (confirmSave) {
                savedPulse = true
                delay(240)
            }
            isVisible = false
            delay(180)
            activeTxn = null
            showNextInQueue()
        }
    }

    private fun removeOverlay() {
        overlayView?.let { view ->
            runCatching { windowManager?.removeViewImmediate(view) }
        }
        overlayView = null
    }

    private fun finishService() {
        removeOverlay()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onDestroy() {
        removeOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_TXN_ID = "extra_txn_id"
        const val EXTRA_SUGGESTED_CATEGORY_ID = "extra_suggested_category_id"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverlayCategoryCard(
    txn: TransactionEntity,
    categories: List<CategoryEntity>,
    initialCategoryId: Long?,
    queuedTotal: Int,
    savedConfirmation: Boolean,
    onSave: (categoryId: Long, note: String, saveRule: Boolean, autoSave: Boolean) -> Unit,
    onTransfer: () -> Unit,
    onIgnore: () -> Unit,
    onLater: () -> Unit
) {
    val filteredCats = remember(categories, txn.type) {
        categories.filter {
            when (txn.type) {
                TransactionType.CREDIT -> it.type == CategoryType.INCOME || it.type == CategoryType.BOTH
                else -> it.type == CategoryType.EXPENSE || it.type == CategoryType.BOTH
            }
        }.ifEmpty { categories }
    }

    var selectedCategoryId by remember(txn.id, initialCategoryId) {
        mutableStateOf(initialCategoryId ?: filteredCats.firstOrNull()?.id)
    }
    var note by remember(txn.id) { mutableStateOf(txn.note) }
    var rememberMerchant by remember(txn.id) { mutableStateOf(false) }
    var autoSaveMerchant by remember(txn.id) { mutableStateOf(false) }
    var showAllCategories by remember(txn.id) { mutableStateOf(false) }

    val dragOffsetY = remember(txn.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(filteredCats) {
        if (selectedCategoryId == null) selectedCategoryId = filteredCats.firstOrNull()?.id
    }

    val isCredit = txn.type == TransactionType.CREDIT
    val accent = if (isCredit) Color(0xFF34C38F) else Color(0xFFF26B6B)
    val cobalt = Color(0xFF6B8AFF)
    val displayedCats = if (showAllCategories) filteredCats else filteredCats.take(8)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .offset { IntOffset(0, dragOffsetY.value.roundToInt()) },
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .pointerInput(txn.id) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragOffsetY.value > 180f) {
                                onLater()
                            } else {
                                scope.launch { dragOffsetY.animateTo(0f, RupayMotion.crispSpring()) }
                            }
                        },
                        onDragCancel = {
                            scope.launch { dragOffsetY.animateTo(0f, RupayMotion.crispSpring()) }
                        }
                    ) { _, dragAmount ->
                        val next = (dragOffsetY.value + dragAmount).coerceAtLeast(-24f)
                        scope.launch { dragOffsetY.snapTo(next) }
                    }
                },
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF17191D),
            shadowElevation = 24.dp,
            border = BorderStroke(1.dp, Color(0xFF282C34))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF3A3F4A))
                )
                Spacer(Modifier.height(10.dp))

                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (isCredit) "Received" else "Paid",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (!txn.sourceApp.isNullOrBlank()) {
                            Text(
                                text = txn.sourceApp,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9BA1AC),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (queuedTotal > 1) {
                            Text(
                                text = "1 of $queuedTotal",
                                style = MaterialTheme.typography.labelSmall,
                                color = cobalt
                            )
                        }
                    }

                    IconButton(onClick = onLater, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Later", tint = Color(0xFF9BA1AC))
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Merchant & Amount
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = txn.merchant,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFF2F3F5),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(DateFormatter.formatTime(txn.timestamp))
                                txn.accountLast4?.let { append(" · ••$it") }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF8B929E)
                        )
                    }
                    Text(
                        text = CurrencyFormatter.formatInr(txn.amountPaise),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFB5BBC5)
                    )
                    if (filteredCats.size > 8) {
                        Text(
                            text = if (showAllCategories) "Show less" else "More (${filteredCats.size - 8})",
                            style = MaterialTheme.typography.labelSmall,
                            color = cobalt,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showAllCategories = !showAllCategories }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    displayedCats.forEach { cat ->
                        val selected = selectedCategoryId == cat.id
                        val chipColor = Color(cat.colorHex)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(
                                    if (selected) chipColor.copy(alpha = 0.22f) else Color(0xFF21242B)
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) chipColor else Color(0xFF2C3039),
                                    shape = RoundedCornerShape(100.dp)
                                )
                                .clickable { selectedCategoryId = cat.id }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = CategoryIcons.forCategory(cat),
                                contentDescription = null,
                                tint = if (selected) chipColor else Color(0xFF9BA1AC),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = cat.name.substringBefore(" &"),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Color.White else Color(0xFFD0D4DC),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text("Add a note…", color = Color(0xFF6B7280)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = cobalt,
                        unfocusedBorderColor = Color(0xFF2C3039),
                        focusedContainerColor = Color(0xFF202329),
                        unfocusedContainerColor = Color(0xFF202329),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color(0xFFE5E7EB)
                    ),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { rememberMerchant = !rememberMerchant },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = rememberMerchant,
                        onCheckedChange = {
                            rememberMerchant = it
                            if (!it) autoSaveMerchant = false
                        },
                        colors = CheckboxDefaults.colors(checkedColor = cobalt),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Remember for ${txn.merchant.take(22)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB5BBC5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (rememberMerchant) {
                        Text(
                            text = if (autoSaveMerchant) "Auto-tag" else "Suggest",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (autoSaveMerchant) cobalt else Color(0xFF9BA1AC),
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(Color(0xFF21242B))
                                .clickable { autoSaveMerchant = !autoSaveMerchant }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onTransfer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF323640)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Transfer", color = Color(0xFFD0D4DC), maxLines = 1)
                    }
                    Button(
                        onClick = {
                            selectedCategoryId?.let { catId ->
                                onSave(catId, note.trim(), rememberMerchant, autoSaveMerchant)
                            }
                        },
                        enabled = selectedCategoryId != null,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (savedConfirmation) Color(0xFF34C38F) else cobalt,
                            contentColor = Color(0xFF0A1433)
                        ),
                        modifier = Modifier.weight(1.6f)
                    ) {
                        if (savedConfirmation) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Saved", fontWeight = FontWeight.SemiBold)
                        } else {
                            Text("Save", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onIgnore) {
                        Text("Hide", color = Color(0xFF8B929E), style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = onLater) {
                        Text("Later", color = Color(0xFF8B929E), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
