package com.sportstech.programme.jpa.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.config.jpa.repository.SportstechRepository;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.programme.controller.dto.TrainingProgrammeAnalytics;

@RepositoryRestResource(exported = false)
public interface TrainingProgrammeRepository extends SportstechRepository<TrainingProgramme, Long> {

	@Query(value = "SELECT sum(started_count)as startedCount,sum(cancelled_count)as cancelledCount,sum(completed_count)as completedCount from training_programme;", nativeQuery = true)
	TrainingProgrammeAnalytics getAnalyticsCount();

	@Query(value = "SELECT * FROM training_programme WHERE published=true  ORDER BY created_date asc limit 1;", nativeQuery = true)
	Optional<TrainingProgramme> getTrainingProgrammeRecommendation();

}
