package com.diy.paymenttracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.diy.paymenttracker.PaymentTrackerApplication
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.ui.form.NewSubscriptionScreen
import com.diy.paymenttracker.ui.form.NewSubscriptionViewModel
import com.diy.paymenttracker.ui.list.SubscriptionsScreen
import com.diy.paymenttracker.ui.list.SubscriptionsViewModel

/**
 * Two destinations and nothing else: the list, and the add form. A story that only ships one
 * destination does not invent a bottom navigation for the tabs later stories will add.
 */
@Composable
fun PaymentTrackerApp(modifier: Modifier = Modifier) {
    val application = LocalContext.current.applicationContext as PaymentTrackerApplication
    val repository: SubscriptionRepository = application.container.subscriptionRepository

    var showForm by rememberSaveable { mutableStateOf(false) }
    var formSession by rememberSaveable { mutableIntStateOf(0) }

    BackHandler(enabled = showForm) { showForm = false }

    val listFactory = remember(repository) {
        viewModelFactory { initializer { SubscriptionsViewModel(repository) } }
    }
    val formFactory = remember(repository) {
        viewModelFactory { initializer { NewSubscriptionViewModel(repository) } }
    }

    val listViewModel: SubscriptionsViewModel = viewModel(factory = listFactory)
    val subscriptions by listViewModel.subscriptions.collectAsStateWithLifecycle()

    if (!showForm) {
        SubscriptionsScreen(
            subscriptions = subscriptions,
            onAddClick = {
                formSession += 1
                showForm = true
            },
            modifier = modifier,
        )
    } else {
        val formViewModel: NewSubscriptionViewModel =
            viewModel(key = "new-subscription-$formSession", factory = formFactory)
        val formState by formViewModel.state.collectAsStateWithLifecycle()

        LaunchedEffect(formState.isSaved) {
            if (formState.isSaved) {
                formViewModel.onSavedHandled()
                showForm = false
            }
        }

        NewSubscriptionScreen(
            state = formState,
            onNameChange = formViewModel::onNameChange,
            onAmountChange = formViewModel::onAmountChange,
            onCurrencyChange = formViewModel::onCurrencyChange,
            onUnitChange = formViewModel::onUnitChange,
            onCountChange = formViewModel::onCountChange,
            onDateChange = formViewModel::onDateChange,
            onSave = formViewModel::save,
            onBack = { showForm = false },
            modifier = modifier,
        )
    }
}
