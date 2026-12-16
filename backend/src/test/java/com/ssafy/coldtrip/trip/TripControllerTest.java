package com.ssafy.coldtrip.trip;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

class TripControllerTest {
    private static final String URL = "/api/v1/my-trips";
    private final TripMapper mapper = mock(TripMapper.class);
    private final TripService service = new TripService(mapper, new ObjectMapper(), mock(TripCalculation.class));
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new TripController(service)).build();
    private final Principal owner = () -> "member@example.com";

    @Test
    void requiresMember() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        when(mapper.memberId(owner.getName())).thenReturn(0L).thenReturn(null);
        mvc.perform(get(URL).principal(owner)).andExpect(status().isUnauthorized());
        mvc.perform(get(URL).principal(owner)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsConflictingRenameAndDelete() throws Exception {
        when(mapper.memberId(owner.getName())).thenReturn(4L);
        when(mapper.find(4, 9)).thenReturn(new TripSnapshot(9, "Title", null, null, 2, null));
        mvc.perform(patch(URL + "/9").principal(owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Tokyo\",\"version\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ERR_OPTIMISTIC_LOCK_CONFLICT"));
        mvc.perform(delete(URL + "/9?version=1").principal(owner)).andExpect(status().isConflict());
        when(mapper.delete(4, 9, 2)).thenReturn(1);
        mvc.perform(delete(URL + "/9?version=2").principal(owner)).andExpect(status().isNoContent());
    }
}
