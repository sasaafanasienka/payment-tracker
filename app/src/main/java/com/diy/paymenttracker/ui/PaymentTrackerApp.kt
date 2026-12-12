package com.diy.paymenttracker.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.diy.paymenttracker.data.fx.FxRates
import com.diy.paymenttracker.data.settings.SettingsRepository
import com.diy.paymenttracker.data.transfer.BackupRepository
import com.diy.paymenttracker.data.transfer.JsonFileStore
import com.diy.paymenttracker.ui.calendar.CalendarScreen
import com.diy.paymenttracker.ui.calendar.CalendarViewModel
import com.diy.paymenttracker.ui.components.AppTab
import com.diy.paymenttracker.ui.components.LedgerBottomNav
import com.diy.paymenttracker.ui.form.NewSubscriptionScreen
import com.diy.paymenttracker.ui.form.NewSubscriptionViewModel
import com.diy.paymenttracker.ui.list.SubscriptionsScreen
import com.diy.paymenttracker.ui.list.SubscriptionsViewModel
import com.diy.paymenttracker.ui.settings.BackupViewModel
import com.diy.paymenttracker.ui.settings.SettingsScreen
import com.diy.paymenttracker.ui.settings.SettingsViewModel
import java.time.LocalDate

/**
 * Three destinations — the payment calendar, the subscription list and Настройки, where the base
 * currency lives — plus the add form. The calendar is home, as the approved mockup sets it; the
 * mockup's Отчёты tab stays out because the epic does not need it.
 */
@Composable
fun PaymentTrackerApp(modifier: Modifier = Modifier) {
    val application = LocalContext.current.applicationContext as PaymentTrackerApplication
    val repository: SubscriptionRepository = application.container.subscriptionRepository
    val settings: SettingsRepository = application.container.settingsRepository
    val fxRates: FxRates = application.container.fxRates
    val backup: BackupRepository = application.container.backupRepository
    val files: JsonFileStore = application.container.jsonFileStore

    var tab by rememberSaveable { mutableStateOf(AppTab.CALENDAR) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var formSession by rememberSaveable { mutableIntStateOf(0) }
    val today = remember { LocalDate.now() }

    BackHandler(enabled = showForm) { showForm = false }
    BackHandler(enabled = !showForm && tab != AppTab.CALENDAR) { tab = AppTab.CALENDAR }

    val listFactory = remember(repository) {
        viewModelFactory { initializer { SubscriptionsViewModel(repository) } }
    }
    val formFactory = remember(repository) {
        viewModelFactory { initializer { NewSubscriptionViewModel(repository) } }
    }
    val calendarFactory = remember(repository, settings, fxRates) {
        viewModelFactory { initializer { CalendarViewModel(repository, settings = settings, fx = fxRates) } }
    }
    val settingsFactory = remember(settings, fxRates, repository) {
        viewModelFactory { initializer { SettingsViewModel(settings, fxRates, repository) } }
    }
    val backupFactory = remember(backup, files) {
        viewModelFactory { initializer { BackupViewModel(backup, files) } }
    }

    val listViewModel: SubscriptionsViewModel = viewModel(factory = listFactory)
    val backupViewModel: BackupViewModel = viewModel(factory = backupFactory)
    val subscriptions by listViewModel.subscriptions.collectAsStateWithLifecycle()
    val baseCurrency by settings.baseCurrency.collectAsStateWithLifecycle()
    val fxState by fxRates.state.collectAsStateWithLifecycle()
    val backupState by backupViewModel.state.collectAsStateWithLifecycle()

    // REQ-36: the system file picker is the only file surface — create mode for export, open mode
    // for import. A dismissed picker returns null and therefore changes nothing.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let { backupViewModel.exportTo(it.toString()) } }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { backupViewModel.importFrom(it.toString()) } }

    if (showForm) {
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
    } else {
        val calendarViewModel: CalendarViewModel = viewModel(factory = calendarFactory)
        val settingsViewModel: SettingsViewModel = viewModel(factory = settingsFactory)
        val calendarState by calendarViewModel.state.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.state.collectAsStateWithLifecycle()

        val openForm = {
            formSession += 1
            showForm = true
        }

        Column(modifier = modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    AppTab.CALENDAR -> CalendarScreen(
                        state = calendarState,
                        onPreviousMonth = calendarViewModel::onPreviousMonth,
                        onNextMonth = calendarViewModel::onNextMonth,
                        onSelectDate = calendarViewModel::onSelectDate,
                        onAddClick = openForm,
                    )
                    AppTab.SUBSCRIPTIONS -> SubscriptionsScreen(
                        subscriptions = subscriptions,
                        onAddClick = openForm,
                        today = today,
                        baseCurrency = baseCurrency,
                        rates = fxState.snapshot?.takeIf { fxState.base == baseCurrency },
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        state = settingsState,
                        onBaseCurrencyChange = settingsViewModel::onBaseCurrencyChange,
                        onRefreshRates = settingsViewModel::onRefreshRates,
                        backup = backupState,
                        onExportClick = { exportLauncher.launch(backupViewModel.suggestedFileName()) },
                        onImportClick = {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                        },
                        onImportConfirm = backupViewModel::confirmImport,
                        onImportCancel = backupViewModel::cancelImport,
                    )
                }
            }
            LedgerBottomNav(selected = tab, onSelect = { tab = it })
        }
    }
}
