package com.ventaclara.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.ventaclara.app.feature.common.FormField
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import com.ventaclara.core.domain.pricing.BasisPoints
import com.ventaclara.core.domain.pricing.DiscountTier
import com.ventaclara.core.domain.pricing.SellerBrandSettings
import com.ventaclara.app.BuildConfigInfo
import com.ventaclara.app.R
import com.ventaclara.core.domain.sales.AllocationStrategy
import com.ventaclara.core.data.preferences.AppearancePreference

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val tiers by viewModel.tiers.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allocation by viewModel.allocation.collectAsStateWithLifecycle()
    SettingsContent(
        appearance = appearance, onAppearanceChange = viewModel::setAppearance, onBack = onBack,
        discount = {
            DiscountSection(tiers, settings, viewModel::selectTier, viewModel::setCustomDiscount)
            AllocationSection(allocation, viewModel::setAllocation)
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    appearance: AppearancePreference,
    onAppearanceChange: (AppearancePreference) -> Unit,
    onBack: () -> Unit,
    discount: @Composable () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            discount()
            Text(
                stringResource(R.string.settings_appearance),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Column(Modifier.selectableGroup()) {
                AppearancePreference.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .selectable(
                                selected = option == appearance,
                                onClick = { onAppearanceChange(option) },
                                role = Role.RadioButton,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = option == appearance, onClick = null)
                        Text(stringResource(option.label()), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            Text(
                stringResource(R.string.settings_text_size_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp).semantics { heading() },
            )
            Text(
                stringResource(R.string.settings_text_size_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.about_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp).semantics { heading() },
            )
            Text(
                stringResource(R.string.about_body, BuildConfigInfo.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun AppearancePreference.label(): Int = when (this) {
    AppearancePreference.SYSTEM -> R.string.settings_appearance_system
    AppearancePreference.LIGHT -> R.string.settings_appearance_light
    AppearancePreference.DARK -> R.string.settings_appearance_dark
}

/**
 * "Mi descuento NICE": la vendedora elige su nivel del plan de carrera o escribe
 * un descuento propio. Con eso la app sugiere el costo de cada pieza.
 */
@Composable
private fun DiscountSection(
    tiers: List<DiscountTier>,
    settings: SellerBrandSettings?,
    onSelectTier: (String?) -> Unit,
    onCustom: (BasisPoints?) -> Unit,
) {
    var custom by remember(settings?.customDiscount) {
        mutableStateOf(settings?.customDiscount?.let { (it.value / 100.0).toString().removeSuffix(".0") }.orEmpty())
    }
    val tone = Tone.GOLD.colors()
    Card(
        colors = CardDefaults.cardColors(containerColor = tone.container, contentColor = tone.onContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.settings_discount_title), style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.settings_discount_body), style = MaterialTheme.typography.bodyMedium)
            Column(Modifier.selectableGroup()) {
                tiers.forEach { tier ->
                    val selected = settings?.customDiscount == null && settings?.tierId == tier.id
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .selectable(selected = selected, onClick = { onSelectTier(tier.id) }, role = Role.RadioButton),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Column(Modifier.weight(1f)) {
                            Text("${tier.name} · ${tier.discount.format()}", style = MaterialTheme.typography.bodyLarge)
                            tier.requirement?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FormField(
                    custom, { custom = it }, stringResource(R.string.settings_discount_custom),
                    keyboardType = KeyboardType.Decimal, suffix = "%", modifier = Modifier.weight(1f),
                    error = if (custom.isNotBlank() && BasisPoints.parse(custom) == null) stringResource(R.string.error_discount) else null,
                )
                TextButton(
                    enabled = custom.isBlank() || BasisPoints.parse(custom) != null,
                    onClick = { onCustom(BasisPoints.parse(custom).takeIf { custom.isNotBlank() }) },
                ) { Text(stringResource(R.string.action_apply)) }
            }
            Text(stringResource(R.string.settings_discount_source), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Cómo se reparte un abono general entre las piezas de una venta (README §16.2). */
@Composable
private fun AllocationSection(selected: AllocationStrategy, onSelect: (AllocationStrategy) -> Unit) {
    Text(
        stringResource(R.string.settings_allocation_title),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 16.dp).semantics { heading() },
    )
    Text(
        stringResource(R.string.settings_allocation_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column(Modifier.selectableGroup().padding(bottom = 16.dp)) {
        listOf(
            AllocationStrategy.PROPORTIONAL to R.string.allocation_proportional,
            AllocationStrategy.SMALLEST_FIRST to R.string.allocation_smallest,
            AllocationStrategy.IN_ORDER to R.string.allocation_in_order,
        ).forEach { (option, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .selectable(selected = option == selected, onClick = { onSelect(option) }, role = Role.RadioButton),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(selected = option == selected, onClick = null)
                Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
