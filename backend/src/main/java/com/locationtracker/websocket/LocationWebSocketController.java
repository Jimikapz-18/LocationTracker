package com.locationtracker.websocket;

import java.security.Principal;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

import com.locationtracker.dto.LocationMessage;
import com.locationtracker.dto.LocationUpdateResponse;
import com.locationtracker.security.AuthenticatedUser;
import com.locationtracker.service.FriendService;
import com.locationtracker.service.LocationService;

/** Receives a user's position and pushes it to that user's accepted friends only. */
@Controller
public class LocationWebSocketController {

    static final String FRIEND_LOCATIONS_QUEUE = "/queue/locations";

    private static final Logger log = LoggerFactory.getLogger(LocationWebSocketController.class);

    private final LocationService locationService;
    private final FriendService friendService;
    private final SimpMessagingTemplate messagingTemplate;

    public LocationWebSocketController(LocationService locationService, FriendService friendService,
                                       SimpMessagingTemplate messagingTemplate) {
        this.locationService = locationService;
        this.friendService = friendService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/location")
    public void sendLocation(@Payload LocationMessage message, Principal principal) {
        if (!(principal instanceof Authentication authentication)
                || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            return;
        }
        if (!message.isValid()) {
            log.warn("Ignoring out-of-range location from user {}", principal.getName());
            return;
        }
        LocationUpdateResponse update = locationService.saveLocation(user, message.latitude(), message.longitude());
        for (UUID friendId : friendService.getFriendIds(user.id())) {
            messagingTemplate.convertAndSendToUser(friendId.toString(), FRIEND_LOCATIONS_QUEUE, update);
        }
    }
}
