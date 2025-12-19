package com.sportstech.programme.kafka;

import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.jayway.jsonpath.JsonPath;
import com.sportstech.config.kafka.AbstractKafkaConsumer;
import com.sportstech.config.model.Event;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleTimeSlotData;
import com.sportstech.model.workout.kafka.WorkoutSessionCompletedEventData;
import com.sportstech.programme.jpa.repository.TrainingProgrammeRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleDayDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleTimeSlotDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleWeekDataRepository;
import com.sportstech.programme.service.util.MoveTrainingProgrammeUtil;
import com.sportstech.programme.service.util.NotificationUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@KafkaListener(id = "#{'${kafka.consumer.group.move.programme.training.workout.completed}'}", topics = "#{'${kafka.topic.move.workout.session.completed}'}")
public class MoveWorkoutCompletedEventConsumer extends AbstractKafkaConsumer<WorkoutSessionCompletedEventData> {

	@Autowired
	private MoveTrainingProgrammeUtil moveTrainingProgrammeUtil;

	@Autowired
	private TrainingProgrammeRepository trainingProgrammeRepository;

	@Autowired
	private UserTrainingProgrammeScheduleTimeSlotDataRepository timeSlotDataRepository;

	@Autowired
	private UserTrainingProgrammeDataRepository programmeDataRepository;

	@Autowired
	private UserTrainingProgrammeScheduleWeekDataRepository weekDataRepository;

	@Autowired
	private UserTrainingProgrammeScheduleDayDataRepository dayDataRepository;

	@Autowired
	private NotificationUtil notificationUtil;

	final private String ACTIVE = "ACTIVE";

	final private String COMPLETED = "COMPLETED";

	@Override
	public WorkoutSessionCompletedEventData convertData(String message) {
		return objectMapper.convertValue(JsonPath.read(message, "$.data"), WorkoutSessionCompletedEventData.class);
	}

	@Override
	public void handle(Event<WorkoutSessionCompletedEventData> event) {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		log.info("session completion user:{}", userId);
		// check whether active time slot is present
		Optional<UserTrainingProgrammeScheduleTimeSlotData> userTimeSlot = timeSlotDataRepository
				.findMoveActiveTimeslotData(userId, event.getData().getWorkoutId(), event.getData().getMoveConfigId());
		if (userTimeSlot.isPresent()) {

			moveTrainingProgrammeUtil.updateWorkoutPosition(event.getData(), "consumer");

		} else {
			log.info("active time slot not present for move : {}", userId);
		}

	}

}
