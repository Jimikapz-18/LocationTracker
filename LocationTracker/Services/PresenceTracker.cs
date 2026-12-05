using System.Collections.Concurrent;

namespace LocationTracker.Services;

/// <summary>
/// Tracks which users currently have at least one open SignalR connection.
/// Several tabs/devices for the same user count as one "online" user.
/// Registered as a singleton; state is in-memory, so everyone is offline after an API restart.
/// </summary>
public class PresenceTracker
{
    private readonly ConcurrentDictionary<string, int> _connections = new();

    /// <returns>true if this is the user's first open connection (they just came online).</returns>
    public bool UserConnected(string userId)
    {
        var count = _connections.AddOrUpdate(userId, 1, (_, current) => current + 1);
        return count == 1;
    }

    /// <returns>true if that was the user's last open connection (they just went offline).</returns>
    public bool UserDisconnected(string userId)
    {
        while (true)
        {
            if (!_connections.TryGetValue(userId, out var current)) return false;

            if (current <= 1)
            {
                if (_connections.TryRemove(new KeyValuePair<string, int>(userId, current))) return true;
            }
            else if (_connections.TryUpdate(userId, current - 1, current))
            {
                return false;
            }
            // Another connection changed the count at the same time; retry.
        }
    }

    public bool IsOnline(string userId) => _connections.ContainsKey(userId);
}
