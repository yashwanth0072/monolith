package com.monolith.finance.core.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.finance.domain.model.DomainException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ActionStatus {
    data object Idle : ActionStatus
    data object Working : ActionStatus
    data object Success : ActionStatus
    data class Error(val message: String) : ActionStatus
}

abstract class MonolithViewModel : ViewModel() {
    private val _actionStatus = MutableStateFlow<ActionStatus>(ActionStatus.Idle)
    val actionStatus: StateFlow<ActionStatus> = _actionStatus.asStateFlow()

    protected fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            if (_actionStatus.value == ActionStatus.Working) return@launch
            _actionStatus.value = ActionStatus.Working
            _actionStatus.value = try {
                block()
                ActionStatus.Success
            } catch (e: DomainException) {
                ActionStatus.Error(e.message)
            } catch (e: Exception) {
                ActionStatus.Error(e.message?.takeIf { it.isNotBlank() } ?: "Something went wrong")
            }
        }
    }

    fun clearActionStatus() {
        _actionStatus.value = ActionStatus.Idle
    }
}
