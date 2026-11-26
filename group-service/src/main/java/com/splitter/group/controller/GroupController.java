package com.splitter.group.controller;

import com.splitter.group.dto.AddMemberRequest;
import com.splitter.group.dto.CreateGroupRequest;
import com.splitter.group.dto.GroupResponse;
import com.splitter.group.service.GroupService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/groups")
@RequiredArgsConstructor
public class GroupController {
    private final GroupService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse create(@Valid @RequestBody CreateGroupRequest req) {
        return service.create(req);
    }

    @GetMapping
    public List<GroupResponse> listAll() {
        return service.listAll();
    }

    @GetMapping("/{id}")
    public GroupResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public List<Long> addMember(@PathVariable Long id, @Valid @RequestBody AddMemberRequest req) {
        return service.addMember(id, req.userId());
    }

    @GetMapping("/{id}/members")
    public List<Long> listMembers(@PathVariable Long id) {
        return service.listMembers(id);
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable Long id, @PathVariable Long userId) {
        service.removeMember(id, userId);
    }
}
