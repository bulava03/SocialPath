package com.socialpath;

import com.socialpath.dto.request.GroupForm;
import com.socialpath.dto.response.UserSearchResult;
import com.socialpath.entity.Group;
import com.socialpath.entity.GroupCategory;
import com.socialpath.exception.InvalidImageException;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.validation.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Groups through the API; anna is signed in, bob is an admin, carol a member. */
class GroupApiTest extends ApiTestSupport {

    private Group group;

    @BeforeEach
    void addGroup() {
        group = new Group();
        group.setId(5L);
        group.setName("Readers");
        group.setCreatedAt(LocalDateTime.now());
        group.setCategory(GroupCategory.BOOKS);
        ownedBy("anna");
        when(groupService.getGroup("5")).thenReturn(group);
        when(groupService.validateGroup(any())).thenReturn(ValidationResult.success());
    }

    private void ownedBy(String owner) {
        group.setOwner(owner);
        group.setAdmins(List.of(owner, "bob"));
        group.setMembers(List.of(owner, "bob", "carol"));
    }

    @Test
    void group_TellsTheViewersRole() throws Exception {
        mvc.perform(signedIn(get("/api/groups/5")))
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andExpect(jsonPath("$.topic").value("Books"))
                .andExpect(jsonPath("$.memberCount").value(3))
                .andExpect(jsonPath("$.owner.login").value("anna"));

        ownedBy("dave");
        mvc.perform(signedIn(get("/api/groups/5"))).andExpect(jsonPath("$.role").value("NONE"));
    }

    @Test
    void create_MakesTheSignedInUserTheOwner() throws Exception {
        when(groupService.addGroup(any())).thenAnswer(call -> call.getArgument(0));

        mvc.perform(signedIn(post("/api/groups").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" Cooks \",\"category\":\"FOOD\",\"owner\":\"bob\"}")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Cooks"))
                .andExpect(jsonPath("$.role").value("OWNER"));
    }

    @Test
    void create_Invalid_TellsWhy() throws Exception {
        when(groupService.validateGroup(any())).thenReturn(ValidationResult.failure("Name is required"));

        mvc.perform(signedIn(post("/api/groups").contentType(MediaType.APPLICATION_JSON).content("{}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Name is required"));
        verify(groupService, never()).addGroup(any());
    }

    @Test
    void update_OnlyByTheOwner() throws Exception {
        MockMultipartFile picture = new MockMultipartFile("file", "a.png", null, new byte[] {1});
        mvc.perform(signedIn(multipart("/api/groups/5").file(picture).param("name", "Writers")))
                .andExpect(status().isOk());
        verify(groupService).updateGroup(eq(5L), any(GroupForm.class), eq(picture), eq(false));

        doThrow(new InvalidImageException("Not a picture"))
                .when(groupService).updateGroup(anyLong(), any(), any(), anyBoolean());
        mvc.perform(signedIn(multipart("/api/groups/5").file(picture).param("name", "Writers")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("Not a picture"));

        ownedBy("dave");
        mvc.perform(signedIn(post("/api/groups/5").param("name", "Mine"))).andExpect(status().isForbidden());
    }

    @Test
    void members_ComeWithTheirRoles() throws Exception {
        List<UserSearchResult> members = List.of(UserSearchResult.from(anna), UserSearchResult.from(user("bob")),
                UserSearchResult.from(user("carol")));
        when(groupService.findGroupsMembers(5L)).thenReturn(members);

        mvc.perform(signedIn(get("/api/groups/5/members")))
                .andExpect(jsonPath("$[0].role").value("OWNER"))
                .andExpect(jsonPath("$[1].role").value("ADMIN"))
                .andExpect(jsonPath("$[2].role").value("MEMBER"));
    }

    @Test
    void joinAndLeave() throws Exception {
        mvc.perform(signedIn(delete("/api/groups/5/membership"))).andExpect(status().isForbidden());

        ownedBy("dave");
        mvc.perform(signedIn(put("/api/groups/5/membership"))).andExpect(status().isOk());
        verify(groupService).addMember("5", "anna");

        group.setMembers(List.of("dave", "anna"));
        mvc.perform(signedIn(delete("/api/groups/5/membership"))).andExpect(status().isOk());
        verify(groupService).removeUserFromGroup(5L, "anna");
    }

    @Test
    void removeMember_OwnerAnyone_AdminOnlyPlainMembers() throws Exception {
        mvc.perform(signedIn(delete("/api/groups/5/members/bob"))).andExpect(status().isNoContent());
        mvc.perform(signedIn(delete("/api/groups/5/members/anna"))).andExpect(status().isForbidden());

        ownedBy("dave");
        mvc.perform(signedIn(delete("/api/groups/5/members/carol"))).andExpect(status().isForbidden());
        group.setAdmins(List.of("dave", "bob", "anna"));
        mvc.perform(signedIn(delete("/api/groups/5/members/carol"))).andExpect(status().isNoContent());
        mvc.perform(signedIn(delete("/api/groups/5/members/bob"))).andExpect(status().isForbidden());
    }

    @Test
    void admins_AreAppointedAndDemotedByTheOwnerOnly() throws Exception {
        mvc.perform(signedIn(put("/api/groups/5/admins/carol"))).andExpect(status().isNoContent());
        verify(groupService).addToAdmins(5L, "carol");
        mvc.perform(signedIn(put("/api/groups/5/admins/stranger"))).andExpect(status().isForbidden());
        mvc.perform(signedIn(delete("/api/groups/5/admins/bob"))).andExpect(status().isNoContent());
        verify(groupService).removeFromAdmins(5L, "bob");
        mvc.perform(signedIn(delete("/api/groups/5/admins/anna"))).andExpect(status().isForbidden());

        ownedBy("dave");
        mvc.perform(signedIn(put("/api/groups/5/admins/carol"))).andExpect(status().isForbidden());
        mvc.perform(signedIn(delete("/api/groups/5/admins/bob"))).andExpect(status().isForbidden());
    }

    @Test
    void unknownGroup_NotFound() throws Exception {
        when(groupService.getGroup("99")).thenThrow(new ResourceNotFoundException("Group not found: 99"));

        mvc.perform(signedIn(get("/api/groups/99"))).andExpect(status().isNotFound());
        mvc.perform(signedIn(put("/api/groups/99/membership"))).andExpect(status().isNotFound());
    }
}
