package com.diy.paymenttracker.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.Subscription
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class SubscriptionsViewModel(
    repository: SubscriptionRepository,
) : ViewModel() {

    val subscriptions: StateFlow<List<Subscription>> = repository.observeSubscriptions()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )
}
