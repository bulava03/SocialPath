package com.socialpath.web.rest.api;

import com.socialpath.dto.api.GroupMemberResponse;
import com.socialpath.dto.api.GroupResponse;
import com.socialpath.dto.api.PersonCard;
import com.socialpath.dto.request.GroupForm;
import com.socialpath.entity.Group;
import com.socialpath.entity.User;
import com.socialpath.exception.ForbiddenOperationException;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.GroupService;
import com.socialpath.service.UserService;
import com.socialpath.validation.ValidationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Groups, their members and admins. */
@RestController
@RequestMapping("/api/groups")
@RequiredArgsConstructor
public class GroupApiController {

    private final GroupService groupService;
    private final UserService userService;

    @GetMapping("/{groupId}")
    public GroupResponse group(@CurrentUser User me, @PathVariable String groupId) {
        return page(groupId, me);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse create(@CurrentUser User me, @RequestBody GroupForm form) {
        requireValid(form);
        Group group = new Group();
        form.applyTo(group);
        group.setOwner(me.getLogin());
        return GroupResponse.of(groupService.addGroup(group), me, me.getLogin());
    }

    /**
     * Saves the group's details, sent as multipart/form-data because of the avatar.
     * @param me the signed-in user, who must own the group
     * @param groupId the group
     * @param form the new details
     * @param file a new avatar, if one was chosen
     * @param removeImage whether to delete the avatar without a new one
     * @return the group as saved
     */
    @PostMapping("/{groupId}")
    public GroupResponse update(@CurrentUser User me, @PathVariable String groupId, GroupForm form,
                                @RequestParam(required = false) MultipartFile file,
                                @RequestParam(defaultValue = "false") boolean removeImage) throws IOException {
        Group group = groupService.getGroup(groupId);
        if (!group.isOwner(me.getLogin())) {
            throw new ForbiddenOperationException("Only the group owner can edit the group");
        }
        requireValid(form);
        groupService.updateGroup(group.getId(), form, file, removeImage);
        return page(groupId, me);
    }

    @GetMapping("/{groupId}/members")
    public List<GroupMemberResponse> members(@PathVariable String groupId) {
        Group group = groupService.getGroup(groupId);
        return groupService.findGroupsMembers(group.getId()).stream()
                .map(PersonCard::from)
                .map(person -> new GroupMemberResponse(person, GroupResponse.Role.of(group, person.login())))
                .toList();
    }

    @PutMapping("/{groupId}/membership")
    public GroupResponse join(@CurrentUser User me, @PathVariable String groupId) {
        if (!groupService.getGroup(groupId).isMember(me.getLogin())) {
            groupService.addMember(groupId, me.getLogin());
        }
        return page(groupId, me);
    }

    @DeleteMapping("/{groupId}/membership")
    public GroupResponse leave(@CurrentUser User me, @PathVariable String groupId) {
        Group group = groupService.getGroup(groupId);
        if (group.isOwner(me.getLogin())) {
            throw new ForbiddenOperationException("The group owner cannot leave the group");
        }
        if (group.isMember(me.getLogin())) {
            // With any admin rights, so they are not back after joining again.
            groupService.removeUserFromGroup(group.getId(), me.getLogin());
        }
        return page(groupId, me);
    }

    @DeleteMapping("/{groupId}/members/{login}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@CurrentUser User me, @PathVariable String groupId, @PathVariable String login) {
        Group group = groupService.getGroup(groupId);
        if (!group.mayRemoveMember(me.getLogin(), login)) {
            throw new ForbiddenOperationException("Not allowed to remove this member");
        }
        groupService.removeUserFromGroup(group.getId(), login);
    }

    @PutMapping("/{groupId}/admins/{login}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void appointAdmin(@CurrentUser User me, @PathVariable String groupId, @PathVariable String login) {
        Group group = groupService.getGroup(groupId);
        if (!group.isOwner(me.getLogin())) {
            throw new ForbiddenOperationException("Only the group owner can appoint admins");
        }
        if (!group.isMember(login)) {
            throw new ForbiddenOperationException("Only group members can become admins");
        }
        if (!group.isAdmin(login)) {
            groupService.addToAdmins(group.getId(), login);
        }
    }

    @DeleteMapping("/{groupId}/admins/{login}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void demoteAdmin(@CurrentUser User me, @PathVariable String groupId, @PathVariable String login) {
        Group group = groupService.getGroup(groupId);
        if (!group.isOwner(me.getLogin())) {
            throw new ForbiddenOperationException("Only the group owner can demote admins");
        }
        if (group.isOwner(login)) {
            throw new ForbiddenOperationException("The group owner cannot be demoted");
        }
        groupService.removeFromAdmins(group.getId(), login);
    }

    private GroupResponse page(String groupId, User viewer) {
        Group group = groupService.getGroup(groupId);
        return GroupResponse.of(group, userService.findByLogin(group.getOwner()), viewer.getLogin());
    }

    private void requireValid(GroupForm form) {
        ValidationResult validation = groupService.validateGroup(form);
        if (!validation.isSuccess()) {
            throw new IllegalArgumentException(validation.getMessage());
        }
    }
}
