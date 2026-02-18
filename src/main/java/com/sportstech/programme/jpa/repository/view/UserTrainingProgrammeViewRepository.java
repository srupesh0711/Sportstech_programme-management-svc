package com.sportstech.programme.jpa.repository.view;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.config.jpa.repository.SportstechRepository;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.programme.controller.dto.DeviceTokenDTO;

@RepositoryRestResource(exported = false)
public interface UserTrainingProgrammeViewRepository extends SportstechRepository<UserTrainingProgramme, Long> {

	@Query(value = "SELECT EXISTS (SELECT id FROM training_programme_view WHERE user_id = :userId AND status = 'ACTIVE')", nativeQuery = true)
	boolean userHasActiveProgram(@Param("userId") Long userId);

	@Query(value = """
			SELECT *
			FROM training_programme_view
			WHERE user_id = :userId
			  AND status = 'ACTIVE'
			  AND type NOT IN ('MOVE_RECOMMENDED', 'MOVE_NORMAL')
			""", nativeQuery = true)
	Optional<UserTrainingProgramme> findActiveProgram(@Param("userId") Long userId);

	@Query(value = "SELECT  distinct t1.client,t1.id AS userActivityId, t2.id AS firebaseTokenId, t2.token, t2.created_date\r\n"
			+ "FROM user_activity t1\r\n" + "JOIN (\r\n" + "    SELECT *,\r\n"
			+ "           ROW_NUMBER() OVER (PARTITION BY user_activity_id ORDER BY created_date DESC) AS rn\r\n"
			+ "    FROM firebase_token\r\n" + ") t2 ON t1.id = t2.user_activity_id\r\n"
			+ "WHERE t2.rn = 1 and t1.user_id=:userId\r\n" + "AND t2.token != '' \r\n"
			+ "AND t2.token IS NOT NULL", nativeQuery = true)
	List<DeviceTokenDTO> getDeviceTokenDetails(@Param("userId") Long userId);

	@Query(value = "SELECT (email IS NULL OR TRIM(email) = '') FROM users WHERE id = :userId", nativeQuery = true)
	Boolean checkIfEmailDoesNotExist(@Param("userId") Long userId);

	@Query(value = "SELECT * FROM training_programme_view WHERE user_id = :userId AND status = 'ACTIVE' AND (type = 'MOVE_NORMAL' OR type = 'MOVE_RECOMMENDED')", nativeQuery = true)
	Optional<UserTrainingProgramme> findActiveSmoveProgram(@Param("userId") Long userId);

	@Query(value = "SELECT * FROM training_programme_view WHERE user_id = :userId AND id= :userProgrammeId", nativeQuery = true)
	Optional<UserTrainingProgramme> findUserTrainingProgrammeById(@Param("userId") Long userId,
			@Param("userProgrammeId") Long userProgrammeId);

	@Query(value = """
			SELECT *
			FROM training_programme_view
			WHERE user_id = :userId
			  AND status = 'COMPLETED'
			  AND (type = 'MOVE_NORMAL' OR type = 'MOVE_RECOMMENDED')
			""", nativeQuery = true)
	Page<UserTrainingProgramme> findCompletedSmovePrograms(@Param("userId") Long userId, Pageable pageable);

	@Query(value = """
			SELECT EXISTS (
			   SELECT 1
			   FROM workout_history wh
			   JOIN user_training_programme_data pd ON wh.user_training_programme_data_id = pd.id
			   WHERE pd.user_id = :userId
			   AND pd.programme_id = :programmeId
			)
			""", nativeQuery = true)
	boolean hasCompletedAnyWorkout(@Param("userId") Long userId, @Param("programmeId") Long programmeId);

}
