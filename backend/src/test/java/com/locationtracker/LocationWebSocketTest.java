package com.locationtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Type;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.locationtracker.dto.LocationUpdateResponse;

/** End-to-end check of the STOMP channel on a real server port: auth, persistence and friends-only delivery. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:wstest;MODE=MSSQLServer;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
class LocationWebSocketTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void locationIsDeliveredToFriendsOnly() throws Exception {
        Map<?, ?> alice = registerAndLogin("ws_alice");
        Map<?, ?> bob = registerAndLogin("ws_bob");
        Map<?, ?> carol = registerAndLogin("ws_carol");
        String aliceToken = (String) alice.get("token");
        String bobToken = (String) bob.get("token");

        // Alice and Bob become friends; Carol is a stranger
        assertThat(post("/api/friend/request/send", aliceToken, Map.of("receiverId", bob.get("userId")))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(post("/api/friend/request/accept", bobToken, Map.of("senderId", alice.get("userId")))
                .getStatusCode()).isEqualTo(HttpStatus.OK);

        BlockingQueue<LocationUpdateResponse> bobInbox = new LinkedBlockingQueue<>();
        BlockingQueue<LocationUpdateResponse> carolInbox = new LinkedBlockingQueue<>();
        StompSession bobSession = connect(bobToken);
        StompSession carolSession = connect((String) carol.get("token"));
        bobSession.subscribe("/user/queue/locations", collector(bobInbox));
        carolSession.subscribe("/user/queue/locations", collector(carolInbox));

        StompSession aliceSession = connect(aliceToken);

        // Subscriptions are registered asynchronously, so publish until Bob's first update arrives.
        LocationUpdateResponse received = null;
        for (int attempt = 0; attempt < 10 && received == null; attempt++) {
            aliceSession.send("/app/location", Map.of("latitude", 25.4358, "longitude", 81.8463));
            received = bobInbox.poll(500, TimeUnit.MILLISECONDS);
        }

        assertThat(received).as("Bob should receive Alice's location").isNotNull();
        assertThat(received.userId()).isEqualTo(alice.get("userId"));
        assertThat(received.userName()).isEqualTo("ws_alice");
        assertThat(received.coordinate().latitude()).isEqualTo(25.4358);
        assertThat(received.coordinate().longitude()).isEqualTo(81.8463);
        assertThat(received.lastUpdated()).isNotNull();

        assertThat(carolInbox.poll(1, TimeUnit.SECONDS)).as("Carol is not a friend").isNull();

        aliceSession.disconnect();
        bobSession.disconnect();
        carolSession.disconnect();
    }

    @Test
    void connectWithoutTokenIsRejected() {
        assertThatThrownBy(() -> connect(null))
                .isInstanceOfAny(ExecutionException.class, TimeoutException.class);
    }

    @Test
    void connectWithForgedTokenIsRejected() {
        assertThatThrownBy(() -> connect("not-a-real-jwt"))
                .isInstanceOfAny(ExecutionException.class, TimeoutException.class);
    }

    // ---- helpers ----

    private StompSession connect(String token) throws Exception {
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper); // Spring Boot's mapper understands java.time.Instant
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(converter);

        StompHeaders connectHeaders = new StompHeaders();
        if (token != null) {
            connectHeaders.add("Authorization", "Bearer " + token);
        }
        return client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(),
                        connectHeaders, new StompSessionHandlerAdapter() { })
                .get(5, TimeUnit.SECONDS);
    }

    private static StompFrameHandler collector(BlockingQueue<LocationUpdateResponse> inbox) {
        return new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return LocationUpdateResponse.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                inbox.add((LocationUpdateResponse) payload);
            }
        };
    }

    private Map<?, ?> registerAndLogin(String name) {
        String email = name + "@example.com";
        ResponseEntity<Map> registered = rest.postForEntity("/api/auth/register",
                Map.of("name", name, "userName", name, "email", email, "password", "Secret@123"), Map.class);
        assertThat(registered.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> login = rest.postForEntity("/api/auth/login",
                Map.of("email", email, "password", "Secret@123"), Map.class);
        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        return login.getBody();
    }

    private ResponseEntity<Void> post(String path, String token, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return rest.exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers), Void.class);
    }
}
