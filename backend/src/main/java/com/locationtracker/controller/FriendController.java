package com.locationtracker.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.locationtracker.dto.AcceptFriendRequestDto;
import com.locationtracker.dto.CancelFriendRequestDto;
import com.locationtracker.dto.FriendStatusDto;
import com.locationtracker.dto.IncomingFriendRequestResponse;
import com.locationtracker.dto.MessageResponse;
import com.locationtracker.dto.RejectFriendRequestDto;
import com.locationtracker.dto.SendFriendRequestDto;
import com.locationtracker.dto.UserDto;
import com.locationtracker.security.AuthenticatedUser;
import com.locationtracker.service.FriendService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/friend")
public class FriendController {

    private final FriendService friendService;

    public FriendController(FriendService friendService) {
        this.friendService = friendService;
    }

    @PostMapping("/request/send")
    public ResponseEntity<?> sendFriendRequest(@AuthenticationPrincipal AuthenticatedUser user,
                                               @Valid @RequestBody SendFriendRequestDto request) {
        return result(friendService.sendFriendRequest(user.id(), request.receiverId()),
                "Friend request already exists or invalid.");
    }

    @PostMapping("/request/cancel")
    public ResponseEntity<?> cancelFriendRequest(@AuthenticationPrincipal AuthenticatedUser user,
                                                 @Valid @RequestBody CancelFriendRequestDto request) {
        return result(friendService.cancelOrRejectFriendRequest(user.id(), request.receiverId()),
                "No pending friend request to cancel.");
    }

    @PostMapping("/request/reject")
    public ResponseEntity<?> rejectFriendRequest(@AuthenticationPrincipal AuthenticatedUser user,
                                                 @Valid @RequestBody RejectFriendRequestDto request) {
        return result(friendService.cancelOrRejectFriendRequest(request.senderId(), user.id()),
                "No pending friend request to reject.");
    }

    @PostMapping("/request/accept")
    public ResponseEntity<?> acceptFriendRequest(@AuthenticationPrincipal AuthenticatedUser user,
                                                 @Valid @RequestBody AcceptFriendRequestDto request) {
        return result(friendService.acceptFriendRequest(request.senderId(), user.id()),
                "No pending friend request to accept.");
    }

    @GetMapping("/incomingrequests")
    public List<IncomingFriendRequestResponse> getIncomingRequests(@AuthenticationPrincipal AuthenticatedUser user) {
        return friendService.getIncomingRequests(user.id());
    }

    @GetMapping("/search")
    public List<UserDto> searchUsers(@AuthenticationPrincipal AuthenticatedUser user,
                                     @RequestParam String username) {
        return friendService.searchUsers(username, user.id());
    }

    @GetMapping("/status")
    public FriendStatusDto getStatus(@AuthenticationPrincipal AuthenticatedUser user,
                                     @RequestParam UUID userId) {
        return friendService.getFriendStatus(user.id(), userId);
    }

    private static ResponseEntity<?> result(boolean success, String failureMessage) {
        return success
                ? ResponseEntity.ok().build()
                : ResponseEntity.badRequest().body(new MessageResponse(failureMessage));
    }
}
