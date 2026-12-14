package com.diy.paymenttracker.ui.list

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diy.paymenttracker.domain.DisplayedMoney
import com.diy.paymenttracker.domain.FxSnapshot
import com.diy.paymenttracker.domain.PaymentSchedule
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.ui.RussianDates
import com.diy.paymenttracker.ui.components.LedgerHeader
import com.diy.paymenttracker.ui.components.LedgerIconButton
import com.diy.paymenttracker.ui.components.ListIcon
import com.diy.paymenttracker.ui.components.PlusIcon
import com.diy.paymenttracker.ui.components.RecurringIcon
import com.diy.paymenttracker.ui.theme.LedgerColors
import com.diy.paymenttracker.ui.theme.LedgerShapes
import com.diy.paymenttracker.ui.theme.LedgerText
import java.time.LocalDate

/** The "Подписки" screen: the saved rows, or the empty state that offers the add action. */
@Composable
fun SubscriptionsScreen(
    subscriptions: List<Subscription>,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    baseCurrency: String? = null,
    rates: FxSnapshot? = null,
    /** REQ-01: a tap on a row opens that subscription's form. The row's looks stay unchanged. */
    onSubscriptionClick: (Subscription) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize().background(LedgerColors.Canvas)) {
        LedgerHeader(
            title = "Подписки",
            action = {
                // The icon stands for the empty state's "Добавить подписку" button.
                LedgerIconButton(
                    onClick = onAddClick,
                    modifier = Modifier.semantics { contentDescription = "Добавить подписку" },
                ) {
                    PlusIcon(modifier = Modifier.size(18.dp))
                }
            },
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .offset(y = (-28).dp),
        ) {
            if (subscriptions.isEmpty()) {
                SubscriptionsEmptyState(onAddClick = onAddClick, modifier = Modifier.fillMaxSize())
            } else {
                SubscriptionList(
                    subscriptions = subscriptions,
                    today = today,
                    baseCurrency = baseCurrency,
                    rates = rates,
                    onSubscriptionClick = onSubscriptionClick,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun SubscriptionList(
    subscriptions: List<Subscription>,
    today: LocalDate,
    baseCurrency: String?,
    rates: FxSnapshot?,
    onSubscriptionClick: (Subscription) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 24.dp),
    ) {
        item {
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
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                subscriptions.forEachIndexed { index, subscription ->
                    SubscriptionRow(
                        subscription = subscription,
                        index = index,
                        today = today,
                        baseCurrency = baseCurrency,
                        rates = rates,
                        onClick = onSubscriptionClick,
                    )
                    if (index != subscriptions.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = LedgerColors.Hairline)
                    }
                }
            }
        }
    }
}

private val tilePalette = listOf(
    LedgerColors.Primary to LedgerColors.PrimarySoft,
    LedgerColors.Coral to LedgerColors.CoralSoft,
    LedgerColors.Gold to LedgerColors.GoldSoft,
    LedgerColors.Blue to LedgerColors.BlueSoft,
    LedgerColors.Teal to LedgerColors.TealSoft,
)

@Composable
private fun SubscriptionRow(
    subscription: Subscription,
    index: Int,
    today: LocalDate,
    baseCurrency: String?,
    rates: FxSnapshot?,
    onClick: (Subscription) -> Unit,
) {
    val money = DisplayedMoney.line(
        amountMinor = subscription.amountMinor,
        currency = subscription.currency,
        base = baseCurrency,
        snapshot = rates,
    )
    val (tint, tileBackground) = tilePalette[index % tilePalette.size]
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = { onClick(subscription) })
            .heightIn(min = 64.dp)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(LedgerShapes.IconTile)
                .background(tileBackground),
            contentAlignment = Alignment.Center,
        ) {
            RecurringIcon(modifier = Modifier.size(20.dp), tint = tint)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = subscription.name,
                style = LedgerText.Heading,
                color = LedgerColors.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${subscription.intervalPhrase} · ${RussianDates.short(subscription.firstPaymentDate)}",
                style = LedgerText.Meta,
                color = LedgerColors.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            // REQ-23: the next due date, stepped from the interval rather than the first date.
            Text(
                text = "следующий платёж ${RussianDates.short(PaymentSchedule.nextDueOnOrAfter(subscription, today))}",
                style = LedgerText.Meta,
                color = LedgerColors.Primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = money.primaryText,
                style = LedgerText.Amount,
                color = LedgerColors.Coral,
                textAlign = TextAlign.End,
                maxLines = 1,
            )
            // REQ-30: the untouched original beneath the converted figure. REQ-33: an amount in
            // the base currency has none, so the row stays a single line.
            money.secondaryText?.let { original ->
                Text(
                    text = original,
                    style = LedgerText.Meta.copy(fontSize = 11.sp),
                    color = LedgerColors.InkSecondary,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SubscriptionsEmptyState(onAddClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(50))
                .background(LedgerColors.PrimarySoft),
            contentAlignment = Alignment.Center,
        ) {
            ListIcon(modifier = Modifier.size(40.dp), tint = LedgerColors.Primary, strokeWidth = 1.6.dp)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Ни одной подписки",
            style = LedgerText.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = LedgerColors.InkPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Список появится здесь, как только\nвы добавите первый сервис.",
            style = LedgerText.Meta.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
            color = LedgerColors.InkSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .height(44.dp)
                .clip(LedgerShapes.Full)
                .background(LedgerColors.Primary)
                .clickable(onClick = onAddClick)
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Добавить подписку",
                style = LedgerText.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = LedgerColors.OnPrimary,
            )
        }
    }
}
