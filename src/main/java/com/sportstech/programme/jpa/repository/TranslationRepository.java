package com.sportstech.programme.jpa.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.model.common.Translation;

@RepositoryRestResource(exported = false)
public interface TranslationRepository extends JpaRepository<Translation, Long> {}
