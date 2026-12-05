using LocationTracker.Data;
using LocationTracker.Dtos;
using LocationTracker.Enums;
using LocationTracker.Models;
using LocationTracker.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.SignalR;
using Microsoft.EntityFrameworkCore;
using System.Security.Claims;

namespace LocationTracker.Hubs;

[Authorize]
public class LocationHub:Hub
{
    private readonly AppDbContext _context;
    private readonly PresenceTracker _presence;
    private readonly ILogger<LocationHub> _logger;

    public LocationHub(AppDbContext context, PresenceTracker presence, ILogger<LocationHub> logger)
    {
        _context = context;
        _presence = presence;
        _logger = logger;
    }

    private string? CurrentUserId => Context.User?.FindFirst(ClaimTypes.NameIdentifier)?.Value;

    public override async Task OnConnectedAsync()
    {
        var userId = CurrentUserId;
        if (userId != null && Guid.TryParse(userId, out var userGuid))
        {
            var cameOnline = _presence.UserConnected(userId);
            try
            {
                var friendIds = await GetFriendIdsAsync(userGuid);

                // Give this connection every friend's last known location, online or not,
                // so friends who are offline still appear on the map.
                var lastKnown = await _context.UserLocations
                    .Where(ul => friendIds.Contains(ul.UserId))
                    .Select(ul => new { ul.UserId, ul.User.Name, ul.Latitude, ul.Longitude, ul.LastUpdated })
                    .ToListAsync();

                var payload = lastKnown.Select(l => new LocationUpdateSignalResponse
                {
                    UserId = l.UserId.ToString(),
                    UserName = l.Name,
                    Coordinate = new Coordinate { Latitude = l.Latitude, Longitude = l.Longitude },
                    // datetime2 is read back as Kind=Unspecified; it was stored as UTC
                    LastUpdated = DateTime.SpecifyKind(l.LastUpdated, DateTimeKind.Utc),
                    IsOnline = _presence.IsOnline(l.UserId.ToString())
                }).ToList();

                await Clients.Caller.SendAsync("FriendsLastKnownLocations", payload);

                if (cameOnline && friendIds.Count > 0)
                {
                    await Clients.Users(ToUserIds(friendIds)).SendAsync("FriendPresenceChanged",
                        new FriendPresenceResponse { UserId = userId, IsOnline = true });
                }
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Failed to send initial friend locations to {UserId}", userId);
            }
        }
        await base.OnConnectedAsync();
    }

    public override async Task OnDisconnectedAsync(Exception? exception)
    {
        var userId = CurrentUserId;
        if (userId != null && Guid.TryParse(userId, out var userGuid) && _presence.UserDisconnected(userId))
        {
            try
            {
                var friendIds = await GetFriendIdsAsync(userGuid);
                if (friendIds.Count > 0)
                {
                    await Clients.Users(ToUserIds(friendIds)).SendAsync("FriendPresenceChanged",
                        new FriendPresenceResponse { UserId = userId, IsOnline = false });
                }
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Failed to notify friends that {UserId} went offline", userId);
            }
        }
        await base.OnDisconnectedAsync(exception);
    }

    public async Task SendLocation(double latitude, double longitude)
    {
        try
        {
            var userId = CurrentUserId;
            if (userId == null || !Guid.TryParse(userId, out var userGuid)) return;
            string userName = Context.User?.FindFirst(ClaimTypes.Name)?.Value ?? "";
            var now = DateTime.UtcNow;
            var location = await _context.UserLocations.FindAsync(userGuid);
            if (location == null)
            {
                location = new UserLocation
                {
                    UserId = userGuid,
                    Latitude = latitude,
                    Longitude = longitude,
                    LastUpdated = now
                };
                _context.UserLocations.Add(location);
            }
            else
            {
                location.Latitude = latitude;
                location.Longitude = longitude;
                location.LastUpdated = now;
            }
            await _context.SaveChangesAsync();

            // Only accepted friends should see this user's location
            var friendIds = await GetFriendIdsAsync(userGuid);
            if (friendIds.Count == 0) return;

            await Clients.Users(ToUserIds(friendIds)).SendAsync("FriendsLocationsUpdated", new LocationUpdateSignalResponse
            {
                UserId = userId,
                UserName = userName,
                Coordinate = new Coordinate
                {
                    Latitude = latitude,
                    Longitude = longitude,
                },
                LastUpdated = now,
                IsOnline = true
            });
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to process location update");
        }
    }

    private Task<List<Guid>> GetFriendIdsAsync(Guid userGuid) =>
        _context.FriendRequests
            .Where(fr => fr.Status == FriendRequestStatus.Accepted &&
                         (fr.SenderId == userGuid || fr.ReceiverId == userGuid))
            .Select(fr => fr.SenderId == userGuid ? fr.ReceiverId : fr.SenderId)
            .ToListAsync();

    private static List<string> ToUserIds(IEnumerable<Guid> ids) => ids.Select(id => id.ToString()).ToList();
}
