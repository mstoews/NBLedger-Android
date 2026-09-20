package com.nobleledger.mobile.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nobleledger.mobile.ui.theme.NobleAmberSoft
import com.nobleledger.mobile.ui.theme.NobleAmberText
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleEmeraldSoft
import com.nobleledger.mobile.ui.theme.NobleHeroGradient
import com.nobleledger.mobile.ui.theme.NobleRadius
import com.nobleledger.mobile.ui.theme.NobleWarnSoft
import com.nobleledger.mobile.ui.theme.NobleWarnText
import com.nobleledger.mobile.util.currencyFormat

/**
 * Shared NobleLedger UI primitives, ported from `Theme/NobleKit.swift` — the
 * repeated pieces every screen uses. All colours come from the theme tokens;
 * surfaces use semantic Material colours so dark mode comes for free.
 */

/** Every amount in the app renders through this. */
@Composable
fun MoneyText(
    amount: Double,
    modifier: Modifier = Modifier,
    currency: String = "USD",
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1,
) {
    Text(
        text = currencyFormat(amount, currency),
        modifier = modifier,
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        fontWeight = fontWeight,
        maxLines = maxLines,
    )
}

/**
 * Rounded card surface: the elevated surface colour in both themes, with the
 * hairline shadow the design system specifies.
 */
@Composable
fun NobleCard(
    modifier: Modifier = Modifier,
    padding: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(1.dp, RoundedCornerShape(NobleRadius.card), clip = false),
        shape = RoundedCornerShape(NobleRadius.card),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

/** Grouped-section header: small, semibold, secondary, uppercase. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Small status capsule (Open / Overdue / Paid / DRAFT…). */
@Composable
fun StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = NobleAmberText,
    background: Color = NobleAmberSoft,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = background,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun OverduePill(text: String, modifier: Modifier = Modifier) =
    StatusPill(text, modifier, NobleWarnText, NobleWarnSoft)

@Composable
fun OpenPill(text: String, modifier: Modifier = Modifier) =
    StatusPill(text, modifier, NobleAmberText, NobleAmberSoft)

@Composable
fun SuccessPill(text: String, modifier: Modifier = Modifier) =
    StatusPill(text, modifier, NobleEmerald, NobleEmeraldSoft)

/**
 * Emerald-gradient hero card: kicker label, large tabular figure and a caption
 * row underneath.
 */
@Composable
fun MetricHero(
    label: String,
    value: Double,
    modifier: Modifier = Modifier,
    currency: String = "USD",
    sub: @Composable () -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(NobleRadius.hero), clip = false)
            .background(NobleHeroGradient, RoundedCornerShape(NobleRadius.hero))
            .padding(20.dp),
    ) {
        Column {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
                color = Color.White.copy(alpha = 0.8f),
            )
            Text(
                text = currencyFormat(value, currency),
                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
            Spacer(Modifier.padding(top = 2.dp))
            sub()
        }
    }
}

/** Key/value meta row for detail screens. Empty values render as an em dash. */
@Composable
fun DetailRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Color.Unspecified,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f).width(8.dp))
        Text(
            text = value.ifEmpty { "—" },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            textAlign = TextAlign.End,
        )
    }
}

/** A small round tone dot, used to key a tile or list row to a fund or state. */
@Composable
fun ToneDot(color: Color, size: androidx.compose.ui.unit.Dp = 8.dp) {
    Box(
        Modifier
            .size(size)
            .background(color, CircleShape)
    )
}

/** The two-up tile the dashboard uses for open payables and receivables. */
@Composable
fun OpenItemTile(
    label: String,
    amount: Double,
    sub: String,
    tone: Color,
    modifier: Modifier = Modifier,
) {
    NobleCard(modifier = modifier, padding = 14.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ToneDot(tone)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        MoneyText(
            amount = amount,
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
