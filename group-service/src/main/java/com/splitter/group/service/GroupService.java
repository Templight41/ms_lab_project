package com.splitter.group.service;

import com.splitter.group.client.UserClient;
import com.splitter.group.dto.CreateGroupRequest;
import com.splitter.group.dto.GroupResponse;
import com.splitter.group.entity.Group;
import com.splitter.group.entity.GroupMember;
import com.splitter.group.exception.BadRequestException;
import com.splitter.group.exception.NotFoundException;
import com.splitter.group.repository.GroupMemberRepository;
import com.splitter.group.repository.GroupRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GroupService {
    private final GroupRepository groups;
    private final GroupMemberRepository members;
    private final UserClient userClient;

    @Transactional
    public GroupResponse create(CreateGroupRequest req) {
        requireUser(req.createdBy());
        Group g = new Group();
        g.setName(req.name());
        g.setCreatedBy(req.createdBy());
        g = groups.save(g);
        members.save(new GroupMember(g.getId(), req.createdBy()));
        return toResponse(g);
    }

    public List<GroupResponse> listAll() {
        return groups.findAll().stream().map(this::toResponse).toList();
    }

    public GroupResponse get(Long id) {
        return toResponse(requireGroup(id));
    }

    @Transactional
    public List<Long> addMember(Long groupId, Long userId) {
        requireGroup(groupId);
        requireUser(userId);
        if (members.existsById(new GroupMember.Key(groupId, userId))) {
            throw new BadRequestException("User " + userId + " is already a member of group " + groupId);
        }
        members.save(new GroupMember(groupId, userId));
        return memberIds(groupId);
    }

    public List<Long> listMembers(Long groupId) {
        requireGroup(groupId);
        return memberIds(groupId);
    }

    @Transactional
    public void removeMember(Long groupId, Long userId) {
        requireGroup(groupId);
        GroupMember.Key key = new GroupMember.Key(groupId, userId);
        if (!members.existsById(key)) {
            throw new NotFoundException("User " + userId + " is not a member of group " + groupId);
        }
        members.deleteById(key);
    }

    private Group requireGroup(Long id) {
        return groups.findById(id).orElseThrow(() -> new NotFoundException("Group not found: " + id));
    }

    private void requireUser(Long userId) {
        if (!userClient.exists(userId)) {
            throw new BadRequestException("User does not exist: " + userId);
        }
    }

    private List<Long> memberIds(Long groupId) {
        return members.findByGroupIdOrderByUserId(groupId).stream().map(GroupMember::getUserId).toList();
    }

    private GroupResponse toResponse(Group g) {
        return new GroupResponse(g.getId(), g.getName(), g.getCreatedBy(), g.getCreatedAt(), memberIds(g.getId()));
    }
}
