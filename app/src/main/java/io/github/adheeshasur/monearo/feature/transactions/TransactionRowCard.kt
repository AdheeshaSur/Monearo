package io.github.adheeshasur.monearo.feature.transactions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.formatting.DateFormatter
import io.github.adheeshasur.monearo.core.formatting.MoneyFormatter
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionType
import java.time.LocalDate
import java.util.Locale

data class TransactionListItem(
    val id: Long,
    val type: TransactionType,
    val categoryName: String,
    val isCategoryArchived: Boolean,
    val transactionDate: LocalDate,
    val formattedDate: String,
    val note: String?,
    val currencyCode: String,
    val formattedAmount: String,
)

fun Transaction.toTransactionListItem(
    category: Category?,
    locale: Locale,
): TransactionListItem {
    val signPrefix = when (type) {
        TransactionType.EXPENSE -> "-"
        TransactionType.INCOME -> "+"
    }
    return TransactionListItem(
        id = id,
        type = type,
        categoryName = category?.name.orEmpty(),
        isCategoryArchived = category?.isArchived == true,
        transactionDate = transactionDate,
        formattedDate = DateFormatter.formatMedium(transactionDate, locale),
        note = note?.takeIf { it.isNotBlank() },
        currencyCode = money.currencyCode,
        formattedAmount = "$signPrefix${MoneyFormatter.format(money, locale)}",
    )
}

/**
 * Shared transaction row card reused across Dashboard recent transactions and full History.
 */
@Composable
fun TransactionRowCard(
    item: TransactionListItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val editActionLabel = stringResource(id = R.string.transactions_edit_action_description)
    val typeLabel = when (item.type) {
        TransactionType.EXPENSE -> stringResource(id = R.string.transaction_type_expense)
        TransactionType.INCOME -> stringResource(id = R.string.transaction_type_income)
    }
    val amountColor = when (item.type) {
        TransactionType.INCOME -> MaterialTheme.colorScheme.primary
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
    }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(
                role = Role.Button,
                onClickLabel = editActionLabel,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = item.categoryName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.isCategoryArchived) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = stringResource(id = R.string.transaction_category_archived_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(
                        id = R.string.transactions_row_type_date,
                        typeLabel,
                        item.formattedDate,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (item.note != null) {
                    Text(
                        text = item.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.formattedAmount,
                    style = MaterialTheme.typography.titleMedium,
                    color = amountColor,
                )
                Text(
                    text = item.currencyCode,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
