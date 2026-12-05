package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalMonochromePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * In-memory bounded icon cache so scrolling long installed-app lists never
 * decodes drawables repeatedly on the main thread (eliminates list scroll lag).
 */
private object AppIconMemoryCache {
    private val cache = LruCache<String, ImageBitmap>(180)

    fun get(packageName: String): ImageBitmap? = synchronized(cache) { cache.get(packageName) }

    fun put(packageName: String, bmp: ImageBitmap) {
        synchronized(cache) { cache.put(packageName, bmp) }
    }
}

enum class ChipTone {
    NEUTRAL,
    PRIMARY,
    SUCCESS,
    WARNING,
    DANGER,
    SUPPORT,
}

@Composable
fun AppBrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val palette = LocalMonochromePalette.current
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.primaryAccent, palette.secondaryAccent),
                ),
            )
            .border(1.5.dp, palette.primaryAccent.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.brand_logo),
            contentDescription = "Invisible Locker logo",
            modifier = Modifier
                .size(size - 4.dp)
                .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
fun MonochromeCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val containerColor = when {
        accentColor != null -> accentColor.copy(alpha = if (palette.isDark) 0.14f else 0.08f)
        elevated -> palette.elevatedSurface
        else -> palette.surface
    }
    val borderColor = when {
        accentColor != null -> accentColor.copy(alpha = 0.45f)
        elevated -> palette.primaryAccent.copy(alpha = 0.35f)
        else -> palette.divider
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                content = content,
            )
        }
    }
}

@Composable
fun StatusChip(
    label: String,
    icon: ImageVector,
    inverted: Boolean = false,
    tone: ChipTone = if (inverted) ChipTone.PRIMARY else ChipTone.NEUTRAL,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMonochromePalette.current
    val (targetBg, targetFg, targetBorder) = when (tone) {
        ChipTone.PRIMARY -> Triple(
            palette.primaryAccent,
            palette.onAccent,
            palette.primaryAccent,
        )
        ChipTone.SUCCESS -> Triple(
            palette.successAccent.copy(alpha = if (inverted) 1f else 0.16f),
            if (inverted) palette.onAccent else palette.successAccent,
            palette.successAccent,
        )
        ChipTone.WARNING -> Triple(
            palette.warningAccent.copy(alpha = if (inverted) 1f else 0.16f),
            if (inverted) palette.onAccent else palette.warningAccent,
            palette.warningAccent,
        )
        ChipTone.DANGER -> Triple(
            palette.dangerAccent.copy(alpha = if (inverted) 1f else 0.16f),
            if (inverted) palette.onAccent else palette.dangerAccent,
            palette.dangerAccent,
        )
        ChipTone.SUPPORT -> Triple(
            palette.supportAccent.copy(alpha = if (inverted) 1f else 0.16f),
            if (inverted) palette.onAccent else palette.supportAccent,
            palette.supportAccent,
        )
        ChipTone.NEUTRAL -> Triple(
            palette.elevatedSurface,
            palette.primaryText,
            palette.divider,
        )
    }

    val bg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chip_bg",
    )
    val fg by animateColorAsState(
        targetValue = targetFg,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chip_fg",
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, targetBorder.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AppPackageIcon(
    packageName: String,
    appLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val context = LocalContext.current
    val palette = LocalMonochromePalette.current
    var bitmap by remember(packageName) {
        mutableStateOf(AppIconMemoryCache.get(packageName))
    }

    LaunchedEffect(packageName) {
        if (bitmap == null) {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    val drawable = context.packageManager.getApplicationIcon(packageName)
                    drawableToBitmap(drawable).asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
            if (loaded != null) {
                AppIconMemoryCache.put(packageName, loaded)
                bitmap = loaded
            }
        }
    }

    val currentBmp = bitmap
    if (currentBmp != null) {
        Image(
            bitmap = currentBmp,
            contentDescription = "$appLabel icon",
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, palette.divider, RoundedCornerShape(10.dp)),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.elevatedSurface)
                .border(1.dp, palette.divider, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Apps,
                contentDescription = "$appLabel placeholder icon",
                tint = palette.secondaryAccent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap
    }
    val width = drawable.intrinsicWidth.takeIf { it in 1..256 } ?: 96
    val height = drawable.intrinsicHeight.takeIf { it in 1..256 } ?: 96
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String? = null,
    actionTestTag: String = "empty_action_button",
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMonochromePalette.current
    MonochromeCard(modifier = modifier, elevated = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.primaryAccent.copy(alpha = 0.16f))
                    .border(1.dp, palette.primaryAccent.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryText,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    modifier = Modifier.testTag(actionTestTag),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun VaultNameDialog(
    title: String,
    confirmLabel: String,
    initialValue: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    var name by remember(initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.primaryText,
        textContentColor = palette.secondaryText,
        title = {
            Text(title, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column {
                Text(
                    text = "Give this focus profile a clear name (1-40 characters).",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    singleLine = true,
                    label = { Text("Focus profile name") },
                    placeholder = { Text("e.g. Deep Study / Work") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primaryAccent,
                        unfocusedBorderColor = palette.divider,
                        focusedLabelColor = palette.primaryAccent,
                        unfocusedLabelColor = palette.secondaryText,
                        focusedTextColor = palette.primaryText,
                        unfocusedTextColor = palette.primaryText,
                        cursorColor = palette.primaryAccent,
                    ),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_vault_name_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = palette.onAccent,
                    disabledContainerColor = palette.divider,
                    disabledContentColor = palette.disabled,
                ),
            ) {
                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_vault_name_button"),
            ) {
                Text("Cancel", color = palette.secondaryText)
            }
        },
    )
}

@Composable
fun MonochromeDivider(modifier: Modifier = Modifier) {
    val palette = LocalMonochromePalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.divider),
    )
}

@Composable
fun MonochromePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color? = null,
) {
    val palette = LocalMonochromePalette.current
    val resolvedContainer = containerColor ?: palette.primaryAccent
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = resolvedContainer,
            contentColor = palette.onAccent,
            disabledContainerColor = palette.divider,
            disabledContentColor = palette.disabled,
        ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun MonochromeOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accentColor: Color? = null,
) {
    val palette = LocalMonochromePalette.current
    val tint = accentColor ?: palette.primaryAccent
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.25.dp, if (enabled) tint.copy(alpha = 0.7f) else palette.divider),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (enabled) tint else palette.disabled,
            disabledContentColor = palette.disabled,
        ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}
