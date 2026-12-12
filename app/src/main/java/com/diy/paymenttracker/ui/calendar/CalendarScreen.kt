package com.diy.paymenttracker.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diy.paymenttracker.domain.CalendarCell
import com.diy.paymenttracker.domain.CalendarDay
import com.diy.paymenttracker.domain.CalendarMonthModel
import com.diy.paymenttracker.domain.MonthMoney
import com.diy.paymenttracker.domain.RussianPlurals
import com.diy.paymenttracker.ui.RussianDates
import com.diy.paymenttracker.ui.components.ChevronLeftIcon
import com.diy.paymenttracker.ui.components.ChevronRightIcon
import com.diy.paymenttracker.ui.components.LedgerHeader
import com.diy.paymenttracker.ui.components.LedgerPrimaryButton
import com.diy.paymenttracker.ui.components.RecurringIcon
import com.diy.paymenttracker.ui.theme.LedgerColors
import com.diy.paymenttracker.ui.theme.LedgerShapes
import com.diy.paymenttracker.ui.theme.LedgerText
import java.time.LocalDate

/** Monday-first weekday headings, exactly as the mockup writes them. */
val CalendarWeekdays: List<String> = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

/** The month hero, the grid, and the selected day's payments (REQ-13…REQ-22). */
@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().background(LedgerColors.Canvas)) {
        LedgerHeader(title = "Календарь")
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .offset(y = (-28).dp),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    MonthHero(
                        month = state.month,
                        money = state.monthMoney,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                    )
                }
                item {
                    MonthCard(
                        month = state.month,
                        selectedDate = state.selectedDate,
                        today = state.today,
                        onSelectDate = onSelectDate,
                        dayMoney = state::dayMoney,
                    )
                }
                if (!state.hasSubscriptions) {
                    item { CalendarEmptyPrompt(onAddClick = onAddClick) }
                }
            }
        }
    }
}

@Composable
private fun MonthHero(
    month: CalendarMonthModel,
    money: MonthMoney,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LedgerShapes.Lg)
            .background(
                Brush.linearGradient(
                    listOf(LedgerColors.PrimaryDeep, LedgerColors.Primary, Color(0xFF4A3FD4)),
                ),
            )
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 12.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = RussianDates.monthTitle(month.month),
                    style = LedgerText.Meta.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    color = LedgerColors.OnPrimary.copy(alpha = 0.92f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HeroNavButton(description = "Предыдущий месяц", onClick = onPreviousMonth) {
                        ChevronLeftIcon(modifier = Modifier.size(14.dp))
                    }
                    HeroNavButton(description = "Следующий месяц", onClick = onNextMonth) {
                        ChevronRightIcon(modifier = Modifier.size(14.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "К оплате в этом месяце",
                style = LedgerText.Meta,
                color = LedgerColors.OnPrimary.copy(alpha = 0.78f),
            )
            Spacer(modifier = Modifier.height(2.dp))
            when {
                // REQ-22: no payment means no currency to label the zero with until a base is chosen.
                month.totals.isEmpty() && money.baseTotal == null -> {
                    Text(text = "0", style = LedgerText.Display, color = LedgerColors.OnPrimary)
                }
                // REQ-30: the base figure leads, the untouched originals stay beside it.
                money.baseTotal != null -> {
                    Text(
                        text = money.baseTotal.primaryText,
                        style = LedgerText.Display,
                        color = LedgerColors.OnPrimary,
                    )
                    if (money.lines.any { it.isConverted }) {
                        Text(
                            text = money.originalsText,
                            style = LedgerText.Meta,
                            color = LedgerColors.OnPrimary.copy(alpha = 0.86f),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                // No base currency, or no rate at all: story 2's per-currency figures, never a
                // partial sum presented as the month's total (REQ-29).
                else -> {
                    month.totals.forEachIndexed { index, total ->
                        Text(
                            text = total.formatted,
                            style = if (index == 0) LedgerText.Display else LedgerText.Title,
                            color = LedgerColors.OnPrimary,
                            modifier = Modifier.padding(top = if (index == 0) 0.dp else 2.dp),
                        )
                    }
                }
            }
            if (money.missing.isNotEmpty()) {
                Text(
                    text = "нет курса: " + money.missing.joinToString(", "),
                    style = LedgerText.Meta.copy(fontSize = 11.sp),
                    color = LedgerColors.OnPrimary.copy(alpha = 0.78f),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            money.annualText?.let { annual ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "из них годовых $annual",
                    style = LedgerText.Meta,
                    color = LedgerColors.OnPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(LedgerShapes.Full)
                        .background(LedgerColors.OnPrimary.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
            // REQ-28: which day the converted figures belong to, whether they are fresh or cached.
            money.rateDate?.let { date ->
                Text(
                    text = "курс на ${RussianDates.numeric(date)}",
                    style = LedgerText.Meta.copy(fontSize = 10.sp),
                    color = LedgerColors.OnPrimary.copy(alpha = 0.66f),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun HeroNavButton(
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(LedgerShapes.Full)
            .background(LedgerColors.OnPrimary.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun MonthCard(
    month: CalendarMonthModel,
    selectedDate: LocalDate?,
    today: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    dayMoney: (CalendarDay) -> MonthMoney,
) {
    val selectedDay = selectedDate?.let(month::day)
    val revealRequester = remember { BringIntoViewRequester() }
    // REQ-20: a selected day grows the card, so reveal its detail row instead of letting the
    // list viewport clip it. Keyed on the day and on how many payments it holds.
    LaunchedEffect(selectedDate, selectedDay?.subscriptions?.size) {
        if (selectedDay == null) return@LaunchedEffect
        withFrameNanos { }
        revealRequester.bringIntoView()
    }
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
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = RussianDates.monthName(month.month),
                style = LedgerText.Heading,
                color = LedgerColors.InkPrimary,
            )
            Text(
                text = monthSummary(month),
                style = LedgerText.Meta,
                color = LedgerColors.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CalendarWeekdays.forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f).padding(bottom = 4.dp),
                    style = LedgerText.Meta.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                    ),
                    color = LedgerColors.InkDisabled,
                    textAlign = TextAlign.Center,
                )
            }
        }
        month.weeks.forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                week.forEach { cell ->
                    DayCell(
                        cell = cell,
                        selected = cell.date == selectedDate,
                        today = cell.date == today,
                        onSelect = onSelectDate,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        selectedDay?.let { day ->
            DayDetail(
                day = day,
                money = dayMoney(day),
                modifier = Modifier.bringIntoViewRequester(revealRequester),
            )
        }
    }
}

private fun monthSummary(month: CalendarMonthModel): String = buildString {
    append(RussianPlurals.payments(month.paymentCount))
    if (month.annualTotals.isNotEmpty()) {
        append(" · годовых ")
        append(month.annualTotals.joinToString(", ") { it.formatted })
    }
}

@Composable
private fun DayCell(
    cell: CalendarCell,
    selected: Boolean,
    today: Boolean,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val labelColor = when {
        selected -> LedgerColors.OnPrimary
        !cell.inMonth -> LedgerColors.InkDisabled
        today -> LedgerColors.Primary
        else -> LedgerColors.InkPrimary
    }
    val markerColor = when {
        selected -> LedgerColors.OnPrimary
        cell.hasAnnual -> LedgerColors.Gold
        else -> LedgerColors.Coral
    }
    Box(
        modifier = modifier
            .height(41.dp)
            .clip(LedgerShapes.Sm)
            .then(
                when {
                    selected -> Modifier.background(LedgerColors.Primary)
                    today -> Modifier.border(1.5.dp, LedgerColors.Primary, LedgerShapes.Sm)
                    else -> Modifier
                },
            )
            .clickable(enabled = cell.inMonth) { onSelect(cell.date) }
            .testTag(dayTestTag(cell.date)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = cell.date.dayOfMonth.toString(),
                style = LedgerText.Meta.copy(
                    fontSize = 13.sp,
                    fontWeight = if (selected || today) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = labelColor,
            )
            if (cell.hasPayments) {
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(markerColor)
                        .testTag(
                            if (cell.hasAnnual) annualDotTestTag(cell.date) else paymentDotTestTag(cell.date),
                        ),
                )
            }
        }
    }
}

@Composable
private fun DayDetail(day: CalendarDay, money: MonthMoney, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(
            thickness = 1.dp,
            color = LedgerColors.Hairline,
            modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = RussianDates.full(day.date),
                style = LedgerText.Meta,
                color = LedgerColors.InkSecondary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = dayTotalText(money),
                style = LedgerText.Amount.copy(fontSize = 14.sp),
                color = LedgerColors.Coral,
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        // The services get their own full-width line: squeezed beside the amount, a long list
        // wrapped into a mid-word ellipsis instead of a readable break.
        Text(
            text = dayServicesText(day),
            style = LedgerText.Meta,
            color = LedgerColors.InkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (money.baseTotal != null && money.lines.any { it.isConverted }) {
            // REQ-30: the originals stay beside the day's converted total.
            Text(
                text = money.originalsText,
                style = LedgerText.Meta.copy(fontSize = 11.sp),
                color = LedgerColors.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** At most [MAX_LISTED_SERVICES] names, then a counted suffix — never a mid-word cut. */
private fun dayServicesText(day: CalendarDay): String {
    val names = day.subscriptions.map { it.name }
    if (names.isEmpty()) return "платежей нет"
    val shown = names.take(MAX_LISTED_SERVICES)
    val hidden = names.size - shown.size
    val text = shown.joinToString(", ")
    return if (hidden > 0) "$text и ещё $hidden" else text
}

private const val MAX_LISTED_SERVICES = 3

private fun dayTotalText(money: MonthMoney): String =
    money.baseTotal?.primaryText ?: money.originalsText.ifEmpty { "0" }

@Composable
private fun CalendarEmptyPrompt(onAddClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LedgerShapes.Md)
            .background(LedgerColors.Raised)
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(LedgerColors.PrimarySoft),
            contentAlignment = Alignment.Center,
        ) {
            RecurringIcon(modifier = Modifier.size(32.dp), tint = LedgerColors.Primary, strokeWidth = 1.6.dp)
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Пока пусто",
            style = LedgerText.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = LedgerColors.InkPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Добавьте первую подписку —\nкалендарь сам покажет, когда и сколько платить.",
            style = LedgerText.Meta.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
            color = LedgerColors.InkSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        LedgerPrimaryButton(text = "Добавить подписку", onClick = onAddClick)
    }
}

/** Test handles for the grid: a day cell, an ordinary dot, and the annual marker. */
fun dayTestTag(date: LocalDate): String = "day-$date"

fun paymentDotTestTag(date: LocalDate): String = "payment-dot-$date"

fun annualDotTestTag(date: LocalDate): String = "annual-dot-$date"
