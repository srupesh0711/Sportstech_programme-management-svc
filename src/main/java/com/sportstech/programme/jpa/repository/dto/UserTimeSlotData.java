package com.sportstech.programme.jpa.repository.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserTimeSlotData implements UserTimeSlotDataDTO {

	Long id;

	Long userdataid;

	Long week;

	Long weekid;

	Long day;

	Boolean restday;

	Long dayid;

	Long activityorder;

	String activitytype;

	Long workoutid;

	String status;

}
