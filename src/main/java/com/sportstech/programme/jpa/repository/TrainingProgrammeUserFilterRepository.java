package com.sportstech.programme.jpa.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.model.programme.TrainingProgrammeUserFilter;

@RepositoryRestResource(exported = false)
public interface TrainingProgrammeUserFilterRepository extends JpaRepository<TrainingProgrammeUserFilter, Long> {}
