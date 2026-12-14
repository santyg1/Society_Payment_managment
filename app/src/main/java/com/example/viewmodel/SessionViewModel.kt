package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DuesRepository
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.unwrapFirestoreThrowable
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface SessionRole {
    data object Loading : SessionRole
    data object Admin : SessionRole
    data class ActiveMember(val member: Member) : SessionRole
    data class PausedMember(val member: Member) : SessionRole
    data class Unregistered(val email: String) : SessionRole
    data class Error(val message: String) : SessionRole
}

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModel(
    private val repository: DuesRepository,
    uid: String,
    email: String?,
    emailVerified: Boolean,
) : ViewModel() {

    val sessionRole: StateFlow<SessionRole> = repository
        .observeIsAdmin(uid, email, emailVerified)
        .flatMapLatest { isAdmin ->
            if (isAdmin) {
                flowOf<SessionRole>(SessionRole.Admin)
            } else if (!emailVerified || email.isNullOrBlank()) {
                flowOf<SessionRole>(SessionRole.Unregistered(email.orEmpty()))
            } else {
                repository.observeMemberByEmail(email).map { member ->
                    when {
                        member == null -> SessionRole.Unregistered(email)
                        member.parsedStatus() == MemberStatus.ACTIVE -> SessionRole.ActiveMember(member)
                        else -> SessionRole.PausedMember(member)
                    }
                }
            }
        }
        .catch { error ->
            val root = unwrapFirestoreThrowable(error) ?: throw error
            Log.w(TAG, "Failed to resolve session role", root)
            emit(SessionRole.Error(root.localizedMessage ?: "Unable to verify membership status."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = SessionRole.Loading
        )

    private companion object {
        const val TAG = "SessionVM"
    }
}
