package com.servicescout.app.ui.admin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.repository.AdminCategory
import com.servicescout.app.data.repository.FakeAdminRepository
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CategoryIcon
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.ListRow
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import kotlinx.coroutines.runBlocking
import kotlin.math.roundToLong

/** Category being edited in the sheet; id == null means a new category. */
private data class CategoryDraft(val id: String?, val name: String, val description: String, val price: String)

@Composable
fun AdminCategoriesScreen(onBack: () -> Unit) {
    val viewModel: AdminViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    val savedText = stringResource(R.string.toast_saved)
    var draft by remember { mutableStateOf<CategoryDraft?>(null) }
    var saveFailed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.load() }

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.categories), onBack = onBack)
            when {
                state.categories.isEmpty() && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                state.categories.isEmpty() && state.error != null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> CategoriesContent(
                    categories = state.categories,
                    onAdd = { draft = CategoryDraft(null, "", "", "") },
                    onEdit = { c ->
                        draft = CategoryDraft(c.category.id, c.category.name, c.category.description.orEmpty(), c.category.basePrice.roundToLong().toString())
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp))
    }

    draft?.let { d ->
        val nameTaken = state.categories.any { it.category.id != d.id && it.category.name.equals(d.name.trim(), ignoreCase = true) }
        ConfirmSheet(
            title = stringResource(if (d.id == null) R.string.add_category else R.string.edit_category),
            confirmText = stringResource(R.string.save),
            confirmEnabled = d.name.isNotBlank() && !nameTaken && (d.price.toDoubleOrNull() ?: 0.0) > 0,
            loading = state.isActing,
            onConfirm = {
                viewModel.saveCategory(d.id, d.name.trim(), d.description.trim().ifBlank { null }, d.price.toDouble()) { ok ->
                    saveFailed = !ok
                    if (ok) { draft = null; toastState.show(savedText, ToastTone.Primary) }
                }
            },
            onDismiss = { draft = null; saveFailed = false },
        ) {
            InputField(d.name, { draft = d.copy(name = it); saveFailed = false }, label = stringResource(R.string.field_name),
                error = if (nameTaken) stringResource(R.string.category_name_taken) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            Spacer(Modifier.height(14.dp))
            InputField(d.description, { draft = d.copy(description = it) }, label = stringResource(R.string.field_description),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            Spacer(Modifier.height(14.dp))
            InputField(
                d.price,
                { input -> draft = d.copy(price = input.filter { it.isDigit() }.take(9)) },
                label = stringResource(R.string.field_base_price),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            if (saveFailed) {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.toast_action_failed), style = AppType.Label, color = AppColors.Ember[0])
            }
        }
    }
}

/** AD6 Categories: list with base price and technician count; tap to edit, "Add category" for a new one. */
@Composable
private fun CategoriesContent(
    categories: List<AdminCategory>,
    onAdd: () -> Unit,
    onEdit: (AdminCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin)) {
        Spacer(Modifier.height(8.dp))
        PillButton(stringResource(R.string.add_category), onAdd, kind = ButtonKind.Secondary, size = ButtonSize.Small, leadingIcon = Icons.Rounded.Add)
        Spacer(Modifier.height(16.dp))
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            categories.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                ListRow(
                    title = item.category.name,
                    subtitle = item.category.description,
                    leading = { CategoryIcon(item.category.name, size = 40.dp) },
                    meta = {
                        Text(
                            pluralStringResource(R.plurals.category_meta, item.technicianCount, Formatters.rupiah(item.category.basePrice), item.technicianCount),
                            style = AppType.Micro.copy(fontSize = 12.sp),
                            color = AppColors.InkPrimary,
                        )
                    },
                    trailing = { Text("›", style = AppType.Title, color = AppColors.InkTertiary) },
                    onClick = { onEdit(item) },
                )
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun CategoriesPreview() {
    val categories = runBlocking { FakeAdminRepository().categories() }
    Column(Modifier.canvasBackground()) { CategoriesContent(categories, {}, {}) }
}
