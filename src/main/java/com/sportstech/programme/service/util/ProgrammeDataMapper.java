package com.sportstech.programme.service.util;

import java.util.stream.Collectors;

import org.hibernate.Hibernate;
import org.hibernate.proxy.HibernateProxy;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import com.sportstech.model.programme.TrainingProgrammeScheduleDay;
import com.sportstech.model.programme.TrainingProgrammeScheduleTimeSlot;
import com.sportstech.model.programme.TrainingProgrammeScheduleWeek;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleDayData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleTimeSlotData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleWeekData;
import com.sportstech.programme.controller.dto.UserTrainingProgrammeScheduleDayDataDTO;
import com.sportstech.programme.controller.dto.UserTrainingProgrammeScheduleTimeSlotDataDTO;
import com.sportstech.programme.controller.dto.UserTrainingProgrammeScheduleWeekDataDTO;

@Component
public class ProgrammeDataMapper {

	public UserTrainingProgrammeScheduleWeekDataDTO toWeekDataDTO(UserTrainingProgrammeScheduleWeekData entity) {
		if (entity == null) {
			return null;
		}

		TrainingProgrammeScheduleWeek weekDef = (TrainingProgrammeScheduleWeek) unproxy(entity.getWeek());

		return UserTrainingProgrammeScheduleWeekDataDTO.builder().id(entity.getId())
				.week(weekDef != null ? weekDef.getWeek() : null)
				.totalNumberOfWorkouts(weekDef != null ? weekDef.getTotalNumberOfWorkouts() : null)
				.totalDuration(weekDef != null ? weekDef.getTotalDuration() : null)
				.weekId(weekDef != null ? weekDef.getId() : null).status(entity.getStatus())
				.feedbackExperience(entity.getFeedbackExperience()).feedbackIntensity(entity.getFeedbackIntensity())
				.feedbackMotivation(entity.getFeedbackMotivation()).days(CollectionUtils.isEmpty(entity.getDayData()) ? null
						: entity.getDayData().stream().map(this::toDayDataDTO).collect(Collectors.toList()))
				.build();
	}

	public UserTrainingProgrammeScheduleDayDataDTO toDayDataDTO(UserTrainingProgrammeScheduleDayData entity) {
		if (entity == null) {
			return null;
		}

		TrainingProgrammeScheduleDay dayDef = (TrainingProgrammeScheduleDay) unproxy(entity.getDay());

		return UserTrainingProgrammeScheduleDayDataDTO.builder().id(entity.getId())
				.weekId(entity.getWeekData() != null ? entity.getWeekData().getId() : null)
				.day(dayDef != null ? dayDef.getDay() : null).restDay(dayDef != null ? dayDef.getRestDay() : null)
				.dayId(dayDef != null ? dayDef.getId() : null).status(entity.getStatus())
				.timeSlots(CollectionUtils.isEmpty(entity.getTimeSlotData()) ? null
						: entity.getTimeSlotData().stream().map(this::toTimeSlotDataDTO).collect(Collectors.toList()))
				.build();
	}

	public UserTrainingProgrammeScheduleTimeSlotDataDTO toTimeSlotDataDTO(
			UserTrainingProgrammeScheduleTimeSlotData entity) {
		if (entity == null) {
			return null;
		}

		TrainingProgrammeScheduleTimeSlot timeSlotDef = (TrainingProgrammeScheduleTimeSlot) unproxy(entity.getTimeSlot());

		return UserTrainingProgrammeScheduleTimeSlotDataDTO.builder().id(entity.getId())
				.dayId(entity.getDayData() != null ? entity.getDayData().getId() : null)
				.activityType(timeSlotDef != null ? timeSlotDef.getActivityType() : null)
				.activityOrder(timeSlotDef != null ? timeSlotDef.getActivityOrder() : null)
				.workout(timeSlotDef != null ? timeSlotDef.getWorkout() : null)
				.moveWorkoutConfig(timeSlotDef != null ? timeSlotDef.getMoveWorkoutConfig() : null)
				.timeSlotId(timeSlotDef != null ? timeSlotDef.getId() : null).workoutHistoryId(entity.getWorkoutHistoryId())
				.status(entity.getStatus()).build();
	}

	@SuppressWarnings("unchecked")
	public static <T> T unproxy(T entity) {
		if (entity == null) {
			return null;
		}
		if (entity instanceof HibernateProxy) {
			Hibernate.initialize(entity);
			return (T) ((HibernateProxy) entity).getHibernateLazyInitializer().getImplementation();
		}
		return entity;
	}

}
