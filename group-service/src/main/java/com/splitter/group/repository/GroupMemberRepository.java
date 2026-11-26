package com.splitter.group.repository;

import com.splitter.group.entity.GroupMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GroupMemberRepository extends JpaRepository<GroupMember, GroupMember.Key> {
    List<GroupMember> findByGroupIdOrderByUserId(Long groupId);
}
