package com.splitall.app.ui.members

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitall.app.data.db.entity.GroupEntity
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.repository.GroupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MembersViewModel(
    private val groupId: Long,
    private val groupRepository: GroupRepository,
) : ViewModel() {

    val group: StateFlow<GroupEntity?> = groupRepository.observeGroup(groupId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val members: StateFlow<List<MemberEntity>> = groupRepository.observeMembers(groupId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _inUseMember = MutableStateFlow<MemberEntity?>(null)
    /** Set when a delete was refused because the member is referenced. */
    val inUseMember: StateFlow<MemberEntity?> = _inUseMember.asStateFlow()

    fun addMember(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { groupRepository.addMember(groupId, trimmed) }
    }

    fun renameMember(memberId: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { groupRepository.renameMember(memberId, trimmed) }
    }

    fun deleteMember(member: MemberEntity) {
        viewModelScope.launch {
            if (groupRepository.isMemberInUse(member.id)) {
                _inUseMember.value = member
            } else {
                groupRepository.deleteMember(member.id)
            }
        }
    }

    fun clearInUse() {
        _inUseMember.value = null
    }
}
