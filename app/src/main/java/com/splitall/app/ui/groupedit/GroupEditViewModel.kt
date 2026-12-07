package com.splitall.app.ui.groupedit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitall.app.data.db.entity.GroupEntity
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.model.AvatarColors
import com.splitall.app.data.prefs.SettingsPreferences
import com.splitall.app.data.repository.GroupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MemberRow(
    val id: Long,
    val name: String,
    val colorArgb: Long,
)

data class GroupEditUiState(
    val loading: Boolean = true,
    val isEdit: Boolean = false,
    val name: String = "",
    val currency: String = "EUR",
    val memberRows: List<MemberRow> = emptyList(),
    /** Name of a member that could not be deleted because it is used in expenses. */
    val blockedMemberName: String? = null,
    val saved: Boolean = false,
) {
    val hasName: Boolean get() = name.trim().isNotEmpty()
    val hasMember: Boolean get() = memberRows.any { it.name.trim().isNotEmpty() }
    val canSave: Boolean get() = hasName && hasMember
}

class GroupEditViewModel(
    private val groupId: Long,
    private val groupRepository: GroupRepository,
    private val settings: SettingsPreferences,
) : ViewModel() {

    private val _state = MutableStateFlow(GroupEditUiState())
    val state: StateFlow<GroupEditUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            if (groupId > 0L) {
                val group = groupRepository.getGroup(groupId)
                val members = groupRepository.getMembers(groupId)
                _state.update {
                    it.copy(
                        loading = false,
                        isEdit = true,
                        name = group?.name.orEmpty(),
                        currency = group?.currency ?: "EUR",
                        memberRows = members.map { m -> MemberRow(m.id, m.name, m.colorArgb) },
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        loading = false,
                        isEdit = false,
                        currency = settings.defaultCurrency.value,
                        memberRows = listOf(
                            MemberRow(0L, "", AvatarColors.pick(0)),
                            MemberRow(0L, "", AvatarColors.pick(1)),
                            MemberRow(0L, "", AvatarColors.pick(2)),
                        ),
                    )
                }
            }
        }
    }

    fun setName(value: String) = _state.update { it.copy(name = value) }

    fun setCurrency(code: String) = _state.update { it.copy(currency = code) }

    fun addMember() = _state.update {
        it.copy(
            memberRows = it.memberRows +
                MemberRow(0L, "", AvatarColors.pick(it.memberRows.size)),
        )
    }

    fun renameMember(index: Int, value: String) = _state.update {
        if (index in it.memberRows.indices) {
            it.copy(memberRows = it.memberRows.toMutableList().apply {
                set(index, get(index).copy(name = value.take(40)))
            })
        } else {
            it
        }
    }

    fun removeMember(index: Int) {
        val row = _state.value.memberRows.getOrNull(index) ?: return
        if (row.id == 0L) {
            _state.update { it.copy(memberRows = it.memberRows.filterIndexed { i, _ -> i != index }) }
            return
        }
        viewModelScope.launch {
            if (groupRepository.isMemberInUse(row.id)) {
                _state.update { it.copy(blockedMemberName = row.name.ifBlank { "" }) }
            } else {
                _state.update { it.copy(memberRows = it.memberRows.filterIndexed { i, _ -> i != index }) }
            }
        }
    }

    fun dismissError() = _state.update { it.copy(blockedMemberName = null) }

    fun save() {
        val current = _state.value
        if (!current.canSave) return
        viewModelScope.launch {
            val name = current.name.trim()
            val members = current.memberRows
                .filter { it.name.trim().isNotEmpty() }
                .map { MemberRow(it.id, it.name.trim(), it.colorArgb) }
            if (current.isEdit) {
                val existing = groupRepository.getMembers(groupId)
                val keptIds = members.map { it.id }.filter { it != 0L }
                val blocked = existing.firstOrNull { it.id !in keptIds && groupRepository.isMemberInUse(it.id) }
                if (blocked != null) {
                    _state.update { it.copy(blockedMemberName = blocked.name) }
                    return@launch
                }
                val loaded = groupRepository.getGroup(groupId)
                val group = GroupEntity(
                    id = groupId,
                    name = name,
                    currency = current.currency,
                    createdAt = loaded?.createdAt ?: System.currentTimeMillis(),
                )
                groupRepository.updateGroup(
                    group = group,
                    members = members.map { MemberEntity(id = it.id, groupId = groupId, name = it.name, colorArgb = it.colorArgb) },
                )
            } else {
                groupRepository.createGroup(
                    name = name,
                    currency = current.currency,
                    memberNames = members.map { it.name },
                )
            }
            _state.update { it.copy(saved = true) }
        }
    }
}
