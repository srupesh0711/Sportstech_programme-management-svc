package com.sportstech.programme.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.sportstech.config.response.StandardResponseData;
import com.sportstech.model.workout.Workout;
import com.sportstech.programme.config.FeignAuthConfig;

@FeignClient(name = "workout-mgmt", url = "${app.workout.mgmt.url}", configuration = FeignAuthConfig.class)
public interface WorkoutManagementClient {

	@GetMapping("/workout/move/quickstart")
	StandardResponseData<Workout> getMoveQuickStartWorkout();

}
