package com.sportstech.programme.service.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.sportstech.model.programme.data.UserTrainingProgrammeData;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.sportstech.config.model.Event;
import com.sportstech.config.model.SchedulerEventData;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.model.common.SchedulerJobInfo;
import com.sportstech.model.communication.dto.SendPushNotificationRequestDTO;
import com.sportstech.util.communication.CommunicationUtils;
import com.sportstech.util.scheduler.SchedulerUtils;

import com.sportstech.programme.jpa.repository.WorkoutHistoryRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeDataRepository;

import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class InactivityNotificationHelper {

	@Autowired
	private SchedulerUtils schedulerUtils;

	@Autowired
	private CommunicationUtils communicationUtils;

	@Autowired
	private TrainingProgrammeUtil trainingProgrammeUtil;

	@Autowired
	private WorkoutHistoryRepository workoutHistoryRepository;

	@Autowired
	private UserTrainingProgrammeDataRepository userTrainingProgrammeDataRepository;

	@Value("${scheduler.job.group.inactivity.reminder:DEFAULT}")
	private String jobGroup;

	@Value("${kafka.topic.notification.schedule.trigger}")
	private String notificationSchedulerTopic;

	@Value("${notification.push.inactivity.reminder.en}")
	private String templateEn;

	@Value("${notification.push.inactivity.reminder.de}")
	private String templateDe;

	@Value("${notification.push.inactivity.reminder.fr}")
	private String templateFr;

	@Value("${inactivity.notification.reminder.delay.minutes:10080}")
	private int delayMinutes;

	@Value("${inactivity.notification.reminder.repeat.interval.minutes:10080}")
	private long repeatIntervalMinutes;

	@Value("${inactivity.notification.reminder.repeat.count:-1}")
	private int repeatCount;

	@Value("${inactivity.notification.reminder.evening-only:true}")
	private boolean eveningOnly;

	public void scheduleInactivityNotification(Long userId, String language) {

		try {

			String jobName = "inactivity-7day-" + userId;

			Instant lastWorkout = workoutHistoryRepository.findLastCompletedWorkoutTime(userId);

			Instant lastActivityTime = lastWorkout;
			if (lastActivityTime == null) {
				Optional<UserTrainingProgrammeData> activeProgram = userTrainingProgrammeDataRepository
						.findActiveProgram(userId);
				if (activeProgram.isPresent()) {
					lastActivityTime = activeProgram.get().getCreatedDate();
				}
			}

			if (lastActivityTime == null) {
				lastActivityTime = Instant.now();
			}

			List<String> deviceTokens = trainingProgrammeUtil.fetchDeviceTokens(userId);

			if (deviceTokens.isEmpty()) {
				log.warn("No device tokens found for user {}", userId);
				return;
			}

			Instant startTime = lastActivityTime.plus(delayMinutes, ChronoUnit.MINUTES).atZone(ZoneId.of("Asia/Kolkata"))
					.toInstant();

			if (eveningOnly) {
				startTime = startTime.atZone(ZoneId.of("Asia/Kolkata")).withHour(18).withMinute(0).withSecond(0).withNano(0)
						.toInstant();

				if (startTime.isBefore(Instant.now())) {
					startTime = Instant.now().plus(1, ChronoUnit.DAYS).atZone(ZoneId.of("Asia/Kolkata")).withHour(18)
							.withMinute(0).withSecond(0).withNano(0).toInstant();
				}
			}

			Map<String, String> templateMap = Map.of("en", templateEn, "de", templateDe, "fr", templateFr);

			String templateKey = communicationUtils.pickTemplateByLang(language, templateMap);

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().templateKey(templateKey)
					.deviceTokens(deviceTokens).build();

			jobData.getData().put("type", "inactivityReminder");
			jobData.getData().put("userId", userId.toString());

			SchedulerEventData<SendPushNotificationRequestDTO> schedulerData = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder().name("inactivity-7day-reminder")
					.token(AuthUtil.getAuthToken()).data(schedulerData).build();

			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Inactivity Reminder").startTime(startTime).cronJob(false).repeatCount(repeatCount)
					.repeatTime(repeatIntervalMinutes * 60 * 1000).triggerTopic(notificationSchedulerTopic).jobDataMap(event)
					.build();

			cancelInactivityNotification(userId);
			schedulerUtils.scheduleJob(jobInfo);

			log.info("Inactivity reminder scheduled for user {}", userId);

		} catch (Exception e) {
			log.error("Error scheduling inactivity notification", e);
		}
	}

	public void cancelInactivityNotification(Long userId) {

		try {
			schedulerUtils.deleteJob("inactivity-7day-" + userId, jobGroup);
		} catch (Exception e) {
			log.warn("Error cancelling inactivity notification (likely didn't exist): {}", e.getMessage());
		}
	}

}
