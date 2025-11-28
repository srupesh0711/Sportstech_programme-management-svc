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

	@Query(value = "SELECT * FROM training_programme WHERE published=true ORDER BY created_date ASC LIMIT 1", nativeQuery = true)
	Optional<TrainingProgramme> getTrainingProgrammeRecommendation();

	@Query(value = "SELECT * FROM training_programme WHERE status = 'NEW' AND user_id = :userId AND published = TRUE AND type = 'AI-RECOMMENDED' ORDER BY id asc;", nativeQuery = true)
	List<TrainingProgramme> getAvailAiTrainingProgram(@Param("userId") Long userId);

	@Query(value = """
			SELECT DISTINCT tp.id
			FROM training_programme tp
			JOIN supported_equipment_subcategory_training_programme tp_eq
			    ON tp.id = tp_eq.training_programme_id
			JOIN users u
			    ON u.id = :userId
			LEFT JOIN user_persona up
			    ON up.id = u.user_persona_id
			LEFT JOIN customer c
			    ON c.id = up.customer
			LEFT JOIN customer_preference cp
			    ON cp.id = c.customer_preference_id
			LEFT JOIN user_preference_equipment_subcategory cpes
			    ON cpes.user_preference_id = u.user_preference_id
			WHERE tp_eq.equipment_subcategory_id = cpes.equipment_subcategory_id
			  AND tp.type = 'NORMAL'
			  AND tp.discontinued = false
			  AND cp.fitness_level = tp.level
			""", nativeQuery = true)
	List<Long> getAvailTrainingProgrammeIds(@Param("userId") Long userId);

	@Query(value = """
			SELECT *
			FROM training_programme
			WHERE published = true
			  AND id IN (:ids)
			ORDER BY created_date ASC
			""", nativeQuery = true)
	List<TrainingProgramme> getAvailTrainingProgramme(@Param("ids") List<Long> ids);

	@Query(value = "SELECT * FROM training_programme WHERE status = 'NEW' AND user_id = :userId AND published = TRUE AND type = 'AI-RECOMMENDED' ORDER BY id asc limit 1;", nativeQuery = true)
	Optional<TrainingProgramme> checkAvailAiTrainingProgram(@Param("userId") Long userId);

	@Query(value = """
			SELECT DISTINCT ON (tp.id)
			    tp.*
			FROM
			    user_training_programme_data utpd
			LEFT JOIN
			    training_programme tp ON utpd.programme_id = tp.id
			LEFT JOIN
			    training_programme_title_translation tptt ON tptt.training_programme_id = tp.id
			LEFT JOIN
			    translation trans ON tptt.translation_id = trans.id
			WHERE
			    utpd.user_id = :userId
			    AND utpd.status = 'COMPLETED'
			    AND tp.language IN (:language)
			    AND LOWER(trans.text) LIKE LOWER(CONCAT('%', :title, '%'))
			ORDER BY tp.id, utpd.last_modified_date DESC
			""", nativeQuery = true)
	Page<TrainingProgramme> findCompletedProgram(@Param("userId") Long userId, @Param("language") List<String> language,
			@Param("title") String title, Pageable pageable);

	@Query(value = "SELECT * FROM training_programme WHERE user_id = :userId AND status = 'NEW' AND type = 'AI-RECOMMENDED'", nativeQuery = true)
	List<TrainingProgramme> findByUserId(@Param("userId") Long userId);

	@Query(value = """
			SELECT fb.token
			FROM firebase_token fb
			LEFT JOIN user_activity ua ON ua.id = fb.user_activity_id
			WHERE user_id = :userId
			""", nativeQuery = true)
	List<String> getUserDeviceToken(@Param("userId") Long userId);

}
