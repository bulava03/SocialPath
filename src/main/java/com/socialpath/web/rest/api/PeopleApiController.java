package com.socialpath.web.rest.api;

import com.socialpath.dto.api.FriendshipResponse;
import com.socialpath.dto.api.GroupCard;
import com.socialpath.dto.api.PersonCard;
import com.socialpath.dto.api.ProfileResponse;
import com.socialpath.dto.api.SearchResponse;
import com.socialpath.dto.response.FriendshipStatus;
import com.socialpath.dto.response.SearchResults;
import com.socialpath.entity.User;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.SearchService;
import com.socialpath.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Users' pages, friendships and the search. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PeopleApiController {

    private final UserService userService;
    private final SearchService searchService;

    @GetMapping("/users/{login}")
    public ProfileResponse profile(@CurrentUser User me, @PathVariable String login) {
        return ProfileResponse.of(requireUser(login), me);
    }

    @GetMapping("/users/{login}/friends")
    public List<PersonCard> friends(@PathVariable String login) {
        return userService.findUsersFriends(requireUser(login).getLogin()).stream().map(PersonCard::from).toList();
    }

    @GetMapping("/users/{login}/groups")
    public List<GroupCard> groups(@PathVariable String login) {
        return userService.findUsersGroups(requireUser(login).getLogin()).stream().map(GroupCard::from).toList();
    }

    @GetMapping("/me/friend-requests")
    public List<PersonCard> friendRequests(@CurrentUser User me) {
        return userService.findUsersFriendsInvitations(me.getLogin()).stream().map(PersonCard::from).toList();
    }

    /**
     * Moves towards a friendship: accepts the other user's request when there
     * is one, sends one otherwise. Repeating it changes nothing.
     * @param me the signed-in user
     * @param login the other user
     * @return the relation now
     */
    @PutMapping("/users/{login}/friendship")
    public FriendshipResponse befriend(@CurrentUser User me, @PathVariable String login) {
        User other = requireOther(me, login);
        FriendshipStatus status = FriendshipStatus.between(me, other);
        if (status == FriendshipStatus.REQUEST_RECEIVED) {
            userService.acceptToFriends(me.getLogin(), other.getLogin());
            userService.removeFromInvitations(me.getLogin(), other.getLogin());
            return new FriendshipResponse(FriendshipStatus.FRIENDS);
        }
        if (status == FriendshipStatus.NONE) {
            userService.inviteUser(me.getLogin(), other.getLogin());
            return new FriendshipResponse(FriendshipStatus.REQUEST_SENT);
        }
        return new FriendshipResponse(status);
    }

    /**
     * Ends whatever there is: a friendship, one's own request, or the other
     * user's request, which is declined.
     * @param me the signed-in user
     * @param login the other user
     * @return the relation now, always NONE
     */
    @DeleteMapping("/users/{login}/friendship")
    public FriendshipResponse unfriend(@CurrentUser User me, @PathVariable String login) {
        User other = requireOther(me, login);
        switch (FriendshipStatus.between(me, other)) {
            case FRIENDS -> userService.removeFromFriends(me.getLogin(), other.getLogin());
            case REQUEST_SENT -> userService.removeFromInvitations(other.getLogin(), me.getLogin());
            case REQUEST_RECEIVED -> userService.removeFromInvitations(me.getLogin(), other.getLogin());
            case NONE -> { }
        }
        return new FriendshipResponse(FriendshipStatus.NONE);
    }

    @GetMapping("/search")
    public SearchResponse search(@CurrentUser User me, @RequestParam String text) {
        SearchResults found = searchService.searchUsersAndGroups(text, me.getLogin());
        return new SearchResponse(found.users().stream().map(PersonCard::from).toList(),
                found.groups().stream().map(GroupCard::from).toList());
    }

    private User requireOther(User me, String login) {
        User other = requireUser(login);
        if (other.getLogin().equals(me.getLogin())) {
            throw new IllegalArgumentException(UserService.SELF_FRIENDSHIP);
        }
        return other;
    }

    // A registration still waiting for its phone code is not an account yet.
    private User requireUser(String login) {
        User user = userService.findByLogin(login);
        if (user == null || user.getPendingSince() != null) {
            throw new ResourceNotFoundException("User not found");
        }
        return user;
    }
}
