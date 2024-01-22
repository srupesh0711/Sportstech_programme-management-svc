package com.sportstech.programme.jpa.repository;

import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.config.jpa.repository.SportstechRepository;
import com.sportstech.model.programme.TrainingProgrammeImage;

@RepositoryRestResource(exported = false)
public interface TrainingProgrammeImageRepository extends SportstechRepository<TrainingProgrammeImage, Long> {

}
