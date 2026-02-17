package com.sportstech.programme.jpa.repository;

import java.time.Instant;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.config.jpa.repository.SportstechRepository;
import com.sportstech.model.workout.WorkoutHistory;

@RepositoryRestResource(exported = false)
public interface WorkoutHistoryRepository extends SportstechRepository<WorkoutHistory, Long> {

	@Query(value = """
			SELECT MAX(wh.end_time) as last_workout_time
			FROM workout_history wh
			WHERE wh.user_id = :userId
			  AND wh.completed = true
			""", nativeQuery = true)
	Instant findLastCompletedWorkoutTime(@Param("userId") Long userId);

}
