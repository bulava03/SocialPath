package com.socialpath.desktop.api;

import com.socialpath.desktop.model.Group;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Groups, their members and admins. */
public class GroupsApi {

    private final ApiClient client;

    public GroupsApi(ApiClient client) {
        this.client = client;
    }

    public Group group(long id) {
        return client.get(path(id), Group.class);
    }

    public Group create(Map<String, String> form) {
        return client.post("/api/groups", form, Group.class);
    }

    /**
     * Saves a group's details.
     * @param id the group
     * @param form the fields
     * @param avatar a new avatar, or null
     * @return the group as saved
     */
    public Group update(long id, Map<String, String> form, Path avatar) {
        MultipartBody body = new MultipartBody().file("file", avatar);
        form.forEach(body::text);
        return client.upload(path(id), body, Group.class);
    }

    public List<Group.Member> members(long id) {
        return client.getList(path(id) + "/members", Group.Member.class);
    }

    public Group join(long id) {
        return client.put(path(id) + "/membership", Group.class);
    }

    public Group leave(long id) {
        return client.delete(path(id) + "/membership", Group.class);
    }

    public void removeMember(long id, String login) {
        client.delete(path(id) + "/members/" + ApiClient.encode(login));
    }

    public void appointAdmin(long id, String login) {
        client.put(path(id) + "/admins/" + ApiClient.encode(login));
    }

    public void demoteAdmin(long id, String login) {
        client.delete(path(id) + "/admins/" + ApiClient.encode(login));
    }

    private static String path(long id) {
        return "/api/groups/" + id;
    }
}
