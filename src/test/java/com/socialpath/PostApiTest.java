package com.socialpath;

import com.socialpath.dto.request.NewComment;
import com.socialpath.dto.request.NewPublication;
import com.socialpath.dto.response.FeedPage;
import com.socialpath.entity.Group;
import com.socialpath.entity.Publication;
import com.socialpath.exception.ForbiddenOperationException;
import com.socialpath.service.ThreadPlace;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Publishing, replying and deleting through the API; anna is signed in. */
class PostApiTest extends ApiTestSupport {

    private final Publication stored = new Publication();

    @BeforeEach
    void storePosts() {
        when(commentsService.findById(7L)).thenReturn(stored);
        when(commentsService.loadPublication(stored)).thenReturn(publication(7, List.of()));
        when(commentsService.placeOf(stored)).thenReturn(new ThreadPlace(null, "bob"));
    }

    private void moveToGroup() {
        when(commentsService.placeOf(stored)).thenReturn(new ThreadPlace(5L, "bob"));
    }

    @Test
    void publish_OnOnesOwnPage_WithMedia() throws Exception {
        when(commentsService.publishOnUserPage(eq("anna"), any())).thenReturn(7L);

        mvc.perform(signedIn(multipart("/api/posts").file(new MockMultipartFile("media", "a.png", null, new byte[] {1}))
                        .param("text", "Hello")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7));

        ArgumentCaptor<NewPublication> sent = ArgumentCaptor.forClass(NewPublication.class);
        verify(commentsService).publishOnUserPage(eq("anna"), sent.capture());
        assertEquals("Hello", sent.getValue().getText());
        assertEquals(1, sent.getValue().getMedia().size());
    }

    @Test
    void publish_InAGroup() throws Exception {
        when(commentsService.publishInGroup(eq("anna"), any())).thenReturn(7L);

        mvc.perform(signedIn(post("/api/posts").param("text", "Hello").param("groupId", "5")))
                .andExpect(status().isCreated());
    }

    @Test
    void publish_Refused_TellsWhy() throws Exception {
        when(commentsService.publishOnUserPage(any(), any())).thenThrow(new IllegalArgumentException("Up to 5 photos"));
        when(commentsService.publishInGroup(any(), any())).thenThrow(new ForbiddenOperationException("Members only"));

        mvc.perform(signedIn(post("/api/posts")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("Up to 5 photos"));
        mvc.perform(signedIn(post("/api/posts").param("groupId", "5")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.error").value("Members only"));
    }

    @Test
    void reply_GoesWhereTheThreadLives_WhateverTheClientSays() throws Exception {
        ArgumentCaptor<NewComment> sent = ArgumentCaptor.forClass(NewComment.class);
        when(commentsService.commentOnUserPage(eq("anna"), sent.capture())).thenReturn(7L);
        when(commentsService.commentInGroup(eq("anna"), sent.capture())).thenReturn(7L);

        mvc.perform(signedIn(post("/api/posts/7/replies").param("text", "Hi").param("idPublication", "99")))
                .andExpect(status().isCreated());
        assertEquals(7L, sent.getValue().getIdPublication());

        moveToGroup();
        mvc.perform(signedIn(post("/api/posts/7/replies").param("text", "Hi").param("groupId", "99")))
                .andExpect(status().isCreated());
        assertEquals("5", sent.getValue().getGroupId());
    }

    @Test
    void delete_UsesTheRulesOfThePlace() throws Exception {
        mvc.perform(signedIn(delete("/api/posts/7"))).andExpect(status().isNoContent());
        verify(commentsService).deleteFromUserPage("anna", 7L);

        moveToGroup();
        doThrow(new ForbiddenOperationException("No")).when(commentsService).deleteFromGroup("anna", "5", 7L);
        mvc.perform(signedIn(delete("/api/posts/7"))).andExpect(status().isForbidden());
    }

    @Test
    void unknownPost_NotFound() throws Exception {
        mvc.perform(signedIn(get("/api/posts/99"))).andExpect(status().isNotFound());
        mvc.perform(signedIn(delete("/api/posts/99"))).andExpect(status().isNotFound());
        mvc.perform(signedIn(post("/api/posts/99/replies").param("text", "Hi"))).andExpect(status().isNotFound());
    }

    @Test
    void groupFeedAndLatestActivity() throws Exception {
        Group group = new Group();
        group.setId(5L);
        when(groupService.getGroup("5")).thenReturn(group);
        when(commentsService.loadGroupFeed(5L, null)).thenReturn(new FeedPage(List.of(publication(7, List.of())), null));
        when(commentsService.latestGroupFeedActivity(5L, "anna")).thenReturn(7L);
        when(commentsService.latestUserFeedActivity("anna", "anna")).thenReturn(3L);

        mvc.perform(signedIn(get("/api/groups/5/posts"))).andExpect(jsonPath("$.items[0].id").value(7));
        mvc.perform(signedIn(get("/api/groups/5/posts/latest"))).andExpect(jsonPath("$.latest").value(7));
        mvc.perform(signedIn(get("/api/users/anna/posts/latest"))).andExpect(jsonPath("$.latest").value(3));
    }
}
