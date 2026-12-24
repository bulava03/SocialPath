package com.socialpath;

import com.socialpath.dto.response.ReactionPeople;
import com.socialpath.dto.response.ReactionPeople.Person;
import com.socialpath.dto.response.ReactionsView;
import com.socialpath.entity.ReactionKind;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReactionApiTest extends ApiTestSupport {

    @Test
    void aReaction_IsGivenAndTakenBack() throws Exception {
        when(reactions.react("anna", 7L, ReactionKind.LOVE))
                .thenReturn(new ReactionsView(Map.of(ReactionKind.LOVE, 3L), ReactionKind.LOVE, true));
        when(reactions.react("anna", 7L, null))
                .thenReturn(new ReactionsView(Map.of(ReactionKind.LOVE, 2L), null, true));
        mvc.perform(signedIn(put("/api/posts/7/reaction")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kind\":\"LOVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.counts.LOVE").value(3))
                .andExpect(jsonPath("$.mine").value("LOVE"))
                .andExpect(jsonPath("$.open").value(true));
        mvc.perform(signedIn(delete("/api/posts/7/reaction")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.counts.LOVE").value(2));
    }

    @Test
    void anUnknownReaction_OrNone_IsRefused() throws Exception {
        for (String body : List.of("{\"kind\":\"FIRE\"}", "{}")) {
            mvc.perform(signedIn(put("/api/posts/7/reaction")).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void thePeople_AreListed_ToThoseSignedIn() throws Exception {
        when(reactions.people(7L, 90L)).thenReturn(
                new ReactionPeople(List.of(new Person("bob", "Bob Example", null, ReactionKind.WOW)), 40L));
        mvc.perform(signedIn(get("/api/posts/7/reactions?before=90")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.people[0].login").value("bob"))
                .andExpect(jsonPath("$.people[0].kind").value("WOW"))
                .andExpect(jsonPath("$.nextBefore").value(40));
        mvc.perform(get("/api/posts/7/reactions")).andExpect(status().isUnauthorized());
    }
}
