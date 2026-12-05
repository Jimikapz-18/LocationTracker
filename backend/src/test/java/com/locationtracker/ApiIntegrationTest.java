package com.locationtracker;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registerThenLoginReturnsToken() throws Exception {
        register("Asha", "asha", "asha@example.com");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "asha@example.com", "password", "Secret@123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Asha"))
                .andExpect(jsonPath("$.userId").isNotEmpty());
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        register("Ravi", "ravi", "ravi@example.com");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Ravi 2", "userName", "ravi2",
                                "email", "RAVI@example.com", "password", "Secret@123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Email already in use"));
    }

    @Test
    void wrongPasswordIsUnauthorized() throws Exception {
        register("Meera", "meera", "meera@example.com");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "meera@example.com", "password", "wrong"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid credentials"));
    }

    @Test
    void friendEndpointsRequireToken() throws Exception {
        mockMvc.perform(get("/api/friend/incomingrequests"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fullFriendRequestWorkflow() throws Exception {
        register("Alice", "alice_fw", "alice.fw@example.com");
        register("Bob", "bob_fw", "bob.fw@example.com");
        JsonNode alice = login("alice.fw@example.com");
        JsonNode bob = login("bob.fw@example.com");
        String aliceToken = alice.get("token").asText();
        String bobToken = bob.get("token").asText();
        String aliceId = alice.get("userId").asText();
        String bobId = bob.get("userId").asText();

        // Alice finds Bob by user name
        mockMvc.perform(auth(get("/api/friend/search").param("username", "bob_f"), aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(bobId))
                .andExpect(jsonPath("$[0].userName").value("bob_fw"));

        // Alice sends a request; a second request between the same pair is refused
        sendRequest(aliceToken, bobId).andExpect(status().isOk());
        sendRequest(bobToken, aliceId).andExpect(status().isBadRequest());

        // Bob sees it as incoming and as "received" status
        mockMvc.perform(auth(get("/api/friend/incomingrequests"), bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].senderId").value(aliceId))
                .andExpect(jsonPath("$[0].senderUserName").value("alice_fw"));
        mockMvc.perform(auth(get("/api/friend/status").param("userId", aliceId), bobToken))
                .andExpect(jsonPath("$.isReceivedRequestFromUser").value(true))
                .andExpect(jsonPath("$.isFriend").value(false));

        // Bob accepts; both now see each other as friends
        mockMvc.perform(auth(post("/api/friend/request/accept"), bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("senderId", aliceId))))
                .andExpect(status().isOk());
        mockMvc.perform(auth(get("/api/friend/status").param("userId", bobId), aliceToken))
                .andExpect(jsonPath("$.isFriend").value(true))
                .andExpect(jsonPath("$.isSentRequestToUser").value(false));

        // An accepted request can no longer be cancelled as pending
        mockMvc.perform(auth(post("/api/friend/request/cancel"), aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("receiverId", bobId))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cannotSendRequestToUnknownUser() throws Exception {
        register("Kiran", "kiran", "kiran@example.com");
        String token = login("kiran@example.com").get("token").asText();

        sendRequest(token, UUID.randomUUID().toString()).andExpect(status().isBadRequest());
    }

    // ---- helpers ----

    private void register(String name, String userName, String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name, "userName", userName,
                                "email", email, "password", "Secret@123"))))
                .andExpect(status().isOk());
    }

    private JsonNode login(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", "Secret@123"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private org.springframework.test.web.servlet.ResultActions sendRequest(String token, String receiverId)
            throws Exception {
        return mockMvc.perform(auth(post("/api/friend/request/send"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("receiverId", receiverId))));
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }
}
