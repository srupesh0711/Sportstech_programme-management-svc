package com.sportstech.programme.jpa.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.config.jpa.repository.SportstechRepository;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.programme.controller.dto.TrainingProgrammeAnalytics;

@RepositoryRestResource(exported = false)
public interface TrainingProgrammeRepository extends SportstechRepository<TrainingProgramme, Long> {
	// @formatter:off
	@Query(value = "SELECT sum(started_count)as startedCount,sum(cancelled_count)as cancelledCount,sum(completed_count)as completedCount from training_programme;", nativeQuery = true)
	TrainingProgrammeAnalytics getAnalyticsCount();

	@Query(value = "SELECT * FROM training_programme WHERE published=true  ORDER BY created_date asc limit 1;", nativeQuery = true)
	Optional<TrainingProgramme> getTrainingProgrammeRecommendation();

	@Query(value = "SELECT * FROM training_programme WHERE status = 'NEW' AND user_id = :userId AND published = TRUE AND type = 'AI-RECOMMENDED' AND language = :language ORDER BY id asc limit 1;", nativeQuery = true)
	Optional<TrainingProgramme> checkAvailAiTrainingProgram(@Param("userId") Long userId,
			@Param("language") String language);

	@Query(value = "SELECT DISTINCT ON (tp.id) " 
      + "   tp.* " 
      + "FROM " 
      + "   user_training_programme_data utpd " 
      + "LEFT JOIN " 
      + "   training_programme tp " 
      + "ON " 
      + "   utpd.programme_id = tp.id " 
      + "LEFT JOIN training_programme_title_translation tptt " 
      + "ON " 
      + "   tptt.training_programme_id = tp.id " 
      + "LEFT JOIN translation trans " 
      + "ON " 
      + "   tptt.translation_id = trans.id " 
      + "WHERE " 
      + "   utpd.user_id = :userId " 
      + "   AND utpd.status = 'COMPLETED' " 
      + "   AND tp.language IN (:language) " 
      + "   AND LOWER(trans.text) LIKE LOWER(CONCAT('%', :title, '%')) " 
      + "ORDER BY tp.id, utpd.last_modified_date DESC", 
  nativeQuery = true)
	Page<TrainingProgramme> findCompletedProgram(@Param("userId") Long userId, @Param("language") List<String> language,
			@Param("title") String title, Pageable pageable);


}
