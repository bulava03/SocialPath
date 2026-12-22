package com.socialpath.dto.api;

import com.socialpath.dto.response.FriendshipStatus;

/**
 * How the signed-in user relates to another one.
 * @param status the relation after the request
 */
public record FriendshipResponse(FriendshipStatus status) {
}
