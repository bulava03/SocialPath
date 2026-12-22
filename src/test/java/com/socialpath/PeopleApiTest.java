package com.socialpath;

import com.socialpath.dto.response.GroupSearchResult;
import com.socialpath.dto.response.SearchResults;
import com.socialpath.dto.response.UserSearchResult;
import com.socialpath.entity.ContactVisibility;
import com.socialpath.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Profiles, friendships and the search through the API; anna is signed in. */
class PeopleApiTest extends ApiTestSupport {

    private User bob;

    @BeforeEach
    void addBob() {
        bob = user("bob");
        bob.setEmail("bob@example.com");
        bob.setPhone("+12015550123");
        bob.setPhoneVerified(true);
        bob.setEmailVerified(true);
    }

    private void expectFriendship(String expected) throws Exception {
        mvc.perform(signedIn(put("/api/users/bob/friendship")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expected));
    }

    @Test
    void profile_ShowsOnlyTheContactsTheViewerMaySee() throws Exception {
        bob.setPhoneVisibility(ContactVisibility.EVERYONE);
        bob.setEmailVisibility(ContactVisibility.FRIENDS);

        mvc.perform(signedIn(get("/api/users/bob")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone.value").value("+1 201-555-0123"))
                .andExpect(jsonPath("$.phone.visibility").value(nullValue()))
                .andExpect(jsonPath("$.friendship").value("NONE"))
                .andExpect(content().string(not(containsString("bob@example.com"))));

        bob.getFriends().add("anna");
        mvc.perform(signedIn(get("/api/users/bob")))
                .andExpect(jsonPath("$.email.value").value("bob@example.com"));
    }

    @Test
    void ownProfile_TellsWhoElseSeesTheContacts() throws Exception {
        anna.setDateOfBirth(LocalDateTime.of(1990, 5, 17, 0, 0));

        mvc.perform(signedIn(get("/api/users/anna")))
                .andExpect(jsonPath("$.email.visibility").value("FRIENDS"))
                .andExpect(jsonPath("$.email.confirmed").value(false))
                .andExpect(jsonPath("$.phone").value(nullValue()))
                .andExpect(jsonPath("$.dateOfBirth").value("1990-05-17"))
                .andExpect(jsonPath("$.friendship").value(nullValue()));
    }

    @Test
    void befriend_Stranger_SendsARequest() throws Exception {
        expectFriendship("REQUEST_SENT");
        verify(userService).inviteUser("anna", "bob");
    }

    @Test
    void befriend_AfterTheirRequest_AcceptsIt() throws Exception {
        anna.getFriendInvites().add("bob");

        expectFriendship("FRIENDS");

        verify(userService).acceptToFriends("anna", "bob");
        verify(userService).removeFromInvitations("anna", "bob");
    }

    @Test
    void befriend_Repeated_ChangesNothing() throws Exception {
        bob.getFriendInvites().add("anna");
        expectFriendship("REQUEST_SENT");

        anna.getFriends().add("bob");
        expectFriendship("FRIENDS");

        verify(userService, never()).inviteUser(any(), any());
        verify(userService, never()).acceptToFriends(any(), any());
    }

    @Test
    void befriend_Oneself_BadRequest() throws Exception {
        mvc.perform(signedIn(put("/api/users/anna/friendship"))).andExpect(status().isBadRequest());
        verify(userService, never()).inviteUser(any(), any());
    }

    @Test
    void unfriend_EndsTheFriendshipOrTheRequestInEitherDirection() throws Exception {
        bob.getFriendInvites().add("anna");
        mvc.perform(signedIn(delete("/api/users/bob/friendship"))).andExpect(jsonPath("$.status").value("NONE"));
        verify(userService).removeFromInvitations("bob", "anna");

        anna.getFriendInvites().add("bob");
        mvc.perform(signedIn(delete("/api/users/bob/friendship")));
        verify(userService).removeFromInvitations("anna", "bob");

        anna.getFriends().add("bob");
        mvc.perform(signedIn(delete("/api/users/bob/friendship")));
        verify(userService).removeFromFriends("anna", "bob");
    }

    @Test
    void lists_LeaveOutEmailAddresses() throws Exception {
        UserSearchResult card = UserSearchResult.from(bob);
        when(userService.findUsersFriends("anna")).thenReturn(List.of(card));
        when(userService.findUsersFriendsInvitations("anna")).thenReturn(List.of(card));
        GroupSearchResult group = new GroupSearchResult();
        group.setId("5");
        group.setName("Readers");
        when(searchService.searchUsersAndGroups("bob", "anna"))
                .thenReturn(new SearchResults(List.of(card), List.of(group)));

        for (String path : List.of("/api/users/anna/friends", "/api/me/friend-requests")) {
            mvc.perform(signedIn(get(path)))
                    .andExpect(jsonPath("$[0].login").value("bob"))
                    .andExpect(content().string(not(containsString("@"))));
        }
        mvc.perform(signedIn(get("/api/search?text=bob")))
                .andExpect(jsonPath("$.people[0].login").value("bob"))
                .andExpect(jsonPath("$.groups[0].name").value("Readers"))
                .andExpect(content().string(not(containsString("@"))));
    }

    @Test
    void unknownOrPendingUser_NotFound() throws Exception {
        bob.setPendingSince(LocalDateTime.now());

        for (String path : List.of("/api/users/bob", "/api/users/nobody", "/api/users/bob/friends",
                "/api/users/bob/groups")) {
            mvc.perform(signedIn(get(path))).andExpect(status().isNotFound());
        }
    }
}
