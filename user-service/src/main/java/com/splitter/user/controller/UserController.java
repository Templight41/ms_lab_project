package com.splitter.user.controller;

import com.splitter.user.dto.CreateUserRequest;
import com.splitter.user.dto.UserResponse;
import com.splitter.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest req) {
        return service.create(req);
    }

    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    /** GET /api/users?ids=1,2,3 — batch lookup; without ids returns all users. */
    @GetMapping
    public List<UserResponse> getMany(@RequestParam(required = false) List<Long> ids) {
        return ids == null ? service.getAll() : service.getMany(ids);
    }

    @GetMapping("/{id}/exists")
    public boolean exists(@PathVariable Long id) {
        return service.exists(id);
    }
}
