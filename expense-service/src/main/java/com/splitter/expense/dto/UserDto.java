package com.splitter.expense.dto;

/** Subset of the User service's response that this service needs. */
public record UserDto(Long id, String name) {
}
