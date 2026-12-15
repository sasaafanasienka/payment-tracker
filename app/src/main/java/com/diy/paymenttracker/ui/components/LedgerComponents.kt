package com.diy.paymenttracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diy.paymenttracker.ui.theme.LedgerColors
import com.diy.paymenttracker.ui.theme.LedgerShapes
import com.diy.paymenttracker.ui.theme.LedgerText

/** Indigo header with 28dp bottom corners; it sits behind the status bar, as the mockups show. */
@Composable
fun LedgerHeader(
    title: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(LedgerShapes.HeaderBottom)
            .background(LedgerColors.Primary)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 44.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) { leading() }
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = LedgerText.Header,
                color = LedgerColors.OnPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (action != null) {
                Spacer(modifier = Modifier.width(8.dp))
                action()
            }
        }
        content()
    }
}

/** 36dp translucent circle on the indigo header (`.icon-btn` in the mockup). */
@Composable
fun LedgerIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(LedgerShapes.Full)
            .background(Color.White.copy(alpha = 0.14f))
            // A disabled icon must announce itself as disabled, not promise an action it drops.
            .semantics { if (!enabled) disabled() }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** 56dp white field with a `md` radius, a hairline border and an indigo focus border. */
@Composable
fun LedgerField(
    label: String,
    modifier: Modifier = Modifier,
    focused: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            style = LedgerText.Meta,
            color = LedgerColors.InkSecondary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = LedgerShapes.Md,
                    clip = false,
                    ambientColor = LedgerColors.ShadowAmbient,
                    spotColor = LedgerColors.ShadowSpot,
                )
                .clip(LedgerShapes.Md)
                .background(LedgerColors.Raised)
                .border(
                    width = if (focused) 1.5.dp else 1.dp,
                    color = if (focused) LedgerColors.Primary else LedgerColors.Hairline,
                    shape = LedgerShapes.Md,
                )
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun LedgerTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    LedgerField(label = label, modifier = modifier, focused = focused) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = LedgerText.Body.copy(color = LedgerColors.InkPrimary, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(LedgerColors.Primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
            decorationBox = { innerTextField ->
                Box {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, style = LedgerText.Body, color = LedgerColors.InkDisabled)
                    }
                    innerTextField()
                }
            },
        )
        trailing?.invoke(this)
    }
}

@Composable
fun LedgerReadOnlyField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LedgerField(label = label, modifier = modifier, onClick = onClick) {
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = LedgerText.Body.copy(fontWeight = FontWeight.Medium),
            color = LedgerColors.InkPrimary,
        )
        CalendarIcon(modifier = Modifier.size(18.dp))
    }
}

/** 52dp full-radius primary button; disabled it turns `primary-soft` with grey text. */
@Composable
fun LedgerPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val container = if (enabled) LedgerColors.Primary else LedgerColors.PrimarySoft
    val contentColor = if (enabled) LedgerColors.OnPrimary else LedgerColors.InkDisabled
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .semantics {
                role = Role.Button
                if (!enabled) disabled()
            }
            .then(
                if (enabled) {
                    Modifier.shadow(
                        elevation = 12.dp,
                        shape = LedgerShapes.Full,
                        ambientColor = Color(0x473628B6),
                        spotColor = Color(0x473628B6),
                    )
                } else {
                    Modifier
                },
            )
            .clip(LedgerShapes.Full)
            .background(container)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = LedgerText.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = contentColor,
        )
    }
}

/** 40dp full-radius segment buttons: the selected one is indigo, the rest are white. */
@Composable
fun <T> LedgerSegmentedRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .then(
                        if (isSelected) {
                            Modifier
                        } else {
                            Modifier.shadow(
                                elevation = 8.dp,
                                shape = LedgerShapes.Full,
                                ambientColor = LedgerColors.ShadowAmbient,
                                spotColor = LedgerColors.ShadowSpot,
                            )
                        },
                    )
                    .clip(LedgerShapes.Full)
                    .background(if (isSelected) LedgerColors.Primary else LedgerColors.Raised)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = LedgerText.Meta.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                    color = if (isSelected) LedgerColors.OnPrimary else LedgerColors.InkSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The ISO-code pill inside the amount field (`.input .cur` in the mockup). */
@Composable
fun CurrencyChip(
    code: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(LedgerShapes.Full)
            .background(LedgerColors.PrimarySoft)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = code,
            style = LedgerText.Meta.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = LedgerColors.Primary,
        )
    }
}
