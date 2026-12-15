package com.diy.paymenttracker.ui.form

import android.app.DatePickerDialog
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diy.paymenttracker.domain.CurrencyCatalog
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.ui.RussianDates
import com.diy.paymenttracker.ui.components.ChevronLeftIcon
import com.diy.paymenttracker.ui.components.CurrencyChip
import com.diy.paymenttracker.ui.components.LedgerField
import com.diy.paymenttracker.ui.components.LedgerHeader
import com.diy.paymenttracker.ui.components.LedgerIconButton
import com.diy.paymenttracker.ui.components.LedgerPrimaryButton
import com.diy.paymenttracker.ui.components.LedgerReadOnlyField
import com.diy.paymenttracker.ui.components.LedgerSegmentedRow
import com.diy.paymenttracker.ui.components.LedgerTextField
import com.diy.paymenttracker.ui.theme.LedgerColors
import com.diy.paymenttracker.ui.theme.LedgerShapes
import com.diy.paymenttracker.ui.theme.LedgerText

/**
 * The subscription form: every field the story asks for, plus the live interval phrase.
 *
 * Adding and editing share this one screen and one layout. With [NewSubscriptionUiState.isEditing]
 * the header title and the save label change, and a stored id adds the delete action and its
 * confirmation dialog; an edit therefore looks like the form the user already knows rather than a
 * second surface (REQ-01, REQ-02).
 */
@Composable
fun NewSubscriptionScreen(
    state: NewSubscriptionUiState,
    onNameChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onUnitChange: (IntervalUnit) -> Unit,
    onCountChange: (String) -> Unit,
    onDateChange: (java.time.LocalDate) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    // Read at press time, never from the state this composition received: a write can start and
    // the back press arrive before the new state has been delivered (REQ-10, REQ-11).
    canLeave: () -> Boolean = { state.canLeave },
    onDeleteRequested: () -> Unit = {},
    onDeleteDismissed: () -> Unit = {},
    onDeleteConfirm: () -> Unit = {},
) {
    val context = LocalContext.current
    // The screen owns leaving the form: while the initial read, a save or a delete is in flight,
    // back waits so its failure message has somewhere to appear (REQ-10, REQ-11).
    BackHandler {
        if (canLeave()) onBack()
    }
    Column(modifier = modifier.fillMaxSize().background(LedgerColors.Canvas)) {
        LedgerHeader(
            title = if (state.isEditing) "Изменить подписку" else "Новая подписка",
            leading = {
                // The mockup labels this icon "Назад"; the label also lets a test leave the form.
                LedgerIconButton(
                    onClick = { if (canLeave()) onBack() },
                    enabled = state.canLeave,
                    modifier = Modifier.semantics { contentDescription = "Назад" },
                ) {
                    ChevronLeftIcon(modifier = Modifier.size(18.dp))
                }
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .offset(y = (-28).dp)
                .clip(LedgerShapes.SheetTop)
                .background(LedgerColors.Canvas)
                .padding(top = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            ) {
                LedgerTextField(
                    label = "Название сервиса",
                    value = state.draft.name,
                    onValueChange = onNameChange,
                    placeholder = "Например, Netflix",
                )
                Spacer(modifier = Modifier.height(16.dp))
                AmountField(
                    draft = state.draft,
                    onAmountChange = onAmountChange,
                    onCurrencyChange = onCurrencyChange,
                )
                Spacer(modifier = Modifier.height(16.dp))
                IntervalSection(
                    draft = state.draft,
                    onUnitChange = onUnitChange,
                    onCountChange = onCountChange,
                )
                Spacer(modifier = Modifier.height(16.dp))
                LedgerReadOnlyField(
                    label = "Первый платёж",
                    value = RussianDates.full(state.draft.firstPaymentDate),
                    onClick = {
                        showDatePicker(
                            context = context,
                            initial = state.draft.firstPaymentDate,
                            onPicked = onDateChange,
                        )
                    },
                )
                if (state.errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = state.errorMessage,
                        style = LedgerText.Body,
                        color = LedgerColors.Coral,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            ) {
                LedgerPrimaryButton(
                    text = if (state.isEditing) "Сохранить изменения" else "Сохранить подписку",
                    onClick = onSave,
                    enabled = state.canSave,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Сумма хранится в оригинальной валюте.\nПересчёт в базовую — по сохранённому курсу.",
                    modifier = Modifier.fillMaxWidth(),
                    style = LedgerText.Meta.copy(fontSize = 11.sp, lineHeight = 16.sp),
                    color = LedgerColors.InkSecondary,
                    textAlign = TextAlign.Center,
                )
                // REQ-01: only a stored row that is still there can be deleted; the add form keeps
                // its layout and a vanished row offers no action that could only fail.
                if (state.isDeleteAvailable) {
                    Spacer(modifier = Modifier.height(4.dp))
                    DeleteAction(
                        isDeleting = state.isDeleting,
                        enabled = state.canDelete,
                        onClick = onDeleteRequested,
                    )
                }
            }
        }
    }

    // REQ-02, REQ-03: the confirmation names the stored service; dismissing it writes nothing.
    if (state.isDeleteDialogVisible) {
        DeleteConfirmationDialog(
            name = state.storedName.orEmpty(),
            onConfirm = onDeleteConfirm,
            onDismiss = onDeleteDismissed,
        )
    }
}

/**
 * The form's one destructive action: a full-width text action under the save button, so it is
 * visible on a saved subscription without competing with the form's indigo primary button. The
 * in-flight state is written into the label and its grey colour, and the target stays at least
 * 48dp with a description for TalkBack.
 */
@Composable
private fun DeleteAction(isDeleting: Boolean, enabled: Boolean, onClick: () -> Unit) {
    // [enabled] is the caller's one enable rule; this widget only shows the in-flight label.
    val label = if (isDeleting) "Удаление…" else "Удалить подписку"
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics {
                role = Role.Button
                contentDescription = label
                if (!enabled) disabled()
            }
            .clip(LedgerShapes.Full)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = LedgerText.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = if (enabled) LedgerColors.Coral else LedgerColors.InkDisabled,
        )
    }
}

/**
 * The destructive confirmation, styled like the import dialog: raised surface, the record's name in
 * the body, the coral accent the app already gives to what goes away, and a quiet cancel.
 */
@Composable
private fun DeleteConfirmationDialog(
    name: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val displayName = name.trim()
    val body = if (displayName.isEmpty()) {
        "Подписка исчезнет из списка, календаря и сумм месяца. Отменить это не получится."
    } else {
        "«$displayName» исчезнет из списка, календаря и сумм месяца. Отменить это не получится."
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LedgerColors.Raised,
        title = {
            Text(text = "Удалить подписку?", style = LedgerText.Heading, color = LedgerColors.InkPrimary)
        },
        text = {
            Text(
                text = body,
                style = LedgerText.Body,
                color = LedgerColors.InkSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = "Удалить", style = LedgerText.Heading, color = LedgerColors.Coral)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Отмена", style = LedgerText.Heading, color = LedgerColors.InkSecondary)
            }
        },
    )
}

@Composable
private fun AmountField(
    draft: SubscriptionDraft,
    onAmountChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
) {
    var currencyMenuOpen by remember { mutableStateOf(false) }
    LedgerTextField(
        label = "Сумма",
        value = draft.amountText,
        onValueChange = onAmountChange,
        placeholder = "0,00",
        keyboardType = KeyboardType.Decimal,
        trailing = {
            Box {
                CurrencyChip(code = draft.currency, onClick = { currencyMenuOpen = true })
                DropdownMenu(
                    expanded = currencyMenuOpen,
                    onDismissRequest = { currencyMenuOpen = false },
                ) {
                    CurrencyCatalog.options().forEach { code ->
                        DropdownMenuItem(
                            text = { Text(text = code, style = LedgerText.Body) },
                            onClick = {
                                onCurrencyChange(code)
                                currencyMenuOpen = false
                            },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun IntervalSection(
    draft: SubscriptionDraft,
    onUnitChange: (IntervalUnit) -> Unit,
    onCountChange: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Интервал",
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            style = LedgerText.Meta,
            color = LedgerColors.InkSecondary,
        )
        LedgerSegmentedRow(
            options = listOf(
                IntervalUnit.DAY to "День",
                IntervalUnit.WEEK to "Неделя",
                IntervalUnit.MONTH to "Месяц",
                IntervalUnit.YEAR to "Год",
            ),
            selected = draft.intervalUnit,
            onSelect = onUnitChange,
        )
        Spacer(modifier = Modifier.height(12.dp))
        IntervalCountField(
            value = draft.intervalCountText,
            nounHint = draft.intervalNounHint,
            onValueChange = onCountChange,
        )
        Spacer(modifier = Modifier.height(10.dp))
        IntervalPreview(draft = draft)
    }
}

@Composable
private fun IntervalCountField(
    value: String,
    nounHint: String,
    onValueChange: (String) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    // "Раз в 1 месяц" and "Каждые 1 месяц" both read badly; the singular case gets its own prefix.
    val prefix = if (value.trim().toIntOrNull() == 1) "Раз в" else "Каждые"
    LedgerField(label = "Количество", focused = focused) {
        Text(text = prefix, style = LedgerText.Body, color = LedgerColors.InkDisabled)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = LedgerText.Body.copy(
                color = LedgerColors.InkPrimary,
                fontWeight = FontWeight.Medium,
            ),
            cursorBrush = SolidColor(LedgerColors.Primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
        )
        Text(text = nounHint, style = LedgerText.Body, color = LedgerColors.InkDisabled)
    }
}

@Composable
private fun IntervalPreview(draft: SubscriptionDraft) {
    val phrase = draft.intervalPhrase
    if (phrase.isEmpty()) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LedgerShapes.Md)
            .background(LedgerColors.PrimarySoft)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = buildAnnotatedString {
                append("Списывается ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(phrase) }
                append(", начиная с ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                    append(RussianDates.short(draft.firstPaymentDate))
                }
            },
            style = LedgerText.Meta.copy(fontSize = 12.5.sp, lineHeight = 19.sp),
            color = LedgerColors.Primary,
        )
    }
}

private fun showDatePicker(context: Context, initial: java.time.LocalDate, onPicked: (java.time.LocalDate) -> Unit) {
    DatePickerDialog(
        context,
        { _, year, monthIndex, dayOfMonth -> onPicked(java.time.LocalDate.of(year, monthIndex + 1, dayOfMonth)) },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth,
    ).show()
}

