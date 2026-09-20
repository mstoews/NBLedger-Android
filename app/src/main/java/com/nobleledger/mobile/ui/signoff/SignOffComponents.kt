package com.nobleledger.mobile.ui.signoff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nobleledger.mobile.data.model.AgingBill
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.theme.NobleAmber
import com.nobleledger.mobile.ui.theme.NobleBlue
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.formatDate

/** The approval state machine's four states, coloured consistently everywhere. */
@Composable
fun ApprovalStatusBadge(status: String, modifier: Modifier = Modifier) {
    val color = when (status) {
        "PENDING" -> NobleAmber
        "REVIEW" -> NobleBlue
        "APPROVED" -> NobleEmerald
        "DENIED" -> NobleWarn
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(modifier = modifier, shape = CircleShape, color = color.copy(alpha = 0.15f)) {
        Text(
            status,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** One bill in the sign-off queue, also used by the dashboard and Activity. */
@Composable
fun SignOffBillRow(
    bill: AgingBill,
    vendorName: String?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                bill.description.ifEmpty { "Bill ${bill.invoiceNumber}" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            ApprovalStatusBadge(bill.approvalStatus)
        }

        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(
                    vendorName ?: bill.vendorId,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                if (bill.invoiceNumber.isNotEmpty()) {
                    Text(
                        "Inv: ${bill.invoiceNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                MoneyText(
                    bill.amountValue,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (bill.dueDate.isNotEmpty()) {
                    Text(
                        "Due ${formatDate(bill.dueDate)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
