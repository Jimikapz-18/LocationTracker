namespace LocationTracker.Dtos
{
    public class FriendPresenceResponse
    {
        public string UserId { get; set; } = null!;
        public bool IsOnline { get; set; }
    }
}
