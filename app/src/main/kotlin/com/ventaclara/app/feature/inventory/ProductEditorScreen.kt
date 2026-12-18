package com.ventaclara.app.feature.inventory

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.FormField
import com.ventaclara.app.feature.common.ProductPhoto
import com.ventaclara.core.designsystem.component.SectionHeader
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import com.ventaclara.core.domain.product.ProductError

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditorScreen(
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: ProductEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val f = state.form
    val context = LocalContext.current
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var newCategoryDialog by remember { mutableStateOf(false) }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { viewModel.onPhotoPicked(it) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) viewModel.onPhotoPicked(cameraUri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (viewModel.isNew) R.string.editor_new_title else R.string.editor_edit_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back)) }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // ---------- Foto ----------
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.Center) {
                        ProductPhoto(f.photoPath, contentDescription = stringResource(R.string.editor_photo), modifier = Modifier.size(112.dp))
                        if (state.processingPhoto) CircularProgressIndicator()
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Icon(Icons.Outlined.PhotoLibrary, null); Text(stringResource(R.string.editor_gallery), Modifier.padding(start = 8.dp)) }
                        OutlinedButton(
                            onClick = {
                                val file = viewModel.newCameraFile()
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                cameraUri = uri
                                takePhoto.launch(uri)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Icon(Icons.Outlined.PhotoCamera, null); Text(stringResource(R.string.editor_camera), Modifier.padding(start = 8.dp)) }
                    }
                }

                // ---------- Datos generales ----------
                SectionHeader(stringResource(R.string.editor_section_general))
                FormField(
                    f.name, { v -> viewModel.update { it.copy(name = v) } }, stringResource(R.string.editor_name),
                    error = when {
                        ProductError.NameRequired in state.errors -> stringResource(R.string.error_name_required)
                        ProductError.NameTooLong in state.errors -> stringResource(R.string.error_name_too_long)
                        else -> null
                    },
                    supporting = stringResource(R.string.editor_name_help),
                )
                FormField(
                    f.code, { v -> viewModel.update { it.copy(code = v.trim().uppercase()) } }, stringResource(R.string.editor_code),
                    supporting = stringResource(R.string.editor_code_help),
                    error = when {
                        ProductError.InvalidCode in state.errors -> stringResource(R.string.error_code_invalid)
                        ProductError.DuplicateCode in state.errors -> stringResource(R.string.error_code_duplicate)
                        else -> null
                    },
                    capitalization = KeyboardCapitalization.Characters,
                )
                Dropdown(
                    label = stringResource(R.string.editor_brand),
                    selected = state.brands.firstOrNull { it.id == f.brandId }?.name ?: stringResource(R.string.editor_no_brand),
                    options = listOf(null to stringResource(R.string.editor_no_brand)) + state.brands.map { it.id to it.name },
                    onSelect = { id -> viewModel.update { it.copy(brandId = id) } },
                )
                Dropdown(
                    label = stringResource(R.string.editor_category),
                    selected = state.categories.firstOrNull { it.id == f.categoryId }?.name ?: stringResource(R.string.editor_no_category),
                    options = listOf(null to stringResource(R.string.editor_no_category)) + state.categories.map { it.id to it.name },
                    onSelect = { id -> viewModel.update { it.copy(categoryId = id) } },
                    footer = { close ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_new_category)) },
                            leadingIcon = { Icon(Icons.Outlined.Add, null) },
                            onClick = { close(); newCategoryDialog = true },
                        )
                    },
                )
                FormField(
                    f.description, { v -> viewModel.update { it.copy(description = v) } },
                    stringResource(R.string.editor_description), singleLine = false, minLines = 2,
                )

                // ---------- Precios ----------
                SectionHeader(stringResource(R.string.editor_section_prices))
                FormField(
                    f.publicPrice, { v -> viewModel.update { it.copy(publicPrice = v) } }, stringResource(R.string.editor_public_price),
                    keyboardType = KeyboardType.Decimal, prefix = "$",
                    error = if ("publicPrice" in state.fieldErrors) stringResource(R.string.error_money) else null,
                )
                DiscountInfo(state)
                FormField(
                    f.productDiscount, { v -> viewModel.update { it.copy(productDiscount = v) } },
                    stringResource(R.string.editor_product_discount), keyboardType = KeyboardType.Decimal, suffix = "%",
                    supporting = stringResource(R.string.editor_product_discount_help),
                    error = if ("discount" in state.fieldErrors) stringResource(R.string.error_discount) else null,
                )
                FormField(
                    f.cost, { v -> viewModel.update { it.copy(cost = v, costEdited = true) } }, stringResource(R.string.editor_cost),
                    keyboardType = KeyboardType.Decimal, prefix = "$",
                    supporting = stringResource(if (f.costEdited) R.string.editor_cost_manual else R.string.editor_cost_auto),
                    error = if ("cost" in state.fieldErrors) stringResource(R.string.error_money) else null,
                )
                if (f.costEdited) {
                    TextButton(onClick = viewModel::useSuggestedCost) { Text(stringResource(R.string.editor_use_suggested_cost)) }
                }
                FormField(
                    f.salePrice, { v -> viewModel.update { it.copy(salePrice = v) } }, stringResource(R.string.editor_sale_price),
                    keyboardType = KeyboardType.Decimal, prefix = "$", supporting = stringResource(R.string.editor_sale_price_help),
                    error = if ("salePrice" in state.fieldErrors) stringResource(R.string.error_money) else null,
                )

                // ---------- Existencias ----------
                SectionHeader(stringResource(R.string.editor_section_stock))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.editor_has_variants), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.editor_has_variants_help), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = f.hasVariants, onCheckedChange = { on -> viewModel.update { it.copy(hasVariants = on) } })
                }
                val visibleVariants = if (f.hasVariants) f.variants else f.variants.take(1)
                visibleVariants.forEachIndexed { index, v ->
                    VariantEditor(
                        index = index, variant = v, showLabel = f.hasVariants,
                        canRemove = f.hasVariants && f.variants.size > 1 && (v.currentStock ?: 0) == 0,
                        isNew = v.id == null, fieldErrors = state.fieldErrors,
                        onChange = { nv -> viewModel.update { it.copy(variants = it.variants.toMutableList().also { l -> l[index] = nv }) } },
                        onRemove = { viewModel.update { it.copy(variants = it.variants.filterIndexed { i, _ -> i != index }) } },
                    )
                }
                if (f.hasVariants) {
                    TextButton(onClick = { viewModel.update { it.copy(variants = it.variants + VariantForm()) } }) {
                        Icon(Icons.Outlined.Add, null); Text(stringResource(R.string.editor_add_variant), Modifier.padding(start = 6.dp))
                    }
                }
                if (ProductError.DuplicateVariant in state.errors) {
                    Text(stringResource(R.string.error_variant_duplicate), color = MaterialTheme.colorScheme.error)
                }

                FormField(
                    f.notes, { v -> viewModel.update { it.copy(notes = v) } }, stringResource(R.string.editor_notes),
                    singleLine = false, minLines = 2,
                )
                Button(
                    onClick = { viewModel.save(onSaved) },
                    enabled = !state.saving && !state.processingPhoto,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) { Text(stringResource(R.string.action_save)) }
            }
        }
    }

    if (newCategoryDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newCategoryDialog = false },
            title = { Text(stringResource(R.string.editor_new_category)) },
            text = { FormField(name, { name = it }, stringResource(R.string.editor_category_name)) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { viewModel.addCategory(name); newCategoryDialog = false }) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = { TextButton(onClick = { newCategoryDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** Explica de dónde sale el costo sugerido, en un bloque dorado. */
@Composable
private fun DiscountInfo(state: EditorUiState) {
    val tone = Tone.GOLD.colors()
    Card(colors = CardDefaults.cardColors(containerColor = tone.container, contentColor = tone.onContainer), modifier = Modifier.fillMaxWidth()) {
        Text(
            if (state.effectiveDiscount != null && state.discountSource != null) {
                stringResource(R.string.editor_discount_applied, state.discountSource, state.effectiveDiscount.format())
            } else {
                stringResource(R.string.editor_discount_missing)
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun VariantEditor(
    index: Int,
    variant: VariantForm,
    showLabel: Boolean,
    canRemove: Boolean,
    isNew: Boolean,
    fieldErrors: Set<String>,
    onChange: (VariantForm) -> Unit,
    onRemove: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (showLabel) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FormField(
                        variant.label, { onChange(variant.copy(label = it)) }, stringResource(R.string.editor_variant_label),
                        supporting = stringResource(R.string.editor_variant_label_help), modifier = Modifier.weight(1f),
                    )
                    if (canRemove) {
                        IconButton(onClick = onRemove) { Icon(Icons.Outlined.Delete, stringResource(R.string.editor_remove_variant)) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isNew) {
                    FormField(
                        variant.quantity, { onChange(variant.copy(quantity = it.filter(Char::isDigit))) },
                        stringResource(R.string.editor_initial_stock), keyboardType = KeyboardType.Number,
                        error = if ("qty$index" in fieldErrors) stringResource(R.string.error_number) else null,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    OutlinedTextField(
                        value = variant.currentStock?.toString().orEmpty(), onValueChange = {}, readOnly = true, enabled = false,
                        label = { Text(stringResource(R.string.editor_current_stock)) },
                        supportingText = { Text(stringResource(R.string.editor_current_stock_help)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                FormField(
                    variant.minStock, { onChange(variant.copy(minStock = it.filter(Char::isDigit))) },
                    stringResource(R.string.editor_min_stock), keyboardType = KeyboardType.Number,
                    supporting = stringResource(R.string.editor_min_stock_help),
                    error = if ("min$index" in fieldErrors) stringResource(R.string.error_number) else null,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun Dropdown(
    label: String,
    selected: String,
    options: List<Pair<String?, String>>,
    onSelect: (String?) -> Unit,
    footer: (@Composable (close: () -> Unit) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(
            value = selected, onValueChange = {}, readOnly = true, label = { Text(label) },
            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
        )
        // Capa transparente: todo el campo abre la lista (más fácil de tocar).
        Box(
            Modifier.matchParentSize().clickable(role = Role.DropdownList, onClickLabel = label) { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onSelect(id); expanded = false })
            }
            footer?.invoke { expanded = false }
        }
    }
}
