package com.locationtracker.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.locationtracker.dto.FriendStatusDto;
import com.locationtracker.dto.IncomingFriendRequestResponse;
import com.locationtracker.dto.UserDto;
import com.locationtracker.model.FriendRequest;
import com.locationtracker.model.FriendRequestStatus;
import com.locationtracker.repository.FriendRequestRepository;
import com.locationtracker.repository.UserRepository;

/** Friend-request workflow: send, accept, reject, cancel. */
@Service
public class FriendService {

    private final FriendRequestRepository friendRequestRepository;
    private final UserRepository userRepository;

    public FriendService(FriendRequestRepository friendRequestRepository, UserRepository userRepository) {
        this.friendRequestRepository = friendRequestRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public boolean sendFriendRequest(UUID senderId, UUID receiverId) {
        if (senderId.equals(receiverId) || !userRepository.existsById(receiverId)) {
            return false;
        }
        if (friendRequestRepository.existsBetween(senderId, receiverId)) {
            return false;
        }
        friendRequestRepository.save(new FriendRequest(
                userRepository.getReferenceById(senderId),
                userRepository.getReferenceById(receiverId),
                Instant.now()));
        return true;
    }

    /** The sender cancels, or the receiver rejects, a pending request: either way it is deleted. */
    @Transactional
    public boolean cancelOrRejectFriendRequest(UUID senderId, UUID receiverId) {
        if (senderId.equals(receiverId)) {
            return false;
        }
        return friendRequestRepository
                .findBySender_IdAndReceiver_IdAndStatus(senderId, receiverId, FriendRequestStatus.PENDING)
                .map(request -> {
                    friendRequestRepository.delete(request);
                    return true;
                })
                .orElse(false);
    }

    @Transactional
    public boolean acceptFriendRequest(UUID senderId, UUID receiverId) {
        if (senderId.equals(receiverId)) {
            return false;
        }
        return friendRequestRepository
                .findBySender_IdAndReceiver_IdAndStatus(senderId, receiverId, FriendRequestStatus.PENDING)
                .map(request -> {
                    request.accept(Instant.now()); // saved on commit by dirty checking
                    return true;
                })
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public List<IncomingFriendRequestResponse> getIncomingRequests(UUID userId) {
        return friendRequestRepository.findIncoming(userId, FriendRequestStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public List<UserDto> searchUsers(String userName, UUID currentUserId) {
        if (userName == null || userName.isBlank()) {
            return List.of();
        }
        return userRepository.findByUserNameContainingIgnoreCaseAndIdNot(userName.trim(), currentUserId)
                .stream()
                .map(user -> new UserDto(user.getId(), user.getUserName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public FriendStatusDto getFriendStatus(UUID currentUserId, UUID otherUserId) {
        return friendRequestRepository.findBetween(currentUserId, otherUserId)
                .map(request -> {
                    boolean pending = request.getStatus() == FriendRequestStatus.PENDING;
                    UUID senderId = request.getSender().getId();
                    return new FriendStatusDto(
                            pending && senderId.equals(currentUserId),
                            pending && senderId.equals(otherUserId),
                            request.getStatus() == FriendRequestStatus.ACCEPTED);
                })
                .orElse(FriendStatusDto.none());
    }

    @Transactional(readOnly = true)
    public List<UUID> getFriendIds(UUID userId) {
        return friendRequestRepository.findFriendIds(userId, FriendRequestStatus.ACCEPTED);
    }
}
