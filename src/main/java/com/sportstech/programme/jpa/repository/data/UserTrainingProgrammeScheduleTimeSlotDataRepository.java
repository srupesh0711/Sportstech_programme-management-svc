package com.sportstech.programme.jpa.repository.data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.config.jpa.repository.SportstechRepository;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleTimeSlotData;
import com.sportstech.programme.controller.dto.ScheduleDayProjection;
import com.sportstech.programme.jpa.repository.dto.ActiveProgrammeWithScoreDTO;
import com.sportstech.programme.service.util.dto.MoveWorkoutTimeDTO;

@RepositoryRestResource(exported = false)
public interface UserTrainingProgrammeScheduleTimeSlotDataRepository
		extends SportstechRepository<UserTrainingProgrammeScheduleTimeSlotData, Long> {

	@Query(value = "SELECT * FROM user_training_programme_schedule_time_slot_data WHERE user_id = :userId AND status = 'ACTIVE'", nativeQuery = true)
	Optional<UserTrainingProgrammeScheduleTimeSlotData> findActiveProgram(@Param("userId") Long userId);

	@Query(value = """
			SELECT
					utpstsd.*
				FROM
					user_training_programme_schedule_time_slot_data utpstsd
				JOIN training_programme_schedule_time_slot tpsts ON tpsts.id = utpstsd.time_slot_id
				JOIN user_training_programme_schedule_day_data utpsdd ON utpsdd.id = utpstsd.user_training_prog_day_id
				JOIN user_training_programme_schedule_week_data utpswd ON utpswd.id = utpsdd.user_training_prog_week_id
				JOIN user_training_programme_data utpd ON utpd.id = utpswd.user_training_programme_data_id
				WHERE
					utpd.user_id = :userId
					AND utpd.status = 'ACTIVE'
					AND utpstsd.status = 'ACTIVE'
					AND tpsts.workout_id = :workoutId
					AND tpsts.move_workout_config_id = :moveConfigId LIMIT 1
			""", nativeQuery = true)
	Optional<UserTrainingProgrammeScheduleTimeSlotData> findMoveActiveTimeslotData(@Param("userId") Long userId,
			@Param("workoutId") Long workoutId, @Param("moveConfigId") Long moveConfigId);

	@Query(value = """
			SELECT
					utpstsd.*
				FROM
					user_training_programme_schedule_time_slot_data utpstsd
				WHERE utpstsd.workout_history_id = :workoutHistoryId LIMIT 1
			""", nativeQuery = true)
	Optional<UserTrainingProgrammeScheduleTimeSlotData> findMoveTimeslotDataByHistory(
			@Param("workoutHistoryId") Long workoutHistoryId);

	@Query(value = """
						  SELECT ROUND(SUM(utsd.workout_feedback_score)::NUMERIC / COUNT(*), 2) AS avg_workout_score
				FROM user_training_programme_schedule_time_slot_data utsd
				JOIN training_programme_schedule_time_slot uts
				    ON uts.id = utsd.time_slot_id AND uts.activity_type = 'WORKOUT'
				JOIN training_programme_schedule_day upd
				    ON upd.id = uts.day_id
				JOIN training_programme_schedule_week upw
				    ON upw.id = upd.week_id
				JOIN user_training_programme_data u
				    ON u.programme_id = upw.programme_id
				WHERE u.id = :userTrainingProgrammeId
			""", nativeQuery = true)
	BigDecimal getAvgWorkoutScore(@Param("userTrainingProgrammeId") Long userTrainingProgrammeId);

	@Query(value = """
				SELECT
							    ROUND(
							        (SUM(calc.main_completed_seconds) / NULLIF(SUM(calc.planned_main_seconds), 0)) * 100,
							        2
							    ) AS completion_percentage
							FROM (
							    SELECT
							    		(mc.main_workout_duration_min * 60) AS planned_main_seconds,
							        GREATEST(
							            0,
							            LEAST(
							                (
							                    SELECT COALESCE(MAX(elapsed_time), 0)
							                    FROM workout_history_data whd
							                    WHERE whd.workout_hostory_id = wh.id
							                ) - (mc.warm_up_duration_min * 60),
							                (mc.main_workout_duration_min * 60)
							            )
							        ) AS main_completed_seconds
							    FROM workout_history wh
							    JOIN move_workout_config mc ON mc.id = wh.move_workout_config_id
							    WHERE wh.user_training_programme_data_id = :userTrainingProgrammeId
							      AND wh.completed = true
							) AS calc
			""", nativeQuery = true)
	BigDecimal getMainWorkoutCompletionPercentage(@Param("userTrainingProgrammeId") Long userTrainingProgrammeId);

	@Query(value = """
						SELECT
						    ROUND(
						        (SUM(main_data.main_completed) / NULLIF(SUM(main_data.main_total), 0)) * 100,
						        2
						    ) AS main_workout_completion_percentage
						FROM (
						    SELECT
						        mc.main_workout_duration_min * 60 AS main_total,
						        GREATEST(
						            0,
						            LEAST(
						                whd.elapsed_time - (mc.warm_up_duration_min * 60),
						                mc.main_workout_duration_min * 60
						            )
						        ) AS main_completed
						    FROM user_training_programme_schedule_week_data utpw
						    JOIN user_training_programme_schedule_day_data utpd
						        ON utpd.user_training_prog_week_id = utpw.id
						    JOIN user_training_programme_schedule_time_slot_data utpts
						        ON utpts.user_training_prog_day_id = utpd.id
						    JOIN training_programme_schedule_time_slot tpsts
						        ON tpsts.id = utpts.time_slot_id
						    JOIN workout_history wh
						        ON wh.id = utpts.workout_history_id
						    JOIN workout_history_data whd
						        ON whd.workout_hostory_id = wh.id
						    JOIN move_workout_config mc
						        ON mc.id = wh.move_workout_config_id
						    WHERE utpw.id = :userWeekId
						      AND tpsts.activity_type = 'WORKOUT'
						      AND whd.id = (
						          SELECT MAX(id)
						          FROM workout_history_data
						          WHERE workout_hostory_id = wh.id
						      )
						) AS main_data
			""", nativeQuery = true)
	BigDecimal getMainWorkoutCompletionPercentageByWeek(@Param("userWeekId") Long userWeekId);

	@Query(value = """
			SELECT
			    utpd.id                       AS userProgrammeId,
			    utpd.programme_id             AS programmeId,
			    utpd.status                   AS status,
					tp.level                      AS programmeLevel,
					utpswd.id                     AS userActiveWeekId,
					utpsdd.id                     AS userActiveDayId

			FROM training_programme_schedule_time_slot tpsts
			JOIN training_programme_schedule_day tpsd
			    ON tpsd.id = tpsts.day_id
			JOIN training_programme_schedule_week tpsw
			    ON tpsw.id = tpsd.week_id
			JOIN user_training_programme_data utpd
			    ON utpd.programme_id = tpsw.programme_id
			JOIN user_training_programme_schedule_time_slot_data utptsd
			    ON utptsd.time_slot_id = tpsts.id
			JOIN training_programme tp
			    ON utpd.programme_id = tp.id
			JOIN user_training_programme_schedule_week_data utpswd
			    ON utpswd.week_id = tpsw.id
			 JOIN user_training_programme_schedule_day_data utpsdd
			    ON utpsdd.day_id = tpsd.id

			WHERE tpsts.move_workout_config_id = :moveConfigId
			  AND tpsts.activity_type = 'WORKOUT'
			  AND utpd.status = 'ACTIVE'
			  AND utpswd.status = 'ACTIVE'
			  AND utpsdd.status = 'ACTIVE'

			GROUP BY
			    utpd.id,
			    utpd.programme_id,
			    utpd.status,
			    tp.level,
			    utpswd.id,
			    utpsdd.id

			LIMIT 1
			""", nativeQuery = true)
	ActiveProgrammeWithScoreDTO findActiveProgrammeAndAvgScore(@Param("moveConfigId") Long moveConfigId);

	@Query(value = """
				SELECT
				    ROUND(
				        COALESCE(
				            CAST(SUM(utptsd.workout_feedback_score) AS DECIMAL)
				            / NULLIF(COUNT(*), 0),
				            0
				        ),
				        2
				    ) AS avg_week_score
				FROM user_training_programme_schedule_time_slot_data utptsd
				JOIN training_programme_schedule_time_slot ts
				    ON ts.id = utptsd.time_slot_id
				JOIN training_programme_schedule_day d
				    ON d.id = ts.day_id
				JOIN training_programme_schedule_week w
				    ON w.id = d.week_id
				JOIN user_training_programme_schedule_week_data uw
				    ON uw.week_id = w.id
				JOIN user_training_programme_data utpd
				    ON utpd.id = uw.user_training_programme_data_id
				WHERE ts.activity_type = 'WORKOUT'
				  AND utpd.status = 'ACTIVE'
				  AND w.id = :weekId
			""", nativeQuery = true)
	BigDecimal getAvgWorkoutScoreByWeek(@Param("weekId") Long weekId);

	@Query(value = """
			SELECT tpsts.activity_type
			FROM user_training_programme_schedule_time_slot_data utptsd
			JOIN training_programme_schedule_time_slot tpsts ON tpsts.id = utptsd.time_slot_id
			JOIN user_training_programme_schedule_day_data utpsdd ON utpsdd.id = utptsd.user_training_prog_day_id
			JOIN user_training_programme_schedule_week_data utpswd ON utpswd.id = utpsdd.user_training_prog_week_id
			JOIN user_training_programme_data utpd ON utpd.id = utpswd.user_training_programme_data_id
			WHERE utpd.user_id = :userId
			  AND utpd.status = 'ACTIVE'
			  AND utpswd.status = 'ACTIVE'
			  AND utpsdd.status = 'ACTIVE'
			LIMIT 1
			""", nativeQuery = true)
	Optional<String> findCurrentActivityType(@Param("userId") Long userId);

	@Query(value = """
			SELECT tpsts.move_workout_config_id
			FROM user_training_programme_schedule_time_slot_data utptsd
			JOIN training_programme_schedule_time_slot tpsts ON tpsts.id = utptsd.time_slot_id
			JOIN user_training_programme_schedule_day_data utpsdd ON utpsdd.id = utptsd.user_training_prog_day_id
			JOIN user_training_programme_schedule_week_data utpswd ON utpswd.id = utpsdd.user_training_prog_week_id
			JOIN user_training_programme_data utpd ON utpd.id = utpswd.user_training_programme_data_id
			WHERE utpd.user_id = :userId
			  AND utpd.status = 'ACTIVE'
			  AND utpswd.status = 'ACTIVE'
			  AND utpsdd.status = 'ACTIVE'
			LIMIT 1
			""", nativeQuery = true)
	Optional<Long> findCurrentMoveConfigId(@Param("userId") Long userId);

	@Query(value = """
			SELECT wh.end_time as endTime, wh.id as id, wh.move_workout_config_id as moveConfigId
			FROM workout_history wh
			WHERE wh.user_id = :userId
			  AND wh.completed = true
			  AND wh.end_time >= :since
			  AND wh.move_workout_config_id IS NOT NULL
			ORDER BY wh.end_time DESC
			""", nativeQuery = true)
	Optional<List<MoveWorkoutTimeDTO>> findCompletedWorkoutEndTimes(@Param("userId") Long userId,
			@Param("since") Instant since);

	@Query(value = """
			SELECT
			    tpd.rest_day as restDay,
			    dd.status as status,
			    tpd.day as dayOrder
			FROM user_training_programme_schedule_day_data dd
			JOIN user_training_programme_schedule_week_data wd
			    ON wd.id = dd.user_training_prog_week_id
			JOIN user_training_programme_data pd
			    ON pd.id = wd.user_training_programme_data_id
			JOIN training_programme_schedule_day tpd
			    ON tpd.id = dd.day_id
			WHERE pd.user_id = :userId
			  AND pd.status = 'ACTIVE'
			  AND wd.status = 'ACTIVE'
			ORDER BY tpd.day ASC
			""", nativeQuery = true)
	List<ScheduleDayProjection> findActiveProgrammeDays(@Param("userId") Long userId);

	@Query(value = """
			SELECT COALESCE(AVG(utptsd.adherence_percentage), 0)
			FROM user_training_programme_schedule_time_slot_data utptsd
			JOIN training_programme_schedule_time_slot ts ON ts.id = utptsd.time_slot_id
			JOIN user_training_programme_schedule_day_data dd ON dd.id = utptsd.user_training_prog_day_id
			JOIN user_training_programme_schedule_week_data wd ON wd.id = dd.user_training_prog_week_id
			JOIN user_training_programme_data pd ON pd.id = wd.user_training_programme_data_id
			WHERE pd.id = :userTrainingProgrammeId
			  AND ts.activity_type = 'WORKOUT'
			  AND utptsd.status = 'COMPLETED'
			""", nativeQuery = true)
	BigDecimal getAvgAdherencePercentage(@Param("userTrainingProgrammeId") Long userTrainingProgrammeId);

}
