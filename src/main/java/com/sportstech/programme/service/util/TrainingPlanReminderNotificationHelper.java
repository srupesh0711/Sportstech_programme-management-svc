package com.sportstech.programme.service.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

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

import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class TrainingPlanReminderNotificationHelper {

	@Autowired
	private SchedulerUtils schedulerUtils;

	@Autowired
	private CommunicationUtils communicationUtils;

	@Autowired
	private TrainingProgrammeUtil trainingProgrammeUtil;

	@Value("${scheduler.job.group.training.plan.reminder}")
	private String jobGroup;

	@Value("${kafka.topic.notification.schedule.trigger}")
	private String notificationSchedulerTopic;

	@Value("${notification.push.training.plan.reminder.en}")
	private String templateEn;

	@Value("${notification.push.training.plan.reminder.de}")
	private String templateDe;

	@Value("${notification.push.training.plan.reminder.fr}")
	private String templateFr;

	@Value("${training.plan.reminder.delay.minutes:1440}")
	private int delayMinutes;

	@Value("${training.plan.reminder.repeat.count:2}")
	private int repeatCount;

	@Value("${training.plan.reminder.repeat.interval.minutes:60}")
	private long repeatIntervalMins;

	public void scheduleTrainingPlanReminder(Long userId, String language) {

		try {

			String jobName = "training-plan-reminder-" + userId;

			List<String> deviceTokens = trainingProgrammeUtil.fetchDeviceTokens(userId);

			if (deviceTokens.isEmpty()) {
				log.warn("No device tokens found for user {}", userId);
				return;
			}

			Instant startTime = Instant.now().plus(delayMinutes, ChronoUnit.MINUTES).atZone(ZoneId.of("Europe/Berlin"))
					.withHour(18).withMinute(0).withSecond(0).withNano(0).toInstant();

			if (startTime.isBefore(Instant.now())) {
				startTime = Instant.now().plus(1, ChronoUnit.DAYS).atZone(ZoneId.of("Europe/Berlin")).withHour(18).withMinute(0)
						.withSecond(0).withNano(0).toInstant();
			}

			Map<String, String> templateMap = Map.of("en", templateEn, "de", templateDe, "fr", templateFr);

			String templateKey = communicationUtils.pickTemplateByLang(language, templateMap);

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().templateKey(templateKey)
					.deviceTokens(deviceTokens).build();

			jobData.getData().put("type", "trainingPlanReminder");

			SchedulerEventData<SendPushNotificationRequestDTO> schedulerData = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder().name("training-plan-reminder")
					.token(AuthUtil.getAuthToken()).data(schedulerData).build();

			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Training Plan Reminder").startTime(startTime).cronJob(false).repeatCount(repeatCount)
					.repeatTime(repeatIntervalMins * 60 * 1000).triggerTopic(notificationSchedulerTopic).jobDataMap(event)
					.build();

			schedulerUtils.scheduleJob(jobInfo);

			log.info("Training plan reminder scheduled for user {}", userId);

		} catch (Exception e) {
			log.error("Error scheduling training plan reminder", e);
		}
	}

	public void cancelReminder(Long userId) {

		try {
			schedulerUtils.deleteJob("training-plan-reminder-" + userId, jobGroup);
		} catch (Exception e) {
			log.warn("Error cancelling reminder (likely didn't exist): {}", e.getMessage());
		}
	}

}
