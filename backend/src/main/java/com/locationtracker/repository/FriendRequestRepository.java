package com.locationtracker.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.locationtracker.dto.IncomingFriendRequestResponse;
import com.locationtracker.model.FriendRequest;
import com.locationtracker.model.FriendRequestStatus;

public interface FriendRequestRepository extends JpaRepository<FriendRequest, UUID> {

    /** True if a request exists between the two users in either direction. */
    @Query("""
           select case when count(fr) > 0 then true else false end from FriendRequest fr
           where (fr.sender.id = :userA and fr.receiver.id = :userB)
              or (fr.sender.id = :userB and fr.receiver.id = :userA)
           """)
    boolean existsBetween(@Param("userA") UUID userA, @Param("userB") UUID userB);

    /** The request between the two users in either direction, if any. */
    @Query("""
           select fr from FriendRequest fr
           where (fr.sender.id = :userA and fr.receiver.id = :userB)
              or (fr.sender.id = :userB and fr.receiver.id = :userA)
           """)
    Optional<FriendRequest> findBetween(@Param("userA") UUID userA, @Param("userB") UUID userB);

    Optional<FriendRequest> findBySender_IdAndReceiver_IdAndStatus(UUID senderId, UUID receiverId,
                                                                   FriendRequestStatus status);

    @Query("""
           select new com.locationtracker.dto.IncomingFriendRequestResponse(
                      fr.sender.id, fr.sender.userName, fr.requestedAt)
           from FriendRequest fr
           where fr.receiver.id = :userId and fr.status = :status
           order by fr.requestedAt desc
           """)
    List<IncomingFriendRequestResponse> findIncoming(@Param("userId") UUID userId,
                                                     @Param("status") FriendRequestStatus status);

    /** Ids of users who have an accepted friendship with the given user. */
    @Query("""
           select case when fr.sender.id = :userId then fr.receiver.id else fr.sender.id end
           from FriendRequest fr
           where (fr.sender.id = :userId or fr.receiver.id = :userId)
             and fr.status = :status
           """)
    List<UUID> findFriendIds(@Param("userId") UUID userId, @Param("status") FriendRequestStatus status);
}
