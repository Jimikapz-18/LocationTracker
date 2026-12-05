package com.locationtracker.model;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "FriendRequests",
       uniqueConstraints = @UniqueConstraint(name = "IX_FriendRequests_SenderId_ReceiverId",
                                             columnNames = {"SenderId", "ReceiverId"}))
public class FriendRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "Id")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "SenderId", nullable = false)
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ReceiverId", nullable = false)
    private User receiver;

    @Enumerated(EnumType.ORDINAL)
    @Column(name = "Status", nullable = false)
    private FriendRequestStatus status = FriendRequestStatus.PENDING;

    @Column(name = "RequestedAt", nullable = false)
    private Instant requestedAt;

    @Column(name = "RespondedAt")
    private Instant respondedAt;

    protected FriendRequest() {
        // for JPA
    }

    public FriendRequest(User sender, User receiver, Instant requestedAt) {
        this.sender = sender;
        this.receiver = receiver;
        this.requestedAt = requestedAt;
    }

    public void accept(Instant respondedAt) {
        this.status = FriendRequestStatus.ACCEPTED;
        this.respondedAt = respondedAt;
    }

    public UUID getId() {
        return id;
    }

    public User getSender() {
        return sender;
    }

    public User getReceiver() {
        return receiver;
    }

    public FriendRequestStatus getStatus() {
        return status;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public Instant getRespondedAt() {
        return respondedAt;
    }
}
