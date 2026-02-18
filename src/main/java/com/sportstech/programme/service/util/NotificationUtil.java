package com.sportstech.programme.service.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.rest.webmvc.ResourceNotFoundException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import com.sportstech.config.model.Event;
import com.sportstech.config.model.SchedulerEventData;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.model.common.SchedulerJobInfo;
import com.sportstech.model.common.dto.UpdateSchedulerDTO;
import com.sportstech.model.communication.dto.SendEmailRequestDTO;
import com.sportstech.model.communication.dto.SendPushNotificationRequestDTO;
import com.sportstech.model.programme.data.UserTrainingProgrammeData;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.model.user.User;
import com.sportstech.programme.controller.dto.ScheduleDayProjection;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleTimeSlotDataRepository;
import com.sportstech.programme.jpa.repository.view.UserTrainingProgrammeViewRepository;
import com.sportstech.programme.service.util.dto.MoveWorkoutTimeDTO;
import com.sportstech.programme.service.util.dto.ScheduleDayStatusDTO;
import com.sportstech.util.communication.CommunicationUtils;
import com.sportstech.util.scheduler.SchedulerUtils;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class NotificationUtil {

	// Analytics Event Name Constants
	private static final String EVENT_PUSH_DAY0_SENT = "stm_push_day0_sent";

	private static final String EVENT_PUSH_USUAL_TIME_SENT = "stm_push_usual_time_sent";

	private static final String EVENT_PUSH_48H_INACTIVE_SENT = "stm_push_48h_inactive_sent";

	private static final String EVENT_PUSH_ALMOST_THERE_SENT = "stm_push_almost_there_sent";

	// Notification Type Constants
	private static final String NOTIFICATION_TYPE_DAY0 = "day0";

	private static final String NOTIFICATION_TYPE_USUAL_TIME = "usual_time";

	private static final String NOTIFICATION_TYPE_48H_INACTIVE = "48h_inactive";

	private static final String NOTIFICATION_TYPE_ALMOST_THERE = "almost_there";

	@Value("${nofitication.email.programme.started.en}")
	private String programStartedEmailTemplateKeyEnglish;

	@Value("${nofitication.email.programme.started.de}")
	private String programStartedEmailTemplateKeyGerman;

	@Value("${nofitication.email.programme.started.fr}")
	private String programStartedEmailTemplateKeyFrench;

	@Value("${nofitication.email.programme.week.completed.en}")
	private String programWeekCompletedEmailTemplateKeyEnglish;

	@Value("${nofitication.email.programme.week.completed.de}")
	private String programWeekCompletedEmailTemplateKeyGerman;

	@Value("${nofitication.email.programme.week.completed.fr}")
	private String programWeekCompletedEmailTemplateKeyFrench;

	@Value("${nofitication.email.programme.completed.en}")
	private String programCompletedEmailTemplateKeyEnglish;

	@Value("${nofitication.email.programme.completed.de}")
	private String programCompletedEmailTemplateKeyGerman;

	@Value("${nofitication.email.programme.completed.fr}")
	private String programCompletedEmailTemplateKeyFrench;

	@Value("${url.api.base}${url.api.deeplink.trainingprogramme}")
	private String deeplinkTrainingProgramme;

	@Value("${url.api.base}${url.api.deeplink.workout}")
	private String deeplinkWorkouts;

	@Value("${url.api.base}${url.api.deeplink.recipe}")
	private String deeplinkRecipe;

	// Push Notification

	@Value("${kafka.topic.notification.schedule.trigger}")
	private String trainingProgrammeNotificationScheduleTriggerTopic;

	@Value("${notification.push.programme.week1.rest.de}")
	private String week1RestDayTemplateKeyDe;

	@Value("${notification.push.programme.week1.rest.en}")
	private String week1RestDayTemplateKeyEn;

	@Value("${notification.push.programme.week1.rest.fr}")
	private String week1RestDayTemplateKeyFr;

	@Value("${notification.push.programme.week2.rest.de}")
	private String week2RestDayTemplateKeyDe;

	@Value("${notification.push.programme.week2.rest.en}")
	private String week2RestDayTemplateKeyEn;

	@Value("${notification.push.programme.week2.rest.fr}")
	private String week2RestDayTemplateKeyFr;

	@Value("${notification.push.programme.user.inactive.de}")
	private String userInactiveTemplateKeyDe;

	@Value("${notification.push.programme.user.inactive.en}")
	private String userInactiveTemplateKeyEn;

	@Value("${notification.push.programme.user.inactive.fr}")
	private String userInactiveTemplateKeyFr;

	@Value("${training.program.user.inactive.schedule.days}")
	private Long inactiveScheduleDays;

	@Value("${notification.push.programme.missed.session.de}")
	private String missedSessionNotificationTemplateKeyDe;

	@Value("${notification.push.programme.missed.session.en}")
	private String missedSessionNotificationTemplateKeyEn;

	@Value("${notification.push.programme.missed.session.fr}")
	private String missedSessionNotificationTemplateKeyFr;

	@Value("${notification.missed-session.delay-minutes}")
	private int missedSessionNotificationDelayMinutes;

	@Value("${notification.push.programme.day0.nudge.de}")
	private String day0NudgeTemplateKeyDe;

	@Value("${notification.push.programme.day0.nudge.en}")
	private String day0NudgeTemplateKeyEn;

	@Value("${notification.day0-nudge.delay-seconds}")
	private long day0NudgeDelaySeconds;

	@Value("${notification.push.programme.scaling.regress.en}")
	private String progressScalingRegressEn;

	@Value("${notification.push.programme.scaling.regress.de}")
	private String progressScalingRegressDe;

	@Value("${notification.push.programme.scaling.mild_regress.en}")
	private String progressScalingMildRegressEn;

	@Value("${notification.push.programme.scaling.mild_regress.de}")
	private String progressScalingMildRegressDe;

	@Value("${notification.push.programme.scaling.maintain.en}")
	private String progressScalingMaintainEn;

	@Value("${notification.push.programme.scaling.maintain.de}")
	private String progressScalingMaintainDe;

	@Value("${notification.push.programme.scaling.mild_progress.en}")
	private String progressScalingMildProgressEn;

	@Value("${notification.push.programme.scaling.mild_progress.de}")
	private String progressScalingMildProgressDe;

	@Value("${notification.push.programme.scaling.progress.en}")
	private String progressScalingProgressEn;

	@Value("${notification.push.programme.scaling.progress.de}")
	private String progressScalingProgressDe;

	@Value("${notification.push.programme.scaling.progress.advanced.en}")
	private String progressScalingProgressAdvancedEn;

	@Value("${notification.push.programme.scaling.progress.advanced.de}")
	private String progressScalingProgressAdvancedDe;

	@Value("${notification.push.programme.almost.there.en}")
	private String almostThereReminderEn;

	@Value("${notification.push.programme.almost.there.de}")
	private String almostThereReminderDe;

	@Value("${notification.push.usual.time.reminder.en}")
	private String usualTimeReminderKeyEn;

	@Value("${notification.push.usual.time.reminder.de}")
	private String usualTimeReminderKeyDe;

	@Value("${notification.push.usual.time.reminder.fr}")
	private String usualTimeReminderKeyFr;

	@Value("${notification.push.inactive.reminder.en}")
	private String inactivity48HourKeyEn;

	@Value("${notification.push.inactive.reminder.de}")
	private String inactivity48HourKeyDe;

	@Value("${schedule.48hrs.inactivity.delay-minutes}")
	private Long schedule48hrsInactivityTime;

	@Value("${rest.days.minutes}")
	private Long restDaysMinutes;

	@Value("${gap.between.rest.days}")
	private Long gapBetweenRestDays;

	@Value("${minimum.days.required}")
	private Integer minDaysRequired;

	@Autowired
	private UserTrainingProgrammeScheduleTimeSlotDataRepository scheduleTimeSlotDataRepository;

	@Autowired
	private AuthUtil authUtil;

	@Autowired
	private CommunicationUtils communicationUtils;

	@Autowired
	private SchedulerUtils schedulerUtils;

	@Autowired
	private UserTrainingProgrammeViewRepository trainingProgrammeViewRepository;

	@Autowired
	private RestTemplate restTemplate;

	@Value("${event.analytics.beacon.service.url}")
	private String eventAnalyticsBeaconUrl;

	public void sendProgramStartedNotification(Long userTrainingProgrammeId) {
		if (!emailDoesNotExist()) {
			Map<String, String> templateKeys = Map.of("en", programStartedEmailTemplateKeyEnglish, "de",
					programStartedEmailTemplateKeyGerman, "fr", programStartedEmailTemplateKeyFrench);
			sendEmail(userTrainingProgrammeId, templateKeys);
		}
	}

	public void sendProgramCompletedNotification(Long userTrainingProgrammeId) {
		if (!emailDoesNotExist()) {
			Map<String, String> templateKeys = Map.of("en", programCompletedEmailTemplateKeyEnglish, "de",
					programCompletedEmailTemplateKeyGerman, "fr", programCompletedEmailTemplateKeyFrench);
			sendEmail(userTrainingProgrammeId, templateKeys);
		}
	}

	public void sendProgramWeekCompletedNotification(Long userTrainingProgrammeId) {
		if (!emailDoesNotExist()) {
			Map<String, String> templateKeys = Map.of("en", programWeekCompletedEmailTemplateKeyEnglish, "de",
					programWeekCompletedEmailTemplateKeyGerman, "fr", programWeekCompletedEmailTemplateKeyFrench);
			sendEmail(userTrainingProgrammeId, templateKeys);
		}
	}

	private void sendEmail(Long userTrainingProgrammeId, Map<String, String> templateKeysByLang) {
		UserTrainingProgramme trainingProgramme = trainingProgrammeViewRepository.findById(userTrainingProgrammeId)
				.orElseThrow(() -> {
					throw new ResourceNotFoundException("Training Programme Data Not Found");
				});

		User user = trainingProgramme.getUser();
		boolean isSubscribedToNewsletter = Objects.nonNull(user.getPersonaDetails())
				&& Objects.nonNull(user.getPersonaDetails().getCustomer())
				&& Objects.nonNull(user.getPersonaDetails().getCustomer().getNewsLetter())
				&& user.getPersonaDetails().getCustomer().getNewsLetter();
		if (isSubscribedToNewsletter) {
			String firstName = "";

			Optional<String> splitName = Arrays.<String>asList(user.getName().split(" ")).stream().findFirst();
			if (splitName.isPresent()) {
				firstName = splitName.get();
			} else {
				splitName = Arrays.<String>asList(user.getEmail().split("@")).stream().findFirst();
				firstName = splitName.get();
			}

			Map<String, Object> subjectTokenMap = new HashMap<>();
			subjectTokenMap.put("userName", firstName);

			Map<String, Object> bodyTokenMap = new HashMap<>();
			bodyTokenMap.put("userName", firstName);
			bodyTokenMap.put("email", user.getEmail());
			bodyTokenMap.put("deeplinkWorkouts", deeplinkWorkouts);
			bodyTokenMap.put("deeplinkRecipe", deeplinkRecipe);
			bodyTokenMap.put("deeplinkTraingprogramme", deeplinkTrainingProgramme);

			String result = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeysByLang);
			SendEmailRequestDTO request = SendEmailRequestDTO.builder().emailAddress(user.getEmail()).templateKey(result)
					.subjectTokenMap(subjectTokenMap).bodyTokenMap(bodyTokenMap).build();

			communicationUtils.sendEmail(request);
		}
	}

	public void scheduleUserInactiveNotification(UserTrainingProgrammeData programmeData) {

		List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
				.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());

		if (CollectionUtils.isNotEmpty(deviceTokens)) {
			Long repeatTime = Long.valueOf(1000 * 60 * 60 * 24 * 7);
			Instant startTime = Instant.now().plus(inactiveScheduleDays, ChronoUnit.DAYS).atZone(ZoneOffset.UTC).withHour(17)
					.withMinute(0).withSecond(0).withNano(0).toInstant();

			String jobName = String.format("tpinactive-%d-%d", programmeData.getProgramme().getId(),
					programmeData.getUser().getId());
			String jobGroup = "training-programme-user-inactive";

			Map<String, String> templateKeys = Map.of("en", userInactiveTemplateKeyEn, "de", userInactiveTemplateKeyDe, "fr",
					userInactiveTemplateKeyFr);
			String templateKey = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeys);

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().templateKey(templateKey)
					.deviceTokens(deviceTokens).build();

			jobData.getData().put("type", "active_training_plan");

			SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder()
					.name("training-programme-user-inactive-notification").token(AuthUtil.getAuthToken()).data(data).build();

			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Schedule Notification for inactive users").startTime(startTime).repeatCount(-1)
					.repeatTime(repeatTime).cronJob(false).triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic)
					.jobDataMap(event).build();

			schedulerUtils.scheduleJob(jobInfo);
		}

	}

	public void deleteInactiveNotificationSchedule(UserTrainingProgrammeData programmeData) {
		String jobName = String.format("tpinactive-%d-%d", programmeData.getProgramme().getId(),
				programmeData.getUser().getId());
		String jobGroup = "training-programme-user-inactive";
		try {
			schedulerUtils.deleteJob(jobName, jobGroup);
		} catch (Exception e) {
			log.info("No Jobs to delete.");
		}
	}

	public void updateInactiveNotificationSchedule(UserTrainingProgrammeData programmeData) {
		String jobName = String.format("tpinactive-%d-%d", programmeData.getProgramme().getId(),
				programmeData.getUser().getId());
		String jobGroup = "training-programme-user-inactive";
		Long repeatTime = Long.valueOf(1000 * 60 * 60 * 24 * 7);
		Instant startTime = Instant.now().plus(inactiveScheduleDays, ChronoUnit.DAYS).atZone(ZoneOffset.UTC).withHour(17)
				.withMinute(0).withSecond(0).withNano(0).toInstant();

		UpdateSchedulerDTO jobInfo = UpdateSchedulerDTO.builder().jobName(jobName).jobGroup(jobGroup).startTime(startTime)
				.repeatCount(-1).repeatTime(repeatTime).build();

		schedulerUtils.rescheduleJob(jobInfo);
	}

	public void scheduleWeek1RestDayNotification(UserTrainingProgrammeData programmeData) {

		List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
				.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());

		if (CollectionUtils.isNotEmpty(deviceTokens)) {
			Instant startTime = Instant.now().plus(1l, ChronoUnit.DAYS).atZone(ZoneOffset.UTC).withHour(17).withMinute(0)
					.withSecond(0).withNano(0).toInstant();

			String jobName = String.format("rd1-%d-%d", programmeData.getProgramme().getId(),
					programmeData.getUser().getId());
			String jobGroup = "training-programme-week1-rest-day";
			Map<String, String> templateKeys = Map.of("en", week1RestDayTemplateKeyEn, "de", week1RestDayTemplateKeyDe, "fr",
					week1RestDayTemplateKeyFr);
			String templateKey = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeys);

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().templateKey(templateKey)
					.deviceTokens(deviceTokens).build();

			jobData.getData().put("type", "recipe");

			SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder()
					.name("training-programme-rest-day-notification").token(AuthUtil.getAuthToken()).data(data).build();

			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Schedule Notification for rest day").startTime(startTime).repeatCount(0).repeatTime(1l)
					.cronJob(false).triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic).jobDataMap(event).build();

			schedulerUtils.scheduleJob(jobInfo);
		}

	}

	public void scheduleWeek2RestDayNotification(UserTrainingProgrammeData programmeData) {

		List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
				.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());

		if (CollectionUtils.isNotEmpty(deviceTokens)) {
			Instant startTime = Instant.now().plus(1l, ChronoUnit.DAYS).atZone(ZoneOffset.UTC).withHour(17).withMinute(0)
					.withSecond(0).withNano(0).toInstant();

			String jobName = String.format("rd2-%d-%d", programmeData.getProgramme().getId(),
					programmeData.getUser().getId());
			String jobGroup = "training-programme-week2-rest-day";
			Map<String, String> templateKeys = Map.of("en", week1RestDayTemplateKeyEn, "de", week1RestDayTemplateKeyDe, "fr",
					week1RestDayTemplateKeyFr);
			String templateKey = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeys);

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().templateKey(templateKey)
					.deviceTokens(deviceTokens).build();

			jobData.getData().put("type", "Yoga");

			SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder()
					.name("training-programme-rest-day-notification").token(AuthUtil.getAuthToken()).data(data).build();

			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Schedule Notification for rest day").startTime(startTime).repeatCount(0).repeatTime(1l)
					.cronJob(false).triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic).jobDataMap(event).build();

			schedulerUtils.scheduleJob(jobInfo);
		}
	}

	public void scheduleMissedMoveSessionNotification(UserTrainingProgrammeData programmeData) {
		List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
				.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());

		if (CollectionUtils.isNotEmpty(deviceTokens)) {
			Instant startTime = Instant.now().plus(missedSessionNotificationDelayMinutes, ChronoUnit.MINUTES);

			String jobName = String.format("mtp-%d-%d", programmeData.getProgramme().getId(),
					programmeData.getUser().getId());
			String jobGroup = "move-training-programme-session-missed";
			Map<String, String> templateKeyMap = Map.of("en", missedSessionNotificationTemplateKeyEn, "de",
					missedSessionNotificationTemplateKeyDe, "fr", missedSessionNotificationTemplateKeyFr);
			String templateKey = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeyMap);
			List<String> templateKeys = new ArrayList<>(templateKeyMap.values());

			Map<String, String> programeData = new HashMap<>();
			programeData.put("userProgrammeId", programmeData.getId().toString());
			programeData.put("type", "MOVE_TRAINING_PROGRAMME");

			Map<String, Object> actionData = new HashMap<>();
			actionData.put("type", "MOVE_TRAINING_PROGRAMME");
			programeData.put("userProgrammeId", programmeData.getId().toString());

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().deviceTokens(deviceTokens)
					.user(User.builder().id(programmeData.getUser().getId()).build()).silent(false).data(programeData)
					.templateKey(templateKey).actionType("INTERNAL_REDIRECTION").actionData(actionData).templateKeys(templateKeys)
					.build();

			SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder()
					.name("training-programme-session-missed-notification").token(AuthUtil.getAuthToken()).data(data).build();

			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Schedule Notification for missed session").startTime(startTime).repeatCount(0).repeatTime(1l)
					.cronJob(false).triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic).jobDataMap(event).build();

			schedulerUtils.scheduleJob(jobInfo);
		}

	}

	public void deleteMissedSessionNotificationSchedule(UserTrainingProgrammeData programmeData) {
		String jobName = String.format("mtp-%d-%d", programmeData.getProgramme().getId(), programmeData.getUser().getId());
		String jobGroup = "move-training-programme-session-missed";
		try {
			schedulerUtils.deleteJob(jobName, jobGroup);
		} catch (Exception e) {
			log.info("No Jobs to delete.");
		}

	}

	public void scheduleDay0NudgeNotification(UserTrainingProgrammeData programmeData) {
		// Check if user has completed any workouts - only send if they're still on Day
		// 0
		boolean hasCompletedWorkout = trainingProgrammeViewRepository
				.hasCompletedAnyWorkout(programmeData.getUser().getId(), programmeData.getProgramme().getId());

		if (hasCompletedWorkout) {
			log.info("User {} has already completed workouts for programme {}. Skipping Day-0 Nudge notification.",
					programmeData.getUser().getId(), programmeData.getProgramme().getId());
			return;
		}

		List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
				.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());

		log.info("Day-0 Nudge - User ID: {}, Programme ID: {}, Device tokens found: {}, Tokens: {}",
				programmeData.getUser().getId(), programmeData.getProgramme().getId(), deviceTokens.size(), deviceTokens);

		if (CollectionUtils.isNotEmpty(deviceTokens)) {
			Instant startTime = Instant.now().plusSeconds(day0NudgeDelaySeconds);

			String jobName = String.format("day0nudge-%d-%d", programmeData.getProgramme().getId(),
					programmeData.getUser().getId());
			String jobGroup = "training-programme-day0-nudge";

			Map<String, String> templateKeys = Map.of("en", day0NudgeTemplateKeyEn, "de", day0NudgeTemplateKeyDe, "fr",
					day0NudgeTemplateKeyDe);
			String templateKey = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeys);
			List<String> templateKeyList = new ArrayList<>(templateKeys.values());
			Map<String, String> programeData = new HashMap<>();
			programeData.put("userProgrammeId", programmeData.getId().toString());
			programeData.put("type", "MOVE_TRAINING_PROGRAMME");

			Map<String, Object> actionData = new HashMap<>();
			actionData.put("type", "MOVE_TRAINING_PROGRAMME");
			programeData.put("userProgrammeId", programmeData.getId().toString());

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().deviceTokens(deviceTokens)
					.user(User.builder().id(programmeData.getUser().getId()).build()).silent(false).data(programeData)
					.templateKey(templateKey).actionType("INTERNAL_REDIRECTION").actionData(actionData)
					.templateKeys(templateKeyList).build();

			jobData.getData().put("type", "active_training_plan");
			jobData.getData().put("notification_type", NOTIFICATION_TYPE_DAY0);

			SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder()
					.name("training-programme-day0-nudge-notification").token(AuthUtil.getAuthToken()).data(data).build();

			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Schedule Notification for Day-0 Nudge").startTime(startTime).repeatCount(0).repeatTime(1l)
					.cronJob(false).triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic).jobDataMap(event).build();

			schedulerUtils.scheduleJob(jobInfo);

			log.info("Scheduled Day-0 Nudge notification for user {} (programme {}) at {}", programmeData.getUser().getId(),
					programmeData.getProgramme().getId(), startTime);

			// Track analytics event for Day-0 Nudge scheduling
			long hoursSincePlanGenerated = ChronoUnit.HOURS.between(programmeData.getCreatedDate(), Instant.now());
			Map<String, Object> eventProps = new HashMap<>();
			eventProps.put("user_id", programmeData.getUser().getId());
			eventProps.put("programme_id", programmeData.getProgramme().getId());
			eventProps.put("hours_since_plan_generated", hoursSincePlanGenerated);
			sendAnalyticsEvent(EVENT_PUSH_DAY0_SENT, programmeData.getUser().getId(), eventProps);
		} else {
			log.warn("No device tokens found for user {}. Cannot schedule Day-0 Nudge notification.",
					programmeData.getUser().getId());
		}
	}

	public void deleteDay0NudgeNotificationSchedule(UserTrainingProgrammeData programmeData) {
		String jobName = String.format("day0nudge-%d-%d", programmeData.getProgramme().getId(),
				programmeData.getUser().getId());
		String jobGroup = "training-programme-day0-nudge";
		try {
			schedulerUtils.deleteJob(jobName, jobGroup);
		} catch (Exception e) {
			log.info("No Day-0 Nudge Jobs to delete.");
		}
	}

	private boolean emailDoesNotExist() {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		return trainingProgrammeViewRepository.checkIfEmailDoesNotExist(userId);
	}

	// Sending progress scaling notification after weekly feedback submission.
	public void sendProgressScalingNotification(UserTrainingProgrammeData programmeData, String action, double wrsScore) {
		try {
			List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
					.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());

			if (CollectionUtils.isEmpty(deviceTokens)) {
				log.info("No device tokens for progress scaling notification - user: {}", programmeData.getUser().getId());
				return;
			}

			String language = authUtil.getLanguage();
			String level = programmeData.getProgramme().getLevel();
			String templateKey = getProgressScalingTemplateKey(action, wrsScore, level, language);

			if (templateKey == null) {
				log.warn("No template found for progress scaling - action: {}, level: {}, lang: {}", action, level, language);
				return;
			}

			Map<String, String> programeData = new HashMap<>();
			programeData.put("userProgrammeId", programmeData.getId().toString());
			programeData.put("type", "MOVE_TRAINING_PROGRAMME");

			Map<String, Object> actionData = new HashMap<>();
			actionData.put("type", "MOVE_TRAINING_PROGRAMME");
			programeData.put("userProgrammeId", programmeData.getId().toString());

			SendPushNotificationRequestDTO request = SendPushNotificationRequestDTO.builder().deviceTokens(deviceTokens)
					.user(User.builder().id(programmeData.getUser().getId()).build()).silent(false).data(programeData)
					.templateKey(templateKey).actionType("INTERNAL_REDIRECTION").actionData(actionData).build();

			communicationUtils.sendPushNotification(request);
			log.info("Progress scaling notification sent - user: {}, action: {}, WRS: {}", programmeData.getUser().getId(),
					action, wrsScore);
		} catch (Exception e) {
			log.error("Failed to send progress scaling notification", e);
		}
	}

	private String getProgressScalingTemplateKey(String action, double wrsScore, String level, String language) {
		boolean isGerman = "de".equalsIgnoreCase(language);

		if ("REGRESS".equalsIgnoreCase(action)) {
			return wrsScore < 0.7 ? (isGerman ? progressScalingRegressDe : progressScalingRegressEn)
					: (isGerman ? progressScalingMildRegressDe : progressScalingMildRegressEn);
		} else if ("MAINTAIN".equalsIgnoreCase(action)) {
			return isGerman ? progressScalingMaintainDe : progressScalingMaintainEn;
		} else if ("PROGRESS".equalsIgnoreCase(action)) {
			if (wrsScore >= 3.4) {
				if ("ADVANCED".equalsIgnoreCase(level)) {
					return isGerman ? progressScalingProgressAdvancedDe : progressScalingProgressAdvancedEn;
				}
				return isGerman ? progressScalingProgressDe : progressScalingProgressEn;
			}
			return isGerman ? progressScalingMildProgressDe : progressScalingMildProgressEn;
		}
		return null;
	}

	// Send "Almost There" reminder when user completes ≥70% of week sessions.

	public void sendAlmostThereReminder(UserTrainingProgrammeData userTrainingProgramme) {
		try {
			log.info("Sending Almost There reminder for user programme: {}", userTrainingProgramme.getId());

			String language = authUtil.getLanguage();
			String templateKey = "de".equalsIgnoreCase(language) ? almostThereReminderDe : almostThereReminderEn;

			List<String> deviceTokens = trainingProgrammeViewRepository
					.getDeviceTokenDetails(userTrainingProgramme.getUser().getId()).stream().filter(Objects::nonNull)
					.map(dto -> dto.getToken()).collect(Collectors.toList());

			if (deviceTokens.isEmpty()) {
				log.warn("No device tokens found for Almost There reminder - user: {}",
						userTrainingProgramme.getUser().getId());
				return;
			}

			Map<String, String> programeData = new HashMap<>();
			programeData.put("userProgrammeId", userTrainingProgramme.getId().toString());
			programeData.put("type", "MOVE_TRAINING_PROGRAMME");

			Map<String, Object> actionData = new HashMap<>();
			actionData.put("type", "MOVE_TRAINING_PROGRAMME");
			programeData.put("userProgrammeId", userTrainingProgramme.getId().toString());

			SendPushNotificationRequestDTO request = SendPushNotificationRequestDTO.builder().deviceTokens(deviceTokens)
					.user(User.builder().id(userTrainingProgramme.getUser().getId()).build()).silent(false).data(programeData)
					.templateKey(templateKey).actionType("INTERNAL_REDIRECTION").actionData(actionData).build();

			communicationUtils.sendPushNotification(request);

			log.info("Almost There reminder sent - user: {}, programme: {}", userTrainingProgramme.getUser().getId(),
					userTrainingProgramme.getId());

			// Track analytics event for Almost There reminder scheduling
			Integer completedSessions = getCompletedSessionsCount(userTrainingProgramme);
			Integer totalSessions = getTotalSessionsCount(userTrainingProgramme);
			Map<String, Object> eventProps = new HashMap<>();
			eventProps.put("user_id", userTrainingProgramme.getUser().getId());
			eventProps.put("programme_id", userTrainingProgramme.getProgramme().getId());
			eventProps.put("completed_sessions", completedSessions);
			eventProps.put("total_sessions", totalSessions);
			sendAnalyticsEvent(EVENT_PUSH_ALMOST_THERE_SENT, userTrainingProgramme.getUser().getId(), eventProps);

		} catch (Exception e) {
			log.error("Failed to send Almost There reminder for user programme: {}", userTrainingProgramme.getId(), e);
		}
	}

	public void scheduleUsualTimeReminder(UserTrainingProgrammeData programmeData) {
		Long userId = programmeData.getUser().getId();
		ZoneId cet = ZoneId.of("CET");
		LocalDate today = LocalDate.now(cet);
		log.info("Current date (CET): {}", today);

		LocalDate signupDate = programmeData.getCreatedDate().atZone(cet).toLocalDate();
		log.info("User signup date: {}, Today: {}", signupDate, today);
		if (today.equals(signupDate)) {
			return;
		}
		List<ScheduleDayStatusDTO> scheduleDays = getScheduleDayStatuses(userId);
		log.info("Schedule days fetched: {}", scheduleDays.size());

		int consecutiveRestDays = countConsecutiveRestDaysAhead(scheduleDays);
		log.info("Consecutive REST days ahead: {}", consecutiveRestDays);

		// Optional<String> activityTypeOpt =
		// scheduleTimeSlotDataRepository.findCurrentActivityType(userId);

		Long currentMoveConfigId = scheduleTimeSlotDataRepository.findCurrentMoveConfigId(userId)
				.orElseThrow(() -> new ResourceNotFoundException("Move config id not found"));

		log.info("Current move config ID: {}", currentMoveConfigId);
		Instant fourteenDaysAgo = ZonedDateTime.now(cet).minusDays(14).toInstant();
		log.info("Querying workouts from: {} onwards", fourteenDaysAgo);

		List<MoveWorkoutTimeDTO> queryResult = scheduleTimeSlotDataRepository
				.findCompletedWorkoutEndTimes(userId, fourteenDaysAgo).orElse(Collections.emptyList());

		log.info("Found {} completed workouts in last 14 days", queryResult.size());

		if (queryResult.size() < minDaysRequired) {
			return;
		}

		List<Instant> workoutEndTimes = queryResult.stream().map(MoveWorkoutTimeDTO::getEndTime).toList();

		log.debug("Workout end times: {}", workoutEndTimes);
		Map<LocalDate, List<Instant>> workoutsByDay = workoutEndTimes.stream()
				.collect(Collectors.groupingBy(instant -> instant.atZone(cet).toLocalDate()));

		log.info("Workouts grouped by day: {} unique days", workoutsByDay.size());
		workoutsByDay.entrySet().stream().sorted(Map.Entry.comparingByKey())
				.forEach(entry -> log.info("  {}: {} workout(s) at times: {}", entry.getKey(), entry.getValue().size(),
						entry.getValue().stream().map(instant -> instant.atZone(cet).toLocalTime()).collect(Collectors.toList())));
		Map<LocalDate, List<Long>> moveConfigIdsByDay = queryResult.stream()
				.collect(Collectors.groupingBy(dto -> dto.getEndTime().atZone(cet).toLocalDate(),
						Collectors.mapping(MoveWorkoutTimeDTO::getMoveConfigId, Collectors.toList())));

		log.info("Move config IDs grouped by day: {} unique days", moveConfigIdsByDay.size());
		moveConfigIdsByDay.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(
				entry -> log.info("  {}: {} config ID(s) - {}", entry.getKey(), entry.getValue().size(), entry.getValue()));
		if (hasCompletedTodaysWorkout(workoutsByDay, moveConfigIdsByDay, today, currentMoveConfigId)) {
			log.info("EXITING: User already completed today's workout for move config {}", currentMoveConfigId);
			return;
		}
		boolean hasMultipleWorkouts = workoutsByDay.values().stream().anyMatch(list -> list.size() > 1);
		if (hasMultipleWorkouts) {
			log.info("EXITING: User has multiple workouts on at least one day");
			return;
		}

		if (!hasConsecutiveActiveDays(workoutsByDay.keySet(), minDaysRequired)) {
			log.info("EXITING: No {} consecutive active days found", minDaysRequired);
			return;
		}

		ZonedDateTime triggerTime = calculateTriggerTime(workoutEndTimes, consecutiveRestDays, cet);
		if (triggerTime == null) {
			log.info("EXITING: trigger time is null");
			return;
		}
		log.info("trigger time for this user {}", triggerTime.toString());
		scheduleUsualTimeNotificationJob(programmeData, triggerTime.toInstant());
	}

	public void deleteUsualTimeNotificationJob(UserTrainingProgrammeData programmeData) {
		String jobName = String.format("usual-time-%d-%d", programmeData.getProgramme().getId(),
				programmeData.getUser().getId());
		String jobGroup = "usual-time-reminder";

		try {
			schedulerUtils.deleteJob(jobName, jobGroup);
			log.info("Deleted scheduled job: jobName={}, jobGroup={}", jobName, jobGroup);
		} catch (Exception e) {
			log.error("Failed to delete scheduled job: jobName={}, jobGroup={}, error={}", jobName, jobGroup, e.getMessage(),
					e);
		}
	}

	private void sendAnalyticsEvent(String eventName, Long userId, Map<String, Object> eventProps) {
		try {
			Map<String, Object> eventDataMap = new HashMap<>();
			eventDataMap.put("eventType", eventName);
			eventDataMap.put("eventName", eventName);
			eventDataMap.put("eventPlatforms", Collections.emptyList());
			eventDataMap.put("eventProperties", eventProps);
			eventDataMap.put("userProperties", Collections.singletonMap("email", ""));
			eventDataMap.put("profileAttributes", Collections.emptyMap());
			eventDataMap.put("userId", userId);

			Map<String, Object> payload = new HashMap<>();
			payload.put("eventData", Collections.singletonList(eventDataMap));

			HttpHeaders headers = new HttpHeaders();
			headers.setContentType(MediaType.APPLICATION_JSON);
			try {
				headers.set("Authorization", "Bearer " + AuthUtil.getAuthToken());
			} catch (Exception e) {
				log.warn("Could not get auth token for analytics event");
			}

			HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

			String url = eventAnalyticsBeaconUrl.replaceAll("/$", "") + "/mobile/event/log";
			restTemplate.postForEntity(url, entity, String.class);

		} catch (Exception e) {
			log.error("Failed to send analytics event via beacon", e);
		}
	}

	private ZonedDateTime calculateTriggerTime(List<Instant> workoutEndTimes, int consecutiveRestDays, ZoneId zoneId) {
		log.info("Calculating trigger time from {} workouts", workoutEndTimes.size());

		Map<String, Long> bucketCounts = workoutEndTimes.stream()
				.map(instant -> getTimeBucket(instant.atZone(zoneId).toLocalTime())).filter(Objects::nonNull)
				.collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

		if (bucketCounts.isEmpty()) {
			return null;
		}

		String peakBucket = Collections.max(bucketCounts.entrySet(), Map.Entry.comparingByValue()).getKey();
		Long peakCount = bucketCounts.get(peakBucket);
		long totalWorkouts = workoutEndTimes.size();

		double consistencyPercent = ((double) peakCount / totalWorkouts) * 100;
		log.info("Peak bucket: '{}', Peak Count: {}/{}, Consistency: {}%", peakBucket, peakCount, totalWorkouts,
				String.format("%.2f", consistencyPercent));
		if (peakCount < 7 || (double) peakCount / totalWorkouts < 0.8) {
			log.info("no peak bucket found");
			return null;
		}

		LocalTime bucketStart = getTimeBucketStartTime(peakBucket);
		if (bucketStart == null) {
			log.error("Could not determine start time for bucket: {}", peakBucket);
			return null;
		}
		ZonedDateTime now = ZonedDateTime.now(zoneId);
		ZonedDateTime triggerTime = now.with(bucketStart).plusMinutes(45);

		if (consecutiveRestDays > 0) {
			triggerTime = triggerTime.plusDays(consecutiveRestDays);
		}

		if (triggerTime.isBefore(now)) {
			log.info("Trigger time {} is in the past (current time: {}). Cannot schedule.", triggerTime, now);
			return null;
		}
		return triggerTime;
	}

	private String getTimeBucket(LocalTime time) {
		if (isBetween(time, LocalTime.of(4, 0), LocalTime.of(7, 0)))
			return "Early Morning";
		if (isBetween(time, LocalTime.of(7, 1), LocalTime.of(11, 0)))
			return "Morning";
		if (isBetween(time, LocalTime.of(11, 1), LocalTime.of(14, 0)))
			return "Midday";
		if (isBetween(time, LocalTime.of(14, 1), LocalTime.of(17, 0)))
			return "Afternoon";
		if (isBetween(time, LocalTime.of(17, 1), LocalTime.of(20, 0)))
			return "Evening";
		if (isBetween(time, LocalTime.of(20, 1), LocalTime.of(23, 0)))
			return "Late Evening";
		return null;
	}

	private boolean isBetween(LocalTime time, LocalTime start, LocalTime end) {
		return !time.isBefore(start) && !time.isAfter(end);
	}

	private LocalTime getTimeBucketStartTime(String bucket) {
		switch (bucket) {
			case "Early Morning":
				return LocalTime.of(4, 0);
			case "Morning":
				return LocalTime.of(7, 1);
			case "Midday":
				return LocalTime.of(11, 1);
			case "Afternoon":
				return LocalTime.of(14, 1);
			case "Evening":
				return LocalTime.of(17, 1);
			case "Late Evening":
				return LocalTime.of(20, 1);
			default:
				return null;
		}
	}

	private void scheduleUsualTimeNotificationJob(UserTrainingProgrammeData programmeData, Instant startTime) {
		List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
				.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());
		if (CollectionUtils.isNotEmpty(deviceTokens)) {
			String jobName = String.format("usual-time-%d-%d", programmeData.getProgramme().getId(),
					programmeData.getUser().getId());
			String jobGroup = "usual-time-reminder";

			Map<String, String> templateKeyMap = Map.of("en", usualTimeReminderKeyEn, "de", usualTimeReminderKeyDe, "fr",
					usualTimeReminderKeyFr);
			String templateKey = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeyMap);
			List<String> templateKeysList = new ArrayList<>(templateKeyMap.values());

			Map<String, String> programeData = new HashMap<>();
			programeData.put("userProgrammeId", programmeData.getId().toString());
			programeData.put("type", "MOVE_TRAINING_PROGRAMME");
			programeData.put("notification_type", NOTIFICATION_TYPE_USUAL_TIME);

			Map<String, Object> actionData = new HashMap<>();
			actionData.put("type", "MOVE_TRAINING_PROGRAMME");
			programeData.put("userProgrammeId", programmeData.getId().toString());

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().deviceTokens(deviceTokens)
					.user(User.builder().id(programmeData.getUser().getId()).build()).silent(false).data(programeData)
					.templateKey(templateKey).actionType("INTERNAL_REDIRECTION").actionData(actionData)
					.templateKeys(templateKeysList).build();

			SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder()
					.name("usual-time-reminder-notification").token(AuthUtil.getAuthToken()).data(data).build();

			// TODO: Change to startTime
			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Schedule Usual Time Reminder").startTime(startTime).repeatCount(0).repeatTime(1L).cronJob(false)
					.triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic).jobDataMap(event).build();

			schedulerUtils.scheduleJob(jobInfo);
			log.info("scheduler scheduled jobName:{}", jobInfo.getJobName());

			// Track analytics event for Usual Time reminder scheduling
			Integer weekNumber = getWeekNumber(programmeData);
			Map<String, Object> eventProps = new HashMap<>();
			eventProps.put("user_id", programmeData.getUser().getId());
			eventProps.put("programme_id", programmeData.getProgramme().getId());
			eventProps.put("usual_time_slot", startTime.toString());
			eventProps.put("week_number", weekNumber);
			sendAnalyticsEvent(EVENT_PUSH_USUAL_TIME_SENT, programmeData.getUser().getId(), eventProps);
		}
	}

	private boolean hasCompletedTodaysWorkout(Map<LocalDate, List<Instant>> workoutsByDay,
			Map<LocalDate, List<Long>> moveConfigIdsByDay, LocalDate today, Long currentMoveConfigId) {
		if (!workoutsByDay.containsKey(today)) {
			return false;
		}

		List<Long> todaysMoveConfigIds = moveConfigIdsByDay.get(today);
		return todaysMoveConfigIds != null && todaysMoveConfigIds.contains(currentMoveConfigId);
	}

	private boolean hasConsecutiveActiveDays(Set<LocalDate> activeDays, int minDays) {
		if (activeDays == null || activeDays.size() < minDays) {
			return false;
		}
		List<LocalDate> sortedDates = new ArrayList<>(activeDays);
		Collections.sort(sortedDates);

		int currentStreak = 1;
		for (int i = 0; i < sortedDates.size() - 1; i++) {
			LocalDate current = sortedDates.get(i);
			LocalDate next = sortedDates.get(i + 1);
			long daysBetween = ChronoUnit.DAYS.between(current, next);

			if (daysBetween <= gapBetweenRestDays) {
				currentStreak++;
				if (currentStreak >= minDays) {
					return true;
				}
			} else {
				currentStreak = 1;
			}
		}
		return currentStreak >= minDays;
	}

	private List<ScheduleDayStatusDTO> getScheduleDayStatuses(Long userId) {
		List<ScheduleDayProjection> projections = scheduleTimeSlotDataRepository.findActiveProgrammeDays(userId);

		List<ScheduleDayStatusDTO> scheduleDays = projections.stream()
				.map(p -> new ScheduleDayStatusDTO(Boolean.TRUE.equals(p.getRestDay()) ? "REST" : "WORKOUT", p.getStatus(),
						p.getDayOrder()))
				.collect(Collectors.toList());

		log.info("Schedule fetched: {} days", scheduleDays.size());
		scheduleDays.forEach(day -> log.info("  Day {}: {} - {}{}", day.getDayOrder(), day.getActivityType(),
				day.getStatus(), "ACTIVE".equals(day.getStatus()) ? " CURRENT" : ""));

		return scheduleDays;
	}

	private int countConsecutiveRestDaysAhead(List<ScheduleDayStatusDTO> scheduleDays) {
		int activeWorkoutIndex = -1;
		for (int i = 0; i < scheduleDays.size(); i++) {
			if ("ACTIVE".equalsIgnoreCase(scheduleDays.get(i).getStatus())) {
				activeWorkoutIndex = i;
				break;
			}
		}

		if (activeWorkoutIndex == -1) {
			log.info("No ACTIVE day found in schedule");
			return 0;
		}

		ScheduleDayStatusDTO activeDay = scheduleDays.get(activeWorkoutIndex);
		log.info("Active day found: Day {} - {} ({})", activeDay.getDayOrder(), activeDay.getActivityType(),
				activeDay.getStatus());

		int restDaysBeforeActive = 0;
		for (int i = activeWorkoutIndex - 1; i >= 0; i--) {
			ScheduleDayStatusDTO day = scheduleDays.get(i);

			if ("REST".equalsIgnoreCase(day.getActivityType()) && "COMPLETED".equalsIgnoreCase(day.getStatus())) {
				restDaysBeforeActive++;
			} else if ("WORKOUT".equalsIgnoreCase(day.getActivityType())) {
				break;
			}
		}
		log.info("Found {} COMPLETED REST day(s) between last workout and current ACTIVE workout", restDaysBeforeActive);
		return restDaysBeforeActive;
	}

	public void schedule48HourInactivityReminder(UserTrainingProgrammeData programmeData) {
		Long userId = programmeData.getUser().getId();
		log.info(" Scheduling 48-hour inactivity reminder for userId: {}", userId);

		List<ScheduleDayStatusDTO> scheduleDays = getScheduleDayStatuses(userId);

		Optional<ScheduleDayStatusDTO> activeWorkout = scheduleDays.stream()
				.filter(day -> "ACTIVE".equalsIgnoreCase(day.getStatus()))
				.filter(day -> "WORKOUT".equalsIgnoreCase(day.getActivityType())).findFirst();

		if (activeWorkout.isEmpty()) {
			log.info("EXITING: No ACTIVE workout found. Cannot schedule 48-hour reminder.");
			return;
		}

		log.info("ACTIVE workout found: Day {}", activeWorkout.get().getDayOrder());

		int restDaysBetween = countConsecutiveRestDaysAhead(scheduleDays);
		log.info("REST days between workouts: {}", restDaysBetween);

		Instant now = Instant.now();
		long totalMinutes = schedule48hrsInactivityTime + (restDaysBetween * restDaysMinutes);
		Instant triggerTime = now.plus(totalMinutes, ChronoUnit.MINUTES);

		log.info("Calculated trigger time: {} min from now = {}", totalMinutes, triggerTime);
		log.info("1 base min + ({} REST days × 1 min) = {} min", restDaysBetween, totalMinutes);

		schedule48HourNotificationJob(programmeData, triggerTime);
		log.info("48-hour inactivity reminder scheduled successfully");
	}

	public void delete48HourInactivityReminder(UserTrainingProgrammeData programmeData) {
		String jobName = String.format("inactivity-48h-%d-%d", programmeData.getUser().getId(), programmeData.getId());
		String jobGroup = "48-hour-inactivity-reminder";

		try {
			schedulerUtils.deleteJob(jobName, jobGroup);
			log.info("Deleted 48-hour inactivity reminder for user: {}", programmeData.getUser().getId());
		} catch (Exception e) {
			log.debug("No 48-hour inactivity reminder to delete.");
		}
	}

	private void schedule48HourNotificationJob(UserTrainingProgrammeData programmeData, Instant triggerTime) {
		List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
				.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());

		if (CollectionUtils.isEmpty(deviceTokens)) {
			log.info("No device tokens found for user {}. Cannot schedule 48-hour reminder.",
					programmeData.getUser().getId());
			return;
		}

		String jobName = String.format("inactivity-48h-%d-%d", programmeData.getUser().getId(), programmeData.getId());
		String jobGroup = "48-hour-inactivity-reminder";

		Map<String, String> templateKeyMap = Map.of("en", inactivity48HourKeyEn, "de", inactivity48HourKeyDe);
		String templateKey = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeyMap);

		Map<String, String> notificationData = new HashMap<>();
		notificationData.put("userProgrammeId", programmeData.getId().toString());
		notificationData.put("type", "MOVE_TRAINING_PROGRAMME");
		notificationData.put("notification_type", NOTIFICATION_TYPE_48H_INACTIVE);

		Map<String, Object> actionData = new HashMap<>();
		actionData.put("type", "MOVE_TRAINING_PROGRAMME");
		actionData.put("userProgrammeId", programmeData.getId().toString());

		SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().deviceTokens(deviceTokens)
				.user(User.builder().id(programmeData.getUser().getId()).build()).silent(false).data(notificationData)
				.templateKey(templateKey).actionType("INTERNAL_REDIRECTION").actionData(actionData).build();

		SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
				.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

		Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder().name("48-hour-inactivity-notification")
				.token(AuthUtil.getAuthToken()).data(data).build();

		SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
				.description("48-Hour Inactivity Reminder").startTime(triggerTime).repeatCount(0).repeatTime(1L).cronJob(false)
				.triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic).jobDataMap(event).build();
		schedulerUtils.scheduleJob(jobInfo);
		log.info("Job scheduled with name: {}, group: {}, trigger time: {}", jobName, jobGroup, triggerTime);

		// Track analytics event for 48-Hour Inactivity reminder scheduling
		Instant lastWorkoutTime = getLastWorkoutTime(programmeData.getUser().getId());
		Integer weekNumber = getWeekNumber(programmeData);
		Map<String, Object> eventProps = new HashMap<>();
		eventProps.put("user_id", programmeData.getUser().getId());
		eventProps.put("programme_id", programmeData.getProgramme().getId());
		if (lastWorkoutTime != null) {
			eventProps.put("last_workout_time", lastWorkoutTime.toString());
		}
		eventProps.put("week_number", weekNumber);
		sendAnalyticsEvent(EVENT_PUSH_48H_INACTIVE_SENT, programmeData.getUser().getId(), eventProps);
	}

	private Integer getWeekNumber(UserTrainingProgrammeData programmeData) {
		try {
			Instant startDate = programmeData.getCreatedDate();
			Instant now = Instant.now();
			long daysSinceStart = ChronoUnit.DAYS.between(startDate, now);
			return (int) (daysSinceStart / 7) + 1;
		} catch (Exception e) {
			log.warn("Failed to calculate week number for user {}", programmeData.getUser().getId(), e);
			return null;
		}
	}

	private Instant getLastWorkoutTime(Long userId) {
		try {
			Instant longTimeAgo = Instant.now().minus(365, ChronoUnit.DAYS);
			return scheduleTimeSlotDataRepository.findCompletedWorkoutEndTimes(userId, longTimeAgo)
					.orElse(Collections.emptyList()).stream().findFirst().map(MoveWorkoutTimeDTO::getEndTime).orElse(null);
		} catch (Exception e) {
			log.warn("Failed to get last workout time for user {}", userId, e);
			return null;
		}
	}

	private Integer getCompletedSessionsCount(UserTrainingProgrammeData programmeData) {
		try {
			Long userId = programmeData.getUser().getId();
			List<ScheduleDayStatusDTO> scheduleDays = getScheduleDayStatuses(userId);
			return (int) scheduleDays.stream().filter(day -> "COMPLETED".equalsIgnoreCase(day.getStatus()))
					.filter(day -> "WORKOUT".equalsIgnoreCase(day.getActivityType())).count();
		} catch (Exception e) {
			log.warn("Failed to get completed sessions count for user {}", programmeData.getUser().getId(), e);
			return null;
		}
	}

	private Integer getTotalSessionsCount(UserTrainingProgrammeData programmeData) {
		try {
			Long userId = programmeData.getUser().getId();
			List<ScheduleDayStatusDTO> scheduleDays = getScheduleDayStatuses(userId);
			return (int) scheduleDays.stream().filter(day -> "WORKOUT".equalsIgnoreCase(day.getActivityType())).count();
		} catch (Exception e) {
			log.warn("Failed to get total sessions count for user {}", programmeData.getUser().getId(), e);
			return null;
		}
	}

}
