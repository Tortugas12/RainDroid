package com.raindroid.app.ui.studio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.data.repo.ShortcutIconStore
import com.raindroid.app.widget.WidgetBitmapMemory
import kotlinx.coroutines.launch

private val ShortcutTintChoices = listOf(
    "#38BDF8",
    "#60A5FA",
    "#A78BFA",
    "#10B981",
    "#F59E0B",
    "#F43F5E",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShortcutEditorDialog(
    onDismiss: () -> Unit,
    onSave: (label: String, uri: String, iconName: String, tintHex: String, customIconPath: String?) -> Unit,
    initialLabel: String = "",
    initialUri: String = "https://",
    initialIconName: String = "shortcut",
    initialTintHex: String = "#38BDF8",
    initialCustomIconPath: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEditing = initialLabel.isNotBlank()

    var label by rememberSaveable { mutableStateOf(initialLabel) }
    var uri by rememberSaveable { mutableStateOf(initialUri) }
    var iconName by rememberSaveable { mutableStateOf(initialIconName) }
    var tintHex by rememberSaveable { mutableStateOf(initialTintHex) }
    var customIconPath by rememberSaveable { mutableStateOf(initialCustomIconPath) }
    var isFetchingFavicon by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }

    fun cleanupTempIcon(path: String?) {
        if (!path.isNullOrBlank() && path != initialCustomIconPath) {
            ShortcutIconStore.deleteIcon(path)
        }
    }

    fun handleCancel() {
        cleanupTempIcon(customIconPath)
        onDismiss()
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { pickedUri ->
        if (pickedUri != null) {
            scope.launch {
                fetchError = null
                val imported = ShortcutIconStore.importFromUri(context, pickedUri)
                if (imported != null) {
                    cleanupTempIcon(customIconPath)
                    customIconPath = imported
                } else {
                    fetchError = "Couldn't load image — try another photo or vector icon"
                }
            }
        }
    }

    val previewBitmap = remember(customIconPath) {
        WidgetBitmapMemory.loadShortcutIconBitmap(customIconPath, sizePx = 96)
    }
    val tintColor = Color(ColorMath.parseHex(tintHex, 0xFF38BDF8.toInt()))
    val trimmedUri = uri.trim()
    val canFetchFavicon = !isFetchingFavicon &&
        trimmedUri.isNotEmpty() &&
        !trimmedUri.startsWith("intent:", ignoreCase = true) &&
        trimmedUri.removePrefix("https://").removePrefix("http://").contains('.')

    AlertDialog(
        onDismissRequest = ::handleCancel,
        title = { Text(text = if (isEditing) "Edit Shortcut" else "Add Shortcut") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(tintColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (previewBitmap != null && !previewBitmap.isRecycled) {
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = label.ifBlank { "Shortcut icon" },
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)),
                            )
                        } else {
                            Icon(
                                painter = painterResource(RainDroidIcons.byKey(iconName)),
                                contentDescription = label.ifBlank { "Shortcut icon" },
                                tint = tintColor,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (previewBitmap != null) "Custom Icon Active" else "Vector Icon",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = "Shown on Quick Dock cards & Smart Folder popup",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(text = "Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = uri,
                    onValueChange = {
                        uri = it
                        fetchError = null
                    },
                    label = { Text(text = "URL or intent:// URI") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ) {
                        Text(text = "Pick Image")
                    }
                    OutlinedButton(
                        enabled = canFetchFavicon,
                        onClick = {
                            scope.launch {
                                isFetchingFavicon = true
                                fetchError = null
                                val fetched = ShortcutIconStore.fetchFavicon(context, uri)
                                isFetchingFavicon = false
                                if (fetched != null) {
                                    cleanupTempIcon(customIconPath)
                                    customIconPath = fetched
                                } else {
                                    fetchError = "Couldn't fetch site icon — pick a gallery image or vector icon"
                                }
                            }
                        },
                    ) {
                        if (isFetchingFavicon) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(text = "Fetch Site Icon")
                    }
                    if (!customIconPath.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                cleanupTempIcon(customIconPath)
                                customIconPath = null
                                fetchError = null
                            },
                        ) {
                            Text(text = "Use Vector")
                        }
                    }
                }

                if (fetchError != null) {
                    Text(
                        text = fetchError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Text(text = "Accent Color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortcutTintChoices.forEach { hex ->
                        val chipColor = Color(ColorMath.parseHex(hex))
                        val selected = tintHex.equals(hex, ignoreCase = true)
                        Surface(
                            shape = CircleShape,
                            color = chipColor,
                            border = if (selected) BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface) else null,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { tintHex = hex },
                        ) {}
                    }
                }

                Text(text = "Built-In Icons", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RainDroidIcons.shortcutIconChoices.forEach { (key, resId) ->
                        val selected = customIconPath.isNullOrBlank() && iconName == key
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) tintColor.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = if (selected) BorderStroke(1.5.dp, tintColor) else null,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    cleanupTempIcon(customIconPath)
                                    customIconPath = null
                                    iconName = key
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(resId),
                                    contentDescription = key,
                                    tint = if (selected) tintColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = label.isNotBlank() && trimmedUri.isNotBlank(),
                onClick = { onSave(label.trim(), trimmedUri, iconName, tintHex, customIconPath) },
            ) {
                Text(text = if (isEditing) "Save" else "Add")
            }
        },
        dismissButton = {
            TextButton(onClick = ::handleCancel) { Text(text = "Cancel") }
        },
    )
}
