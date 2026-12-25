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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.rupayflow.app.RupayFlowApp
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.domain.model.CategoryType
import com.rupayflow.app.domain.model.TransactionType
import com.rupayflow.app.notifications.NotificationHelper
import com.rupayflow.app.ui.theme.RupayFlowTheme
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Android 14+ compliant `specialUse` Foreground Service that renders a floating
 * Jetpack Compose category picker over any active app when a UPI payment is detected.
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
        // Immediately satisfy Android 14+ specialUse foreground service contract.
        val fgsNotification = NotificationHelper.buildOverlayForegroundNotification(
            this,
            "Tag your latest UPI payment"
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
        val suggested = intent?.getLongExtra(EXTRA_SUGGESTED_CATEGORY_ID, -1L)
            ?.takeIf { it > 0L }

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
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut()
                        ) {
                            OverlayCategoryCard(
                                txn = txn,
                                categories = allCategories,
                                initialCategoryId = suggestedCategoryId,
                                queuedTotal = pendingCount,
                                onSave = { catId, note, saveRule, autoSave ->
                                    handleAction {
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
                                    handleAction {
                                        (applicationContext as RupayFlowApp).repository.markAsTransfer(txn.id)
                                        NotificationHelper.cancelTxnAlert(this@OverlayPromptService, txn.id)
                                    }
                                },
                                onIgnore = {
                                    handleAction {
                                        (applicationContext as RupayFlowApp).repository.markIgnored(txn.id)
                                        NotificationHelper.cancelTxnAlert(this@OverlayPromptService, txn.id)
                                    }
                                },
                                onLater = {
                                    handleAction {}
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

    private fun handleAction(work: suspend () -> Unit) {
        serviceScope.launch {
            work()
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

    LaunchedEffect(filteredCats) {
        if (selectedCategoryId == null) selectedCategoryId = filteredCats.firstOrNull()?.id
    }

    val isCredit = txn.type == TransactionType.CREDIT
    val accent = if (isCredit) Color(0xFF34D399) else Color(0xFFFB7185)
    val badgeBg = accent.copy(alpha = 0.16f)
    val displayedCats = if (showAllCategories) filteredCats else filteredCats.take(8)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF101916),
            tonalElevation = 12.dp,
            shadowElevation = 24.dp,
            border = BorderStroke(1.dp, Color(0xFF1F332C))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                // Header row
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
                                .clip(RoundedCornerShape(8.dp))
                                .background(badgeBg)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isCredit) "RECEIVED" else "UPI PAID",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                        }
                        if (!txn.sourceApp.isNullOrBlank()) {
                            Text(
                                text = txn.sourceApp,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (queuedTotal > 1) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFF1E3A32))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "1/$queuedTotal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF6EE7B7)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onLater,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Categorize later",
                            tint = Color(0xFF94A3B8)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Amount & Merchant
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = txn.merchant,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFF1F5F9),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(DateFormatter.formatTime(txn.timestamp))
                                txn.accountLast4?.let { append(" · A/c ••$it") }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Text(
                        text = CurrencyFormatter.formatInr(txn.amountPaise),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pick a category",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFCBD5E1),
                        fontWeight = FontWeight.Medium
                    )
                    if (filteredCats.size > 8) {
                        Text(
                            text = if (showAllCategories) "Less" else "More (${filteredCats.size - 8})",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF34D399),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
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
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) chipColor.copy(alpha = 0.22f) else Color(0xFF172420)
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) chipColor else Color(0xFF233630),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedCategoryId = cat.id }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = cat.iconEmoji, fontSize = 14.sp)
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = cat.name.substringBefore(" &"),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Color.White else Color(0xFFCBD5E1),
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
                    placeholder = { Text("Add a quick note…", color = Color(0xFF64748B)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF10B981),
                        unfocusedBorderColor = Color(0xFF233630),
                        focusedContainerColor = Color(0xFF15221E),
                        unfocusedContainerColor = Color(0xFF15221E),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color(0xFFE2E8F0)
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
                        colors = CheckboxDefaults.colors(checkedColor = Color(0xFF10B981)),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Remember for ${txn.merchant.take(22)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (rememberMerchant) {
                        Text(
                            text = if (autoSaveMerchant) "Auto-tag ON" else "Pre-select",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (autoSaveMerchant) Color(0xFF34D399) else Color(0xFF94A3B8),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF172420))
                                .clickable { autoSaveMerchant = !autoSaveMerchant }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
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
                        border = BorderStroke(1.dp, Color(0xFF2B4139)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Transfer", color = Color(0xFFCBD5E1), maxLines = 1)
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
                            containerColor = Color(0xFF10B981),
                            contentColor = Color(0xFF042219)
                        ),
                        modifier = Modifier.weight(1.6f)
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onIgnore) {
                        Text("Ignore", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = onLater) {
                        Text("Categorize later", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
