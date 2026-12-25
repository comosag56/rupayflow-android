package com.rupayflow.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.domain.model.TransactionType
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter
import java.time.YearMonth

@Composable
fun RupayCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, RupayTheme.extra.cardBorder)
    ) {
        content()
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
fun MonthSelector(
    selectedMonth: YearMonth,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", modifier = Modifier.size(18.dp))
        }
        Text(
            text = DateFormatter.formatMonth(selectedMonth),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        IconButton(
            onClick = onNext,
            enabled = selectedMonth.isBefore(YearMonth.now()),
            modifier = Modifier.size(32.dp)
        ) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", modifier = Modifier.size(18.dp))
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
    val accent = when {
        txn.isIgnored -> RupayTheme.extra.subtleText
        txn.type == TransactionType.CREDIT -> RupayTheme.extra.income
        txn.type == TransactionType.SELF_TRANSFER -> RupayTheme.extra.transfer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val prefix = when {
        txn.isIgnored -> ""
        txn.type == TransactionType.CREDIT -> "+"
        txn.type == TransactionType.SELF_TRANSFER -> ""
        else -> "-"
    }
    val badgeColor = category?.let { Color(it.colorHex) } ?: RupayTheme.extra.subtleText

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(badgeColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when {
                    txn.type == TransactionType.SELF_TRANSFER -> "🔄"
                    txn.isIgnored -> "🚫"
                    else -> category?.iconEmoji ?: "❓"
                },
                fontSize = 18.sp
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = txn.merchant,
                style = MaterialTheme.typography.titleSmall,
                color = if (txn.isIgnored) RupayTheme.extra.subtleText else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val subtitleParts = buildList {
                    when {
                        txn.isIgnored -> add("Ignored")
                        txn.type == TransactionType.SELF_TRANSFER -> add("Self Transfer")
                        !txn.isCategorized -> add("Needs category")
                        category != null -> add(category.name)
                    }
                    if (!accountName.isNullOrBlank()) add(accountName)
                    else if (!txn.accountLast4.isNullOrBlank()) add("••${txn.accountLast4}")
                }
                Text(
                    text = subtitleParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (!txn.isCategorized && !txn.isIgnored) RupayTheme.extra.warning else RupayTheme.extra.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$prefix${CurrencyFormatter.formatInr(txn.amountPaise)}",
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = DateFormatter.formatTime(txn.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = RupayTheme.extra.subtleText
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    emoji: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    RupayCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(text = emoji, fontSize = 22.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = RupayTheme.extra.subtleText
            )
        }
    }
}
