package com.diy.paymenttracker.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diy.paymenttracker.domain.CurrencyCatalog
import com.diy.paymenttracker.ui.components.ChevronRightIcon
import com.diy.paymenttracker.ui.components.CurrencyIcon
import com.diy.paymenttracker.ui.components.ExportIcon
import com.diy.paymenttracker.ui.components.ImportIcon
import com.diy.paymenttracker.ui.components.LedgerHeader
import com.diy.paymenttracker.ui.components.LockIcon
import com.diy.paymenttracker.ui.components.RatesIcon
import com.diy.paymenttracker.ui.theme.LedgerColors
import com.diy.paymenttracker.ui.theme.LedgerShapes
import com.diy.paymenttracker.ui.theme.LedgerText

/**
 * Настройки: the base currency the user chooses (REQ-25), the rate date the app holds with its
 * refresh action (REQ-28, REQ-32), and — story 4 — the two file rows of the mockup: «Экспорт в
 * JSON» and «Импорт из JSON» with the confirmation the import needs (REQ-35…REQ-45).
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBaseCurrencyChange: (String) -> Unit,
    onRefreshRates: () -> Unit,
    backup: BackupUiState = BackupUiState(),
    onExportClick: () -> Unit = {},
    onImportClick: () -> Unit = {},
    onImportConfirm: () -> Unit = {},
    onImportCancel: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var currencyMenuOpen by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxSize().background(LedgerColors.Canvas)) {
        LedgerHeader(title = "Настройки")
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .offset(y = (-28).dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(LedgerShapes.SheetTop)
                    .background(LedgerColors.Canvas)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsCard {
                    Box {
                        SettingsRow(
                            icon = { CurrencyIcon(modifier = Modifier.size(19.dp)) },
                            tileBackground = LedgerColors.PrimarySoft,
                            title = "Базовая валюта",
                            subtitle = "в неё пересчитываются все суммы",
                            description = "Базовая валюта",
                            onClick = { currencyMenuOpen = true },
                            trailing = {
                                Text(
                                    text = state.baseCurrency,
                                    style = LedgerText.Meta.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                    color = LedgerColors.InkSecondary,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                ChevronRightIcon(
                                    modifier = Modifier.size(14.dp),
                                    tint = LedgerColors.InkDisabled,
                                )
                            },
                        )
                        DropdownMenu(
                            expanded = currencyMenuOpen,
                            onDismissRequest = { currencyMenuOpen = false },
                        ) {
                            CurrencyCatalog.options().forEach { code ->
                                DropdownMenuItem(
                                    text = { Text(text = code, style = LedgerText.Body) },
                                    onClick = {
                                        onBaseCurrencyChange(code)
                                        currencyMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = LedgerColors.Hairline,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    SettingsRow(
                        icon = { RatesIcon(modifier = Modifier.size(19.dp)) },
                        tileBackground = LedgerColors.BlueSoft,
                        title = "Курсы валют",
                        subtitle = state.rateCaption,
                        description = "Обновить курсы",
                        onClick = onRefreshRates,
                        trailing = {
                            Text(
                                text = state.refreshLabel,
                                style = LedgerText.Meta.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                color = LedgerColors.Primary,
                            )
                        },
                    )
                }
                state.rateMessage?.let { message ->
                    Text(
                        text = message,
                        modifier = Modifier.padding(horizontal = 4.dp),
                        style = LedgerText.Meta.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = LedgerColors.Coral,
                    )
                }
                SettingsCard {
                    SettingsRow(
                        icon = { ExportIcon(modifier = Modifier.size(19.dp)) },
                        tileBackground = LedgerColors.TealSoft,
                        title = "Экспорт в JSON",
                        subtitle = "все подписки и настройки одним файлом",
                        description = "Экспорт в JSON",
                        onClick = if (backup.isBusy) null else onExportClick,
                        trailing = {
                            ChevronRightIcon(
                                modifier = Modifier.size(14.dp),
                                tint = LedgerColors.InkDisabled,
                            )
                        },
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = LedgerColors.Hairline,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    SettingsRow(
                        icon = { ImportIcon(modifier = Modifier.size(19.dp)) },
                        tileBackground = LedgerColors.CoralSoft,
                        title = "Импорт из JSON",
                        subtitle = "заменит текущие данные после подтверждения",
                        description = "Импорт из JSON",
                        onClick = if (backup.isBusy) null else onImportClick,
                        trailing = {
                            ChevronRightIcon(
                                modifier = Modifier.size(14.dp),
                                tint = LedgerColors.InkDisabled,
                            )
                        },
                    )
                }
                backup.message?.let { message ->
                    Text(
                        text = message,
                        modifier = Modifier.padding(horizontal = 4.dp),
                        style = LedgerText.Meta.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = if (backup.isError) LedgerColors.Coral else LedgerColors.Teal,
                    )
                }
                SettingsCard {
                    SettingsRow(
                        icon = { LockIcon(modifier = Modifier.size(18.dp)) },
                        tileBackground = LedgerColors.TealSoft,
                        title = "Данные только на устройстве",
                        subtitle = "без аккаунта, без облака, без аналитики",
                        description = null,
                        onClick = null,
                    )
                }
                Text(
                    text = "Ledger 1.0 · локальное хранилище, курсы Frankfurter v2",
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    style = LedgerText.Meta.copy(fontSize = 11.sp),
                    color = LedgerColors.InkDisabled,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    // REQ-39: a valid file is held here, unconfirmed, and this is the only way to write it.
    backup.pendingImport?.let { pending ->
        AlertDialog(
            onDismissRequest = onImportCancel,
            containerColor = LedgerColors.Raised,
            title = {
                Text(text = "Импорт из JSON", style = LedgerText.Heading, color = LedgerColors.InkPrimary)
            },
            text = {
                Text(text = pending.question, style = LedgerText.Body, color = LedgerColors.InkSecondary)
            },
            confirmButton = {
                TextButton(onClick = onImportConfirm) {
                    Text(text = "Импортировать", style = LedgerText.Heading, color = LedgerColors.Primary)
                }
            },
            dismissButton = {
                TextButton(onClick = onImportCancel) {
                    Text(text = "Отмена", style = LedgerText.Heading, color = LedgerColors.InkSecondary)
                }
            },
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = LedgerShapes.Md,
                clip = false,
                ambientColor = LedgerColors.ShadowAmbient,
                spotColor = LedgerColors.ShadowSpot,
            )
            .clip(LedgerShapes.Md)
            .background(LedgerColors.Raised)
            .padding(vertical = 2.dp),
        content = content,
    )
}

@Composable
private fun SettingsRow(
    icon: @Composable () -> Unit,
    tileBackground: androidx.compose.ui.graphics.Color,
    title: String,
    subtitle: String,
    description: String?,
    onClick: (() -> Unit)?,
    trailing: (@Composable () -> Unit)? = null,
) {
    val base = Modifier
        .fillMaxWidth()
        .then(
            if (onClick != null) {
                Modifier
                    .clickable(onClick = onClick)
                    .semantics { description?.let { contentDescription = it } }
            } else {
                Modifier
            },
        )
        .padding(horizontal = 16.dp, vertical = 12.dp)
    Row(
        modifier = base,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tileBackground),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = LedgerText.Heading,
                color = LedgerColors.InkPrimary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = LedgerText.Meta.copy(fontSize = 11.5.sp),
                color = LedgerColors.InkSecondary,
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}
