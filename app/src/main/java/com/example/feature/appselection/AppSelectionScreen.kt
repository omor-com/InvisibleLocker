package com.example.feature.appselection

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.VaultSummary
import com.example.ui.components.AppPackageIcon
import com.example.ui.components.ChipTone
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalMonochromePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSelectionScreen(
    vault: VaultSummary?,
    installedApps: List<InstalledAppInfo>,
    isLoadingApps: Boolean,
    onRefreshApps: () -> Unit,
    onBack: () -> Unit,
    onSaveSelection: (List<Pair<String, String>>) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var showPackageDetails by remember { mutableStateOf(false) }

    val selectedMap = remember(vault?.id) {
        mutableStateMapOf<String, String>().apply {
            vault?.apps?.forEach { put(it.packageName, it.appLabel) }
        }
    }

    LaunchedEffect(Unit) {
        if (installedApps.isEmpty()) {
            onRefreshApps()
        }
    }

    val filteredApps = remember(installedApps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        installedApps
            .filter { app ->
                q.isEmpty() ||
                    app.label.lowercase().contains(q) ||
                    app.packageName.lowercase().contains(q)
            }
            .sortedBy { it.label.lowercase() }
    }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Select Allowed Apps", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${selectedMap.size} allowed during session",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.successAccent,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("app_selection_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.primaryText,
                    navigationIconContentColor = palette.primaryText,
                ),
            )
        },
        bottomBar = {
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.divider),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MonochromePrimaryButton(
                        text = "Save Allowlist (${selectedMap.size})",
                        onClick = {
                            val pairs = selectedMap.entries
                                .map { it.key to it.value }
                                .sortedBy { it.second.lowercase() }
                            onSaveSelection(pairs)
                        },
                        icon = Icons.Outlined.Check,
                        enabled = vault?.isEditable == true,
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .testTag("save_app_selection_button"),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(palette.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        placeholder = { Text("Search apps you want to ALLOW") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_search_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primaryAccent,
                            unfocusedBorderColor = palette.divider,
                            focusedTextColor = palette.primaryText,
                            unfocusedTextColor = palette.primaryText,
                            cursorColor = palette.primaryAccent,
                        ),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Check ONLY the apps you want to USE during this focus session. Unselected apps & Settings stay locked. Calls, Wi-Fi, Bluetooth & Data stay open automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    filteredApps
                                        .filter { it.isEligibleForBlocking }
                                        .forEach { selectedMap[it.packageName] = it.label }
                                },
                                modifier = Modifier.testTag("select_all_eligible_button"),
                            ) {
                                Text(strings.selectAllEligible, color = palette.primaryAccent)
                            }
                            TextButton(
                                onClick = { selectedMap.clear() },
                                modifier = Modifier.testTag("deselect_all_button"),
                            ) {
                                Text(strings.deselectAll, color = palette.secondaryText)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "IDs",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(
                                checked = showPackageDetails,
                                onCheckedChange = { showPackageDetails = it },
                                modifier = Modifier.testTag("toggle_package_details"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onAccent,
                                    checkedTrackColor = palette.primaryAccent,
                                    uncheckedThumbColor = palette.secondaryText,
                                    uncheckedTrackColor = palette.elevatedSurface,
                                    uncheckedBorderColor = palette.divider,
                                ),
                            )
                        }
                    }
                }

                if (isLoadingApps) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = palette.primaryAccent)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            val canSelect = app.isEligibleForBlocking
                            val isSelected = selectedMap.containsKey(app.packageName)

                            Surface(
                                onClick = {
                                    if (canSelect) {
                                        if (isSelected) {
                                            selectedMap.remove(app.packageName)
                                        } else {
                                            selectedMap[app.packageName] = app.label
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("app_select_row_${app.packageName}"),
                                shape = MaterialTheme.shapes.small,
                                color = if (isSelected) palette.elevatedSurface else palette.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) palette.successAccent else palette.divider,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AppPackageIcon(
                                        packageName = app.packageName,
                                        appLabel = app.label,
                                        size = 40.dp,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (canSelect) palette.primaryText else palette.disabled,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (showPackageDetails) {
                                            Text(
                                                text = app.packageName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (!app.isEligibleForBlocking) {
                                            Text(
                                                text = app.ineligibilityReason ?: "Auto-handled by system guard",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.disabled,
                                            )
                                        } else if (isSelected) {
                                            Text(
                                                text = "Allowed while session is active",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.successAccent,
                                            )
                                        } else if (app.assignedVaultNames.isNotEmpty()) {
                                            Text(
                                                text = "In: ${app.assignedVaultNames.joinToString()}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.secondaryText,
                                            )
                                        } else {
                                            Text(
                                                text = "Tap to allow during focus",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.secondaryText,
                                            )
                                        }
                                    }
                                    if (canSelect) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                if (checked) {
                                                    selectedMap[app.packageName] = app.label
                                                } else {
                                                    selectedMap.remove(app.packageName)
                                                }
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = palette.successAccent,
                                                checkmarkColor = palette.onAccent,
                                                uncheckedColor = palette.secondaryText,
                                            ),
                                        )
                                    } else {
                                        StatusChip(
                                            label = "Auto",
                                            icon = Icons.Outlined.Info,
                                            tone = ChipTone.PRIMARY,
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
}
