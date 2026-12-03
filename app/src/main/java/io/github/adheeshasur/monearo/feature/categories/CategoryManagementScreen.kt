package io.github.adheeshasur.monearo.feature.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.TransactionType

@Composable
fun CategoryManagementScreen(
    viewModel: CategoryManagementViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CategoryManagementContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectType = viewModel::selectType,
        onOpenCreateDialog = viewModel::openCreateDialog,
        onOpenRenameDialog = viewModel::openRenameDialog,
        onDialogNameChanged = viewModel::onDialogNameChanged,
        onSubmitDialogName = viewModel::submitDialogName,
        onRequestArchive = viewModel::openArchiveConfirmation,
        onConfirmArchive = viewModel::confirmArchive,
        onRestoreCategory = viewModel::restoreCategory,
        onRequestDelete = viewModel::openDeleteConfirmation,
        onConfirmDelete = viewModel::confirmSafeDelete,
        onDismissDialog = viewModel::dismissDialog,
        onDismissFeedback = viewModel::dismissFeedback,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManagementContent(
    uiState: CategoryManagementUiState,
    onNavigateBack: () -> Unit,
    onSelectType: (TransactionType) -> Unit,
    onOpenCreateDialog: () -> Unit,
    onOpenRenameDialog: (Category) -> Unit,
    onDialogNameChanged: (String) -> Unit,
    onSubmitDialogName: () -> Unit,
    onRequestArchive: (Category) -> Unit,
    onConfirmArchive: () -> Unit,
    onRestoreCategory: (Category) -> Unit,
    onRequestDelete: (Category) -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDialog: () -> Unit,
    onDismissFeedback: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RenderCategoryDialogs(
        dialogState = uiState.dialogState,
        onDialogNameChanged = onDialogNameChanged,
        onSubmitDialogName = onSubmitDialogName,
        onConfirmArchive = onConfirmArchive,
        onConfirmDelete = onConfirmDelete,
        onDismissDialog = onDismissDialog,
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = {
                    Text(text = stringResource(id = R.string.categories_title))
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back),
                            contentDescription = stringResource(id = R.string.nav_back),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenCreateDialog,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_add),
                        contentDescription = null,
                    )
                    Text(text = stringResource(id = R.string.categories_add))
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
            ) {
                CategoryTypeSelector(
                    selectedType = uiState.selectedType,
                    onSelectType = onSelectType,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )

                val feedback = uiState.feedback
                if (feedback != null) {
                    CategoryFeedbackBanner(
                        feedback = feedback,
                        onDismiss = onDismissFeedback,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }

                when (val content = uiState.contentState) {
                    CategoryManagementContentState.Loading -> {
                        val loadingLabel = stringResource(id = R.string.categories_loading)
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.semantics {
                                        contentDescription = loadingLabel
                                    },
                                )
                                Text(
                                    text = loadingLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    CategoryManagementContentState.Error -> {
                        CategoryErrorCard(
                            onRetry = onRetry,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        )
                    }

                    is CategoryManagementContentState.Data -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item(key = "active_header") {
                                Text(
                                    text = stringResource(
                                        id = R.string.categories_section_active,
                                        content.activeCategories.size,
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .padding(top = 4.dp, bottom = 2.dp)
                                        .semantics { heading() },
                                )
                            }

                            if (content.activeCategories.isEmpty()) {
                                item(key = "active_empty") {
                                    Text(
                                        text = stringResource(id = R.string.categories_active_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                    )
                                }
                            } else {
                                items(
                                    items = content.activeCategories,
                                    key = { "active_${it.id}" },
                                ) { category ->
                                    CategoryItemCard(
                                        category = category,
                                        onRename = { onOpenRenameDialog(category) },
                                        onArchive = { onRequestArchive(category) },
                                        onRestore = { onRestoreCategory(category) },
                                        onDelete = { onRequestDelete(category) },
                                    )
                                }
                            }

                            item(key = "archived_header") {
                                Text(
                                    text = stringResource(
                                        id = R.string.categories_section_archived,
                                        content.archivedCategories.size,
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .padding(top = 12.dp, bottom = 2.dp)
                                        .semantics { heading() },
                                )
                            }

                            if (content.archivedCategories.isEmpty()) {
                                item(key = "archived_empty") {
                                    Text(
                                        text = stringResource(id = R.string.categories_archived_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 4.dp),
                                    )
                                }
                            } else {
                                items(
                                    items = content.archivedCategories,
                                    key = { "archived_${it.id}" },
                                ) { category ->
                                    CategoryItemCard(
                                        category = category,
                                        onRename = { onOpenRenameDialog(category) },
                                        onArchive = { onRequestArchive(category) },
                                        onRestore = { onRestoreCategory(category) },
                                        onDelete = { onRequestDelete(category) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTypeSelector(
    selectedType: TransactionType,
    onSelectType: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val types = TransactionType.entries
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        types.forEachIndexed { index, type ->
            SegmentedButton(
                selected = selectedType == type,
                onClick = { onSelectType(type) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = types.size),
                label = {
                    Text(
                        text = when (type) {
                            TransactionType.EXPENSE ->
                                stringResource(id = R.string.transaction_type_expense)
                            TransactionType.INCOME ->
                                stringResource(id = R.string.transaction_type_income)
                        },
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryItemCard(
    category: Category,
    onRename: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val renameCd = stringResource(id = R.string.categories_action_rename_cd, category.name)
    val archiveCd = stringResource(id = R.string.categories_action_archive_cd, category.name)
    val restoreCd = stringResource(id = R.string.categories_action_restore_cd, category.name)
    val deleteCd = stringResource(id = R.string.categories_action_delete_cd, category.name)

    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                if (category.isArchived) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = stringResource(id = R.string.transaction_category_archived_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                } else if (category.isDefault) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = stringResource(id = R.string.categories_default_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                TextButton(
                    onClick = onRename,
                    modifier = Modifier.semantics { contentDescription = renameCd },
                ) {
                    Text(text = stringResource(id = R.string.categories_action_rename))
                }

                if (category.isArchived) {
                    TextButton(
                        onClick = onRestore,
                        modifier = Modifier.semantics { contentDescription = restoreCd },
                    ) {
                        Text(text = stringResource(id = R.string.categories_action_restore))
                    }
                } else {
                    TextButton(
                        onClick = onArchive,
                        modifier = Modifier.semantics { contentDescription = archiveCd },
                    ) {
                        Text(text = stringResource(id = R.string.categories_action_archive))
                    }
                }

                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.semantics { contentDescription = deleteCd },
                ) {
                    Text(text = stringResource(id = R.string.categories_action_delete))
                }
            }
        }
    }
}

@Composable
private fun CategoryFeedbackBanner(
    feedback: CategoryFeedback,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = when (feedback) {
        is CategoryFeedback.Created ->
            stringResource(id = R.string.categories_feedback_created, feedback.categoryName)
        is CategoryFeedback.Renamed ->
            stringResource(id = R.string.categories_feedback_renamed, feedback.categoryName)
        is CategoryFeedback.Archived ->
            stringResource(id = R.string.categories_feedback_archived, feedback.categoryName)
        is CategoryFeedback.Restored ->
            stringResource(id = R.string.categories_feedback_restored, feedback.categoryName)
        is CategoryFeedback.Deleted ->
            stringResource(id = R.string.categories_feedback_deleted, feedback.categoryName)
        is CategoryFeedback.ArchivedBecauseInUse ->
            stringResource(id = R.string.categories_feedback_archived_in_use, feedback.categoryName)
        is CategoryFeedback.DuplicateOnRestore ->
            stringResource(id = R.string.categories_feedback_duplicate_restore, feedback.categoryName)
        CategoryFeedback.ActionFailed ->
            stringResource(id = R.string.categories_feedback_action_failed)
    }

    val containerColor = if (feedback.isWarningOrError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (feedback.isWarningOrError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_close),
                    contentDescription = stringResource(id = R.string.categories_feedback_dismiss),
                    tint = contentColor,
                )
            }
        }
    }
}

@Composable
private fun CategoryErrorCard(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(id = R.string.categories_error_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = stringResource(id = R.string.categories_error_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Button(onClick = onRetry) {
                Text(text = stringResource(id = R.string.cta_retry))
            }
        }
    }
}

@Composable
private fun RenderCategoryDialogs(
    dialogState: CategoryDialogState?,
    onDialogNameChanged: (String) -> Unit,
    onSubmitDialogName: () -> Unit,
    onConfirmArchive: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDialog: () -> Unit,
) {
    when (dialogState) {
        null -> Unit
        is CategoryDialogState.Create -> {
            val titleRes = when (dialogState.type) {
                TransactionType.EXPENSE -> R.string.categories_create_expense_title
                TransactionType.INCOME -> R.string.categories_create_income_title
            }
            CategoryNameDialog(
                title = stringResource(id = titleRes),
                confirmLabel = stringResource(id = R.string.categories_create_confirm),
                nameInput = dialogState.nameInput,
                error = dialogState.error,
                isSubmitting = dialogState.isSubmitting,
                onNameChanged = onDialogNameChanged,
                onConfirm = onSubmitDialogName,
                onDismiss = onDismissDialog,
            )
        }

        is CategoryDialogState.Rename -> {
            CategoryNameDialog(
                title = stringResource(id = R.string.categories_rename_title),
                confirmLabel = stringResource(id = R.string.categories_rename_confirm),
                nameInput = dialogState.nameInput,
                error = dialogState.error,
                isSubmitting = dialogState.isSubmitting,
                onNameChanged = onDialogNameChanged,
                onConfirm = onSubmitDialogName,
                onDismiss = onDismissDialog,
            )
        }

        is CategoryDialogState.ConfirmArchive -> {
            AlertDialog(
                onDismissRequest = onDismissDialog,
                title = {
                    Text(text = stringResource(id = R.string.categories_archive_dialog_title))
                },
                text = {
                    Text(
                        text = stringResource(
                            id = R.string.categories_archive_dialog_body,
                            dialogState.category.name,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = onConfirmArchive,
                        enabled = !dialogState.isSubmitting,
                    ) {
                        Text(text = stringResource(id = R.string.categories_archive_confirm))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismissDialog,
                        enabled = !dialogState.isSubmitting,
                    ) {
                        Text(text = stringResource(id = R.string.transaction_date_picker_cancel))
                    }
                },
            )
        }

        is CategoryDialogState.ConfirmSafeDelete -> {
            AlertDialog(
                onDismissRequest = onDismissDialog,
                title = {
                    Text(text = stringResource(id = R.string.categories_delete_dialog_title))
                },
                text = {
                    Text(
                        text = stringResource(
                            id = R.string.categories_delete_dialog_body,
                            dialogState.category.name,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = onConfirmDelete,
                        enabled = !dialogState.isSubmitting,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Text(text = stringResource(id = R.string.categories_delete_confirm))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismissDialog,
                        enabled = !dialogState.isSubmitting,
                    ) {
                        Text(text = stringResource(id = R.string.transaction_date_picker_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun CategoryNameDialog(
    title: String,
    confirmLabel: String,
    nameInput: String,
    error: CategoryNameError?,
    isSubmitting: Boolean,
    onNameChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val errorText = when (error) {
        CategoryNameError.BLANK -> stringResource(id = R.string.categories_error_blank)
        CategoryNameError.DUPLICATE_ACTIVE -> stringResource(id = R.string.categories_error_duplicate)
        CategoryNameError.SAVE_FAILED -> stringResource(id = R.string.categories_error_save_failed)
        null -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            OutlinedTextField(
                value = nameInput,
                onValueChange = onNameChanged,
                enabled = !isSubmitting,
                singleLine = true,
                isError = errorText != null,
                label = {
                    Text(text = stringResource(id = R.string.categories_name_label))
                },
                supportingText = if (errorText != null) {
                    { Text(text = errorText) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onConfirm() },
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !isSubmitting,
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
            ) {
                Text(text = stringResource(id = R.string.transaction_date_picker_cancel))
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun CategoryManagementContentPreview() {
    MonearoTheme {
        CategoryManagementContent(
            uiState = CategoryManagementUiState(
                selectedType = TransactionType.EXPENSE,
                contentState = CategoryManagementContentState.Data(
                    activeCategories = listOf(
                        Category(1L, "Groceries", TransactionType.EXPENSE, false, "expense_groceries", 1L, 1L),
                        Category(2L, "Coffee", TransactionType.EXPENSE, false, null, 1L, 1L),
                    ),
                    archivedCategories = listOf(
                        Category(3L, "Old Dining", TransactionType.EXPENSE, true, null, 1L, 1L),
                    ),
                ),
            ),
            onNavigateBack = {},
            onSelectType = {},
            onOpenCreateDialog = {},
            onOpenRenameDialog = {},
            onDialogNameChanged = {},
            onSubmitDialogName = {},
            onRequestArchive = {},
            onConfirmArchive = {},
            onRestoreCategory = {},
            onRequestDelete = {},
            onConfirmDelete = {},
            onDismissDialog = {},
            onDismissFeedback = {},
            onRetry = {},
        )
    }
}
