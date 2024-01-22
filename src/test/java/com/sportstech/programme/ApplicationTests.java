package com.sportstech.programme;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportstech.config.model.Event;
import com.sportstech.config.model.SchedulerEventData;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.model.common.SchedulerJobInfo;
import com.sportstech.model.common.dto.UpdateSchedulerDTO;
import com.sportstech.model.communication.dto.SendPushNotificationRequestDTO;
import com.sportstech.util.scheduler.SchedulerUtils;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@SpringBootTest
@ActiveProfiles("local")
class ApplicationTests {

	@Autowired
	private SchedulerUtils schedulerUtils;

	@Autowired
	private ObjectMapper mapper;

	@Test
	void scheduleNotification() {

		AuthUtil.setSecurityContext(
				"eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ7XCJ1c2VySWRcIjoyLFwidXNlck5hbWVcIjpcIlNVUEVSX0FETUlOXCIsXCJlbWFpbFwiOlwiYi5zYW5nbWFAc3BvcnRzdGVjaC5kZVwiLFwiand0VG9rZW5cIjpudWxsLFwibGFuZ3VhZ2VcIjpcImVuXCIsXCJtb25nb0lkXCI6XCI2NTcxOGFhOGNjNWE3NDEzNWVmMmVkNTBcIn0ifQ.fZxL-nyes0GG8reoOgo04PtqACTRz2Tg_TrnYEaI0_8");

		Instant startTime = Instant.now().plus(1l, ChronoUnit.MINUTES);
		String jobName = "pgID-uID";
		String jobGroup = "training-programme-user-inactive";
		String trainingProgrammeNotificationScheduleTriggerTopic = "dev-notification_schedule_trigger_topic";

		Map<String, Object> bodyTokenMap = new HashMap<>();
		bodyTokenMap.put("username", "banchan");
		bodyTokenMap.put("otp", "1234345455");
		SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder()
				.templateKey("b6e8913b-758e-448f-9db5-2367931f2290")
				.deviceTokens(List.of(
						"f_ox_t1lRYaAuavcEslf7F:APA91bGe6Y2ZrRbwDFrV93v0VAFzL5sTw9OFCvccXr4ybAg7QWJppldo4FC-H_5M_11CYuEPh4j6Y4vlc4L01rjL-yocomID3A98LcmBp8mTiOKAhmA0dSxM-kHzwt-zUZapBHHseaaB"))
				.bodyTokenMap(bodyTokenMap).build();
		SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
				.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

		Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder()
				.name("training-programme-user-inactive-notification").token(AuthUtil.getAuthToken()).data(data).build();

		SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
				.description("Schedule Notification for inactive users").startTime(startTime).repeatCount(0).repeatTime(1l)
				.cronJob(false).triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic).jobDataMap(event).build();

		schedulerUtils.scheduleJob(jobInfo);

		// log.info("time: {}", Instant.now().plus(7l,
		// ChronoUnit.DAYS).atZone(ZoneOffset.UTC).withHour(17).withMinute(0)
		// .withSecond(0).withNano(0).toInstant().getEpochSecond());
	}

	@Test
	void rescheduleNotification() {

		AuthUtil.setSecurityContext(
				"eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ7XCJ1c2VySWRcIjoyLFwidXNlck5hbWVcIjpcIlNVUEVSX0FETUlOXCIsXCJlbWFpbFwiOlwiYi5zYW5nbWFAc3BvcnRzdGVjaC5kZVwiLFwiand0VG9rZW5cIjpudWxsLFwibGFuZ3VhZ2VcIjpcImVuXCIsXCJtb25nb0lkXCI6XCI2NTcxOGFhOGNjNWE3NDEzNWVmMmVkNTBcIn0ifQ.fZxL-nyes0GG8reoOgo04PtqACTRz2Tg_TrnYEaI0_8");

		Instant startTime = Instant.now().plus(1l, ChronoUnit.MINUTES);
		String jobName = "pgID-uID";
		String jobGroup = "training-programme-user-inactive";

		UpdateSchedulerDTO jobInfo = UpdateSchedulerDTO.builder().jobName(jobName).jobGroup(jobGroup).startTime(startTime)
				.build();

		schedulerUtils.rescheduleJob(jobInfo);
	}

	@Test
	void deleteNotificationSchedule() {

		AuthUtil.setSecurityContext(
				"eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ7XCJ1c2VySWRcIjoyLFwidXNlck5hbWVcIjpcIlNVUEVSX0FETUlOXCIsXCJlbWFpbFwiOlwiYi5zYW5nbWFAc3BvcnRzdGVjaC5kZVwiLFwiand0VG9rZW5cIjpudWxsLFwibGFuZ3VhZ2VcIjpcImVuXCIsXCJtb25nb0lkXCI6XCI2NTcxOGFhOGNjNWE3NDEzNWVmMmVkNTBcIn0ifQ.fZxL-nyes0GG8reoOgo04PtqACTRz2Tg_TrnYEaI0_8");

		String jobName = "pgID-uID";
		String jobGroup = "training-programme-user-inactive";

		schedulerUtils.deleteJob(jobName, jobGroup);
	}

}
