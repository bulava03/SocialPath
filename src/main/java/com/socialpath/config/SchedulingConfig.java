package com.socialpath.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on @Scheduled methods (the video conversion worker, the cleanup of
 * expired sessions, the distribution of review tasks). They run side by side
 * (spring.task.scheduling.pool.size), so a long conversion holds up nothing
 * else; a method never overlaps itself, so there is at most one conversion
 * per instance.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
