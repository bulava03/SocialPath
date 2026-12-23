package com.socialpath;

import com.socialpath.dto.request.ReportForm;
import com.socialpath.entity.Report.Reason;
import com.socialpath.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Reports through the API, and the closed door to the administrators' pages; anna is an ordinary user. */
class ReportApiTest extends ApiTestSupport {

    private static final String SPAM = "{\"reason\":\"SPAM\",\"comment\":\"Again\"}";

    @Test
    void postsAndUsers_AreReported() throws Exception {
        mvc.perform(signedIn(post("/api/posts/7/reports")).contentType(MediaType.APPLICATION_JSON).content(SPAM))
                .andExpect(status().isNoContent());
        mvc.perform(signedIn(post("/api/users/bob/reports")).contentType(MediaType.APPLICATION_JSON).content(SPAM))
                .andExpect(status().isNoContent());

        verify(moderation).reportPublication("anna", 7L, new ReportForm(Reason.SPAM, "Again"));
        verify(moderation).reportUser("anna", "bob", new ReportForm(Reason.SPAM, "Again"));
    }

    @Test
    void refused_TellsWhy() throws Exception {
        doThrow(new ResourceNotFoundException("User not found")).when(moderation).reportUser(any(), any(), any());

        mvc.perform(signedIn(post("/api/users/nobody/reports")).contentType(MediaType.APPLICATION_JSON).content(SPAM))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("User not found"));
        mvc.perform(signedIn(post("/api/posts/7/reports")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"BORING\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/posts/7/reports").contentType(MediaType.APPLICATION_JSON).content(SPAM))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theAdministratorsPages_AreClosedToOthers() throws Exception {
        mvc.perform(signedIn(get("/admin/tasks"))).andExpect(status().isForbidden());
        mvc.perform(signedIn(post("/admin/users/bob/block"))).andExpect(status().isForbidden());
    }
}
