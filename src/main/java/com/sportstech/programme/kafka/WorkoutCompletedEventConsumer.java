package com.sportstech.programme.kafka;

import java.util.Optional;

import com.sportstech.programme.service.util.InactivityNotificationHelper;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.rest.webmvc.ResourceNotFoundException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.jayway.jsonpath.JsonPath;
import com.sportstech.config.kafka.AbstractKafkaConsumer;
import com.sportstech.config.model.Event;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.TrainingProgrammeScheduleDay;
import com.sportstech.model.programme.TrainingProgrammeScheduleWeek;
import com.sportstech.model.programme.data.UserTrainingProgrammeData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleDayData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleTimeSlotData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleWeekData;
import com.sportstech.model.programme.dto.TrainingProgrammeChallengeGoalEventData;
import com.sportstech.model.workout.kafka.WorkoutSessionCompletedEventData;
import com.sportstech.programme.jpa.repository.TrainingProgrammeRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleDayDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleTimeSlotDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleWeekDataRepository;
import com.sportstech.programme.jpa.repository.dto.UserTimeSlotDataDTO;
import com.sportstech.programme.service.util.NotificationUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@KafkaListener(id = "#{'${kafka.consumer.group.programme.training.workout.completed}'}", topics = "#{'${kafka.topic.workout.session.completed}'}")
public class WorkoutCompletedEventConsumer extends AbstractKafkaConsumer<WorkoutSessionCompletedEventData> {

	@Autowired
	private UserTrainingProgrammeDataRepository programmeDataRepository;

	@Autowired
	private UserTrainingProgrammeScheduleWeekDataRepository weekDataRepository;

	@Autowired
	private UserTrainingProgrammeScheduleDayDataRepository dayDataRepository;

	@Autowired
	private UserTrainingProgrammeScheduleTimeSlotDataRepository timeSlotDataRepository;

	@Autowired
	private TrainingProgrammeRepository trainingProgrammeRepository;

	@Value("${kafka.topic.training.prog.challenge.completed}")
	private String trainingProgrammeChallengeCompletedTopic;

	@Autowired
	private InactivityNotificationHelper inactivityNotificationHelper;

	@Autowired
	private NotificationUtil notificationUtil;

	final private String ACTIVE = "ACTIVE";

	final private String COMPLETED = "COMPLETED";

	@Override
	public void handle(Event<WorkoutSessionCompletedEventData> event) {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		Optional<UserTimeSlotDataDTO> activeTimeSlotData = programmeDataRepository.findActiveTimeslotData(userId);
		if (activeTimeSlotData.isPresent()
				&& activeTimeSlotData.get().getWorkoutid().equals(event.getData().getWorkoutId())) {
			UserTrainingProgrammeScheduleTimeSlotData timeSlotData = timeSlotDataRepository
					.findById(activeTimeSlotData.get().getId()).orElseThrow(() -> {
						throw new ResourceNotFoundException("Timeslot not found");
					});
			timeSlotData.setStatus(COMPLETED);
			timeSlotData.setWorkoutHistoryId(event.getData().getWorkoutHistoryId());
			timeSlotDataRepository.save(timeSlotData);
			String language = AuthUtil.getUserPrincipal().getLanguage();
			inactivityNotificationHelper.scheduleInactivityNotification(userId, language);

			// TODO: Update Inactivity Schedule
			notificationUtil
					.updateInactiveNotificationSchedule(timeSlotData.getDayData().getWeekData().getUserTrainingProgrammeData());

			setNextActiveTimeslot();
		}
	}

	@Override
	public WorkoutSessionCompletedEventData convertData(String message) {
		return objectMapper.convertValue(JsonPath.read(message, "$.data"), WorkoutSessionCompletedEventData.class);
	}

	private void setNextActiveTimeslot() {

		Long userId = AuthUtil.getUserPrincipal().getUserId();

		Optional<UserTimeSlotDataDTO> nextLockedTimeSlot = programmeDataRepository.findNextLockedTimeslotData(userId);

		if (nextLockedTimeSlot.isPresent()) {
			UserTrainingProgrammeScheduleTimeSlotData timeSlotData = timeSlotDataRepository
					.findById(nextLockedTimeSlot.get().getId()).orElseThrow(() -> {
						throw new ResourceNotFoundException("Timeslot not found");
					});

			Optional<UserTimeSlotDataDTO> lastCompletedTimeSlot = programmeDataRepository
					.findLastCompletedTimeslotData(userId);

			if (lastCompletedTimeSlot.isPresent()
					&& nextLockedTimeSlot.get().getWeek().equals(lastCompletedTimeSlot.get().getWeek())) {
				if (!nextLockedTimeSlot.get().getDay().equals(lastCompletedTimeSlot.get().getDay())) {
					// set last completed time slot day to completed
					UserTrainingProgrammeScheduleDayData dayData = dayDataRepository
							.findById(lastCompletedTimeSlot.get().getDayid()).orElseThrow(() -> {
								throw new ResourceNotFoundException("Day data not found");
							});
					dayData.setStatus(COMPLETED);
					dayDataRepository.save(dayData);

					// set next Locked time slot day to active
					dayData = dayDataRepository.findById(nextLockedTimeSlot.get().getDayid()).orElseThrow(() -> {
						throw new ResourceNotFoundException("Day data not found");
					});
					dayData.setStatus(ACTIVE);
					dayDataRepository.save(dayData);
				}
			} else if (lastCompletedTimeSlot.isPresent()
					&& !nextLockedTimeSlot.get().getWeek().equals(lastCompletedTimeSlot.get().getWeek())) {
				// set last completed time slot week and day to completed
				UserTrainingProgrammeScheduleWeekData weekData = weekDataRepository
						.findById(lastCompletedTimeSlot.get().getWeekid()).orElseThrow(() -> {
							throw new ResourceNotFoundException("Week data not found");
						});
				final Long completedDayId = lastCompletedTimeSlot.get().getDayid();
				weekData.getDayData().stream().filter(day -> completedDayId.equals(day.getId()))
						.forEach(day -> day.setStatus(COMPLETED));
				weekData.setStatus(COMPLETED);
				weekDataRepository.save(weekData);
				if (weekData.getWeek().getWeek() == 1) {
					notificationUtil.sendProgramWeekCompletedNotification(weekData.getUserTrainingProgrammeData().getId());
				}
				// set next Locked time slot week and day to active
				weekData = weekDataRepository.findById(nextLockedTimeSlot.get().getWeekid()).orElseThrow(() -> {
					throw new ResourceNotFoundException("Week data not found");
				});
				final Long dayId = nextLockedTimeSlot.get().getDayid();
				weekData.getDayData().stream().filter(day -> dayId.equals(day.getId())).forEach(day -> day.setStatus(ACTIVE));
				weekData.setStatus(ACTIVE);
				weekDataRepository.save(weekData);
			} else {
				// set next Locked time slot week and day to active
				UserTrainingProgrammeScheduleWeekData weekData = weekDataRepository
						.findById(nextLockedTimeSlot.get().getWeekid()).orElseThrow(() -> {
							throw new ResourceNotFoundException("Week data not found");
						});
				final Long dayId = nextLockedTimeSlot.get().getDayid();
				weekData.getDayData().stream().filter(day -> dayId.equals(day.getId())).forEach(day -> day.setStatus(ACTIVE));
				weekData.setStatus(ACTIVE);
				weekDataRepository.save(weekData);
			}

			if (StringUtils.equals("WORKOUT", nextLockedTimeSlot.get().getActivitytype())
					&& !nextLockedTimeSlot.get().getRestday()) {
				timeSlotData.setStatus(ACTIVE);
				timeSlotDataRepository.save(timeSlotData);
			} else if (StringUtils.equals("WORKOUT", nextLockedTimeSlot.get().getActivitytype())
					&& nextLockedTimeSlot.get().getRestday()) {
				timeSlotData.setStatus(COMPLETED);
				timeSlotDataRepository.save(timeSlotData);
				// TODO: if 1st rest day of week
				TrainingProgrammeScheduleDay day = timeSlotData.getDayData().getDay();
				TrainingProgrammeScheduleWeek week = timeSlotData.getDayData().getWeekData().getWeek();
				Optional<TrainingProgrammeScheduleDay> firstRestDay = week.getDays().stream().filter(d -> d.getRestDay())
						.findFirst();
				if (firstRestDay.isPresent() && firstRestDay.get().getId().equals(day.getId())) {
					if (week.getWeek().equals(1l)) {
						// if week 1 - send notification
						notificationUtil.scheduleWeek1RestDayNotification(
								timeSlotData.getDayData().getWeekData().getUserTrainingProgrammeData());
					} else if (week.getWeek().equals(2l)) {
						// if week 2 - send notification
						notificationUtil.scheduleWeek2RestDayNotification(
								timeSlotData.getDayData().getWeekData().getUserTrainingProgrammeData());
					}
				}
				setNextActiveTimeslot();
			}
		} else {
			Optional<UserTimeSlotDataDTO> lastCompletedTimeSlot = programmeDataRepository
					.findLastCompletedTimeslotData(userId);
			if (lastCompletedTimeSlot.isPresent()) {
				// set last completed time slot week and day to completed
				UserTrainingProgrammeScheduleWeekData weekData = weekDataRepository
						.findById(lastCompletedTimeSlot.get().getWeekid()).orElseThrow(() -> {
							throw new ResourceNotFoundException("Week data not found");
						});
				final Long completedDayId = lastCompletedTimeSlot.get().getDayid();
				weekData.getDayData().stream().filter(day -> completedDayId.equals(day.getId()))
						.forEach(day -> day.setStatus(COMPLETED));
				weekData.setStatus(COMPLETED);
				weekDataRepository.save(weekData);
			}
			// set program to completed
			Optional<UserTrainingProgrammeData> programmeData = programmeDataRepository.findActiveProgram(userId);
			if (programmeData.isPresent()) {
				programmeData.get().setStatus(COMPLETED);
				programmeDataRepository.save(programmeData.get());

				String token = AuthUtil.getAuthToken();
				TrainingProgrammeChallengeGoalEventData eventData = TrainingProgrammeChallengeGoalEventData.builder()
						.trainingProgrammeId(programmeData.get().getProgramme().getId())
						.userTrainingDataId(programmeData.get().getId()).userId(userId).build();
				Event<TrainingProgrammeChallengeGoalEventData> trainingProgrammeChallengeCompletedEvent = Event
						.<TrainingProgrammeChallengeGoalEventData>builder().name("training-programme-challenge-completed")
						.token(token).data(eventData).build();

				kafkaUtil.sendMessage(trainingProgrammeChallengeCompletedTopic, trainingProgrammeChallengeCompletedEvent);

				TrainingProgramme trainingProgramme = trainingProgrammeRepository
						.findById(programmeData.get().getProgramme().getId()).orElseThrow(() -> {
							throw new ResourceNotFoundException("Training Programme not found");
						});
				trainingProgramme.getAnalytics().setCompletedCount(trainingProgramme.getAnalytics().getCompletedCount() + 1);
				trainingProgrammeRepository.save(trainingProgramme);
				inactivityNotificationHelper.cancelInactivityNotification(userId);

				// TODO: Stop Inactivity Schedule
				notificationUtil.deleteInactiveNotificationSchedule(programmeData.get());

				notificationUtil.sendProgramCompletedNotification(programmeData.get().getId());
			}

		}
	}

}
