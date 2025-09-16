package com.sportstech.programme.jpa.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.sportstech.model.user.User;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

}
