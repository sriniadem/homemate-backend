package com.homemate.common.error;

/**
 * Accompanies PLAN_LIMIT_REACHED so the app can open the paywall.
 */
public record PlanLimitDetails(String feature, String planCode, long limit, long used) {
}
