package com.cashflow.app.app

import androidx.lifecycle.ViewModel
import com.cashflow.app.data.auth.Session
import com.cashflow.app.data.auth.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(sessions: SessionRepository) : ViewModel() {
    val session: StateFlow<Session> = sessions.session
}
