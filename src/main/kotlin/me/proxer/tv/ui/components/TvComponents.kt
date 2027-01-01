@file:Suppress("FunctionNaming")

package me.proxer.tv.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChip
import androidx.tv.material3.FilterChipDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.OutlinedButtonDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import me.proxer.app.R
import me.proxer.tv.ui.RecompositionDebug
import me.proxer.tv.ui.theme.ProxerRed
import me.proxer.tv.ui.theme.ProxerRedLight
import me.proxer.tv.ui.theme.ProxerSurfaceElevated
import me.proxer.tv.ui.theme.ProxerTextPrimary
import me.proxer.tv.ui.theme.TvDimens

val TvCardShape = RoundedCornerShape(12.dp)
private val TvButtonShape = RoundedCornerShape(10.dp)

@Composable
fun TvLoadingState(
    modifier: Modifier = Modifier,
    message: String? = null
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeWidth = 3.dp
        )
        if (message != null) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TvErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val retryRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { retryRequester.requestFocus() }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            colors = SurfaceDefaults.colors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Box(modifier = Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(28.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.tv_error_generic),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        TvPrimaryButton(
            text = stringResource(R.string.tv_retry),
            onClick = onRetry,
            icon = Icons.Default.Refresh,
            modifier = Modifier.focusRequester(retryRequester)
        )
    }
}

@Composable
fun TvEmptyState(
    message: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            colors = SurfaceDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        ) {
            Box(modifier = Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(28.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun TvPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = ButtonDefaults.shape(shape = TvButtonShape),
        colors = ButtonDefaults.colors(
            containerColor = ProxerRedLight,
            contentColor = Color.White,
            focusedContainerColor = ProxerRed,
            focusedContentColor = Color.White,
            pressedContainerColor = ProxerRed,
            pressedContentColor = Color.White,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        scale = ButtonDefaults.scale(scale = 1f, focusedScale = 1.06f),
        border = ButtonDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = TvButtonShape)
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun TvOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = OutlinedButtonDefaults.shape(shape = TvButtonShape),
        colors = OutlinedButtonDefaults.colors(
            containerColor = ProxerSurfaceElevated,
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = ProxerTextPrimary,
            focusedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
            pressedContainerColor = ProxerTextPrimary,
            pressedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        scale = OutlinedButtonDefaults.scale(scale = 1f, focusedScale = 1.06f),
        border = OutlinedButtonDefaults.border(
            border = Border(BorderStroke(1.dp, MaterialTheme.colorScheme.borderVariant), shape = TvButtonShape),
            focusedBorder = Border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), shape = TvButtonShape)
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun TvIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    IconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = IconButtonDefaults.shape(shape = TvButtonShape),
        colors = IconButtonDefaults.colors(
            containerColor = ProxerSurfaceElevated,
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = ProxerTextPrimary,
            focusedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
            pressedContainerColor = ProxerTextPrimary,
            pressedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        scale = IconButtonDefaults.scale(scale = 1f, focusedScale = 1.06f),
        border = IconButtonDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), shape = TvButtonShape)
        )
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(24.dp))
    }
}

@Composable
fun TvRefreshButton(
    refreshing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = { if (!refreshing) onClick() },
        modifier = modifier,
        shape = IconButtonDefaults.shape(shape = TvButtonShape),
        colors = IconButtonDefaults.colors(
            containerColor = ProxerSurfaceElevated,
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = ProxerTextPrimary,
            focusedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
            pressedContainerColor = ProxerTextPrimary,
            pressedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        scale = IconButtonDefaults.scale(scale = 1f, focusedScale = 1.06f),
        border = IconButtonDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), shape = TvButtonShape)
        )
    ) {
        if (refreshing) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = LocalContentColor.current,
                trackColor = LocalContentColor.current.copy(alpha = 0.25f),
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = stringResource(R.string.tv_refresh),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        shape = FilterChipDefaults.shape(shape = RoundedCornerShape(8.dp)),
        colors = FilterChipDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedContainerColor = ProxerTextPrimary,
            focusedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
            pressedContainerColor = ProxerTextPrimary,
            pressedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
            selectedContainerColor = ProxerRedLight,
            selectedContentColor = Color.White,
            focusedSelectedContainerColor = ProxerRed,
            focusedSelectedContentColor = Color.White,
            pressedSelectedContainerColor = ProxerRed,
            pressedSelectedContentColor = Color.White
        ),
        scale = FilterChipDefaults.scale(scale = 1f, focusedScale = 1.06f)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun TvBadge(
    text: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    val containerColor = if (highlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        ProxerSurfaceElevated
    }
    val contentColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        colors = SurfaceDefaults.colors(containerColor = containerColor, contentColor = contentColor)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun TvFocusableContainer(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = TvCardShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    focusedContainerColor: Color = ProxerSurfaceElevated,
    border: BorderStroke? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val focused = remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val focusedBorderColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .clip(shape)
            .onFocusChanged { focused.value = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .drawWithContent {
                val isFocused = focused.value
                val outline = shape.createOutline(size, layoutDirection, this)

                drawOutline(outline, color = if (isFocused) focusedContainerColor else containerColor)
                drawContent()

                val borderStroke = if (isFocused) BorderStroke(2.dp, focusedBorderColor) else border
                if (borderStroke != null) {
                    drawOutline(
                        outline = outline,
                        brush = borderStroke.brush,
                        style = Stroke(width = borderStroke.width.toPx() * 2f)
                    )
                }
            },
        content = content
    )
}

@Composable
fun TvPosterCard(
    title: String,
    imageUrl: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    badge: String? = null,
    width: Dp = 136.dp,
    fillWidth: Boolean = false
) {
    RecompositionDebug.track("PosterCard:$title")
    TvFocusableContainer(
        onClick = onClick,
        modifier = if (fillWidth) modifier.fillMaxWidth() else modifier.width(width)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (badge != null) {
                    TvBadge(
                        text = badge,
                        highlighted = true,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    )
                }
                if (progress != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(5.dp)
                            .background(Color.Black.copy(alpha = 0.62f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle?.takeIf { it.isNotBlank() } ?: " ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minLines = 1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    focusRequester: FocusRequester? = null,
    onSubmit: (() -> Unit)? = null,
    onFocusedChange: ((Boolean) -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Search,
    leadingIcon: ImageVector? = null
) {
    var focused by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    Row(
        modifier = modifier
            .background(
                if (focused) ProxerSurfaceElevated else MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(10.dp)
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.borderVariant,
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged {
                    if (focused != it.isFocused) {
                        focused = it.isFocused
                        onFocusedChange?.invoke(it.isFocused)
                    }
                }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) {
                        false
                    } else {
                        when (event.key) {
                            androidx.compose.ui.input.key.Key.DirectionCenter -> {
                                keyboardController?.show()
                                true
                            }
                            androidx.compose.ui.input.key.Key.Enter -> {
                                if (onSubmit != null) {
                                    onSubmit.invoke()
                                } else {
                                    keyboardController?.show()
                                }
                                true
                            }
                            androidx.compose.ui.input.key.Key.DirectionLeft ->
                                focusManager.moveFocus(FocusDirection.Left)
                            androidx.compose.ui.input.key.Key.DirectionRight ->
                                focusManager.moveFocus(FocusDirection.Right)
                            androidx.compose.ui.input.key.Key.DirectionUp ->
                                focusManager.moveFocus(FocusDirection.Up)
                            androidx.compose.ui.input.key.Key.DirectionDown ->
                                focusManager.moveFocus(FocusDirection.Down)
                            else -> false
                        }
                    }
                },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            visualTransformation = if (isPassword) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(
                onSearch = { onSubmit?.invoke() },
                onDone = { onSubmit?.invoke() }
            ),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
fun TvConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    focusConfirmInitially: Boolean = false
) {
    val initialFocusRequester = remember { FocusRequester() }

    TvDialogFrame(onDismiss = onDismiss) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(26.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.End)
        ) {
            TvOutlinedButton(
                text = dismissLabel,
                onClick = onDismiss,
                modifier = if (!focusConfirmInitially) {
                    Modifier.focusRequester(initialFocusRequester)
                } else {
                    Modifier
                }
            )
            TvPrimaryButton(
                text = confirmLabel,
                onClick = onConfirm,
                modifier = if (focusConfirmInitially) {
                    Modifier.focusRequester(initialFocusRequester)
                } else {
                    Modifier
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { initialFocusRequester.requestFocus() }
    }
}

@Composable
fun TvMessageDialog(
    title: String,
    message: String,
    buttonLabel: String = stringResource(R.string.tv_ok),
    onDismiss: () -> Unit
) {
    val buttonRequester = remember { FocusRequester() }

    TvDialogFrame(onDismiss = onDismiss) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(26.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TvPrimaryButton(
                text = buttonLabel,
                onClick = onDismiss,
                modifier = Modifier.focusRequester(buttonRequester)
            )
        }
    }

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { buttonRequester.requestFocus() }
    }
}

@Composable
fun TvChoiceDialog(
    title: String,
    options: List<String>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val firstRequester = remember { FocusRequester() }

    TvDialogFrame(onDismiss = onDismiss) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEachIndexed { index, option ->
                TvOutlinedButton(
                    text = option,
                    onClick = { onSelect(index) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (index == 0) Modifier.focusRequester(firstRequester) else Modifier)
                )
            }
            Spacer(Modifier.height(4.dp))
            TvOutlinedButton(
                text = stringResource(R.string.tv_cancel),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { firstRequester.requestFocus() }
    }
}

@Composable
internal fun TvDialogFrame(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(48.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180)),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.96f, animationSpec = tween(120))
            ) {
                Surface(
                    modifier = Modifier.widthIn(min = 440.dp, max = 640.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = SurfaceDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = Border(
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.borderVariant),
                        shape = MaterialTheme.shapes.large
                    )
                ) {
                    Column(modifier = Modifier.padding(horizontal = 28.dp, vertical = 26.dp), content = content)
                }
            }
        }
    }
}

@Composable
fun TvSectionHeader(title: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
