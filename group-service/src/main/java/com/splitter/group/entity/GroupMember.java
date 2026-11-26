package com.splitter.group.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Entity
@Table(name = "group_members")
@IdClass(GroupMember.Key.class)
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class GroupMember {
    @Id
    @Column(name = "group_id")
    private Long groupId;

    /** User ID from the User service. */
    @Id
    @Column(name = "user_id")
    private Long userId;

    public record Key(Long groupId, Long userId) implements Serializable {
        public Key() { this(null, null); }
    }
}
