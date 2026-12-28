package com.rupayflow.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.domain.model.TransactionType
import com.rupayflow.app.ui.theme.RupayMotion
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.ui.theme.pressScale
import com.rupayflow.app.ui.theme.rememberAnimationsEnabled
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter
import java.time.YearMonth

/**
 * Clean, borderless tonal container for grouped rows — avoids repetitive boxed-card wireframe soup.
 */
@Composable
fun SurfaceGroup(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = color
    ) {
        Column(content = content)
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun AnimatedCurrencyText(
    paise: Long,
    style: TextStyle,
    color: Color,
    signed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val formatted = CurrencyFormatter.formatInr(paise, signed = signed)

    if (!animationsEnabled) {
        Text(text = formatted, style = style, color = color, modifier = modifier)
        return
    }

    AnimatedContent(
        targetState = formatted,
        transitionSpec = {
            (fadeIn(tween(200, easing = RupayMotion.EaseOutExpo)) +
                slideInVertically(tween(220, easing = RupayMotion.EaseOutExpo)) { it / 4 }) togetherWith
                (fadeOut(tween(120)) + slideOutVertically(tween(140)) { -it / 4 })
        },
        modifier = modifier,
        label = "currency_roll"
    ) { text ->
        Text(text = text, style = style, color = color)
    }
}

@Composable
fun AnimatedProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = RupayTheme.extra.chartGrid,
    height: Dp = 6.dp
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(
            durationMillis = if (animationsEnabled) 520 else 0,
            easing = RupayMotion.EaseOutExpo
        ),
        label = "progress_bar"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedProgress)
                .height(height)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun MonthSelector(
    selectedMonth: YearMonth,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(RupayTheme.extra.elevatedSurface)
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(34.dp)) {
            Icon(
                Icons.Rounded.ChevronLeft,
                contentDescription = "Previous month",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = DateFormatter.formatMonth(selectedMonth).replace(" 20", " ’"),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        IconButton(
            onClick = onNext,
            enabled = selectedMonth.isBefore(YearMonth.now()),
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = "Next month",
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun TransactionRow(
    txn: TransactionEntity,
    category: CategoryEntity?,
    accountName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val accent = when {
        txn.isIgnored -> RupayTheme.extra.tertiaryText
        txn.type == TransactionType.CREDIT -> RupayTheme.extra.income
        txn.type == TransactionType.SELF_TRANSFER -> RupayTheme.extra.transfer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val prefix = when {
        txn.isIgnored -> ""
        txn.type == TransactionType.CREDIT -> "+"
        txn.type == TransactionType.SELF_TRANSFER -> ""
        else -> "−"
    }
    val iconColor = when {
        txn.isIgnored -> RupayTheme.extra.tertiaryText
        txn.type == TransactionType.SELF_TRANSFER -> RupayTheme.extra.transfer
        category != null -> Color(category.colorHex)
        else -> RupayTheme.extra.warning
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource, pressedScale = 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = CategoryIcons.forTransaction(txn, category),
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = txn.merchant,
                style = MaterialTheme.typography.titleSmall,
                color = if (txn.isIgnored) RupayTheme.extra.subtleText else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            val subtitle = when {
                txn.isIgnored -> "Hidden from totals"
                txn.type == TransactionType.SELF_TRANSFER -> "Own transfer"
                !txn.isCategorized -> "Tap to categorize"
                !accountName.isNullOrBlank() -> "${category?.name ?: "Uncategorized"} · $accountName"
                !txn.accountLast4.isNullOrBlank() -> "${category?.name ?: "Uncategorized"} · ••${txn.accountLast4}"
                else -> category?.name ?: "Uncategorized"
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (!txn.isCategorized && !txn.isIgnored) RupayTheme.extra.warning else RupayTheme.extra.subtleText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$prefix${CurrencyFormatter.formatInr(txn.amountPaise)}",
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = accent,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = DateFormatter.formatTime(txn.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = RupayTheme.extra.tertiaryText
            )
        }
    }
}

@Composable
fun EmptyStateBlock(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(RupayTheme.extra.elevatedSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = RupayTheme.extra.subtleText,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(text = title, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = RupayTheme.extra.subtleText
        )
    }
}
