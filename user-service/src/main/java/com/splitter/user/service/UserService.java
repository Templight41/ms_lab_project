package com.splitter.user.service;

import com.splitter.user.dto.CreateUserRequest;
import com.splitter.user.dto.UserResponse;
import com.splitter.user.entity.User;
import com.splitter.user.exception.BadRequestException;
import com.splitter.user.exception.NotFoundException;
import com.splitter.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository repo;

    public UserResponse create(CreateUserRequest req) {
        if (repo.existsByEmail(req.email())) {
            throw new BadRequestException("Email already registered: " + req.email());
        }
        User u = new User();
        u.setName(req.name());
        u.setEmail(req.email());
        return UserResponse.from(repo.save(u));
    }

    public UserResponse get(Long id) {
        return repo.findById(id).map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("User not found: " + id));
    }

    public List<UserResponse> getMany(List<Long> ids) {
        return repo.findAllById(ids).stream().map(UserResponse::from).toList();
    }

    public List<UserResponse> getAll() {
        return repo.findAll().stream().map(UserResponse::from).toList();
    }

    public boolean exists(Long id) {
        return repo.existsById(id);
    }
}
